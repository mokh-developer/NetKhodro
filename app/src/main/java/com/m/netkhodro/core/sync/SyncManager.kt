package com.m.netkhodro.core.sync

import com.m.netkhodro.core.datastore.UserPreferences
import com.m.netkhodro.core.domain.model.SyncStatus
import com.m.netkhodro.core.network.AriaNetApi
import com.m.netkhodro.core.network.AriaNetConfig
import com.m.netkhodro.core.network.SessionTokenHolder
import com.m.netkhodro.core.network.SyncPushRequest
import com.m.netkhodro.core.database.*
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class SyncResult(
    val configured: Boolean,
    val pushed: Int = 0,
    val failed: Int = 0,
    val message: String = ""
)

/**
 * Offline-first sync queue.
 * Every local change writes an operation with a stable idempotency key.
 * If AriaNet is not configured, operations remain queued and entities stay "LOCAL".
 */
@Singleton
class SyncManager @Inject constructor(
    private val syncDao: SyncDao,
    private val vehicleDao: VehicleDao,
    private val recordDao: MaintenanceRecordDao,
    private val expenseDao: ExpenseDao,
    private val partDao: PartDao,
    private val odometerDao: OdometerDao,
    private val planDao: MaintenancePlanDao,
    private val inspectionDao: InspectionDao,
    private val api: AriaNetApi,
    private val prefs: UserPreferences,
    private val tokenHolder: SessionTokenHolder,
    private val json: Json
) {
    val isRemoteConfigured: Boolean get() = AriaNetConfig.isConfigured

    /** Local status an entity should carry right after a local save. */
    fun newEntitySyncStatus(): String = if (AriaNetConfig.isConfigured) SyncStatus.PENDING else SyncStatus.LOCAL

    /**
     * Queue an upsert. If a pending operation for the same entity exists, its payload is replaced
     * (coalescing) and the idempotency key is preserved, so repeated edits never duplicate records.
     */
    suspend fun enqueueUpsert(entityType: String, entityId: String, payload: String) {
        enqueue(entityType, entityId, SyncOperation.UPSERT, payload)
    }

    /** Queue a delete. A pending upsert for the same entity is replaced by the delete. */
    suspend fun enqueueDelete(entityType: String, entityId: String, payload: String = "{}") {
        val existingUpsert = syncDao.findPending(entityType, entityId, SyncOperation.UPSERT)
        val existingDelete = syncDao.findPending(entityType, entityId, SyncOperation.DELETE)
        val now = System.currentTimeMillis()
        val target = existingDelete ?: existingUpsert
        if (existingUpsert != null && existingDelete == null) {
            syncDao.upsert(
                existingUpsert.copy(operation = SyncOperation.DELETE, payload = payload, updatedAt = now)
            )
            return
        }
        if (target != null) {
            syncDao.upsert(target.copy(payload = payload, updatedAt = now))
            return
        }
        enqueue(entityType, entityId, SyncOperation.DELETE, payload)
    }

    private suspend fun enqueue(entityType: String, entityId: String, operation: String, payload: String) {
        val existing = syncDao.findPending(entityType, entityId, operation)
        val now = System.currentTimeMillis()
        if (existing != null) {
            syncDao.upsert(existing.copy(payload = payload, updatedAt = now))
            return
        }
        syncDao.upsert(
            SyncOperationEntity(
                id = UUID.randomUUID().toString(),
                entityType = entityType,
                entityId = entityId,
                operation = operation,
                payload = payload,
                status = SyncOperation.PENDING_STATUS,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    /** Push pending operations to AriaNet. Safe to call repeatedly. */
    suspend fun pushPending(): SyncResult {
        if (!AriaNetConfig.isConfigured) {
            return SyncResult(configured = false, message = "آدرس آریانت تنظیم نشده؛ اطلاعات فقط روی دستگاه ذخیره می‌شود.")
        }
        tokenHolder.token = prefs.token.first() ?: tokenHolder.token
        val pending = syncDao.getPending()
        if (pending.isEmpty()) {
            prefs.setLastSyncAt(System.currentTimeMillis())
            return SyncResult(configured = true, message = "همه اطلاعات همگام است.")
        }
        var pushed = 0
        var failed = 0
        for (op in pending) {
            val now = System.currentTimeMillis()
            syncDao.setStatus(op.id, SyncOperation.SYNCING_STATUS, now)
            markEntitySyncing(op.entityType, op.entityId)
            try {
                val payloadElement = json.parseToJsonElement(op.payload)
                val response = api.pushChange(
                    SyncPushRequest(
                        idempotencyKey = op.id,
                        entityType = op.entityType,
                        operation = op.operation,
                        clientId = op.entityId,
                        payload = payloadElement
                    )
                )
                syncDao.markStatus(op.id, SyncOperation.SYNCED_STATUS, "", now)
                markEntitySynced(op.entityType, op.entityId, response.remoteId)
                pushed++
            } catch (e: Exception) {
                failed++
                val message = sanitizeError(e)
                syncDao.markStatus(op.id, SyncOperation.FAILED_STATUS, message, now)
                markEntityFailed(op.entityType, op.entityId)
            }
        }
        prefs.setLastSyncAt(System.currentTimeMillis())
        syncDao.clearSynced()
        return SyncResult(
            configured = true,
            pushed = pushed,
            failed = failed,
            message = if (failed == 0) "$pushed مورد همگام شد." else "$pushed مورد همگام شد و $failed مورد خطا داشت."
        )
    }

    private fun sanitizeError(e: Exception): String {
        val raw = e.message.orEmpty()
        return when {
            raw.contains("timeout", true) -> "مهلت ارتباط با سرور تمام شد."
            raw.contains("Unable to resolve host", true) -> "اتصال اینترنت برقرار نیست."
            raw.contains("HTTP 401") -> "نشست منقضی شده است. دوباره وارد شوید."
            raw.contains("HTTP 4") -> "سرور داده را نپذیرفت."
            raw.contains("HTTP 5") -> "خطای سرور."
            else -> "ارسال انجام نشد."
        }
    }

    private suspend fun markEntitySyncing(type: String, id: String) {
        setEntitySyncStatus(type, id, SyncStatus.SYNCING, null)
    }

    private suspend fun markEntitySynced(type: String, id: String, remoteId: String?) {
        setEntitySyncStatus(type, id, SyncStatus.SYNCED, remoteId)
    }

    private suspend fun markEntityFailed(type: String, id: String) {
        setEntitySyncStatus(type, id, SyncStatus.FAILED, null)
    }

    private suspend fun setEntitySyncStatus(type: String, id: String, status: String, remoteId: String?) {
        when (type) {
            EntityType.VEHICLE -> vehicleDao.markSynced(id, status, remoteId)
            EntityType.RECORD -> recordDao.markSynced(id, status, remoteId)
            EntityType.EXPENSE -> expenseDao.markSynced(id, status, remoteId)
            EntityType.PART -> partDao.markSynced(id, status, remoteId)
            EntityType.ODOMETER -> odometerDao.markSynced(id, status, remoteId)
            EntityType.PLAN -> planDao.markSynced(id, status, remoteId)
            EntityType.INSPECTION -> inspectionDao.markSynced(id, status, remoteId)
            else -> Unit
        }
    }
}

object EntityType {
    const val VEHICLE = "vehicle"
    const val RECORD = "maintenance_record"
    const val EXPENSE = "expense"
    const val PART = "part"
    const val ODOMETER = "odometer_record"
    const val PLAN = "maintenance_plan"
    const val INSPECTION = "inspection"
}

object SyncOperation {
    const val UPSERT = "UPSERT"
    const val DELETE = "DELETE"

    const val PENDING_STATUS = "PENDING"
    const val SYNCING_STATUS = "SYNCING"
    const val SYNCED_STATUS = "SYNCED"
    const val FAILED_STATUS = "FAILED"
}

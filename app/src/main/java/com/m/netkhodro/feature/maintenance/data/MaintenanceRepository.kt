package com.m.netkhodro.feature.maintenance.data

import com.m.netkhodro.core.database.MaintenancePlanEntity
import com.m.netkhodro.core.database.MaintenanceRecordEntity
import com.m.netkhodro.core.database.MaintenancePlanDao
import com.m.netkhodro.core.database.MaintenanceRecordDao
import com.m.netkhodro.core.domain.model.RecordTypes
import com.m.netkhodro.core.sync.EntityType
import com.m.netkhodro.core.sync.SyncManager
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class RecordInput(
    val vehicleId: String,
    val title: String,
    val category: String,
    val recordType: String,
    val date: Long,
    val odometer: Long,
    val description: String = "",
    val partsCost: Long = 0,
    val laborCost: Long = 0,
    val extraCost: Long = 0,
    val workshop: String = "",
    val technician: String = "",
    val invoiceUri: String? = null,
    val note: String = "",
    val isIssue: Boolean = false,
    val isResolved: Boolean = false,
    val isSafety: Boolean = false
) {
    val totalCost: Long get() = partsCost + laborCost + extraCost
}

data class PlanInput(
    val vehicleId: String,
    val title: String,
    val category: String,
    val intervalKm: Long?,
    val intervalMonths: Int?,
    val lastDoneDate: Long? = null,
    val lastDoneOdometer: Long? = null,
    val source: String,
    val isSafety: Boolean = false
)

@Singleton
class MaintenanceRepository @Inject constructor(
    private val recordDao: MaintenanceRecordDao,
    private val planDao: MaintenancePlanDao,
    private val odometerRepository: com.m.netkhodro.feature.vehicles.data.OdometerRepository,
    private val syncManager: SyncManager,
    private val json: Json
) {
    fun observeRecords(vehicleId: String): Flow<List<MaintenanceRecordEntity>> = recordDao.observeByVehicle(vehicleId)
    fun observeRecordsByType(vehicleId: String, type: String): Flow<List<MaintenanceRecordEntity>> =
        recordDao.observeByType(vehicleId, type)
    fun observePlans(vehicleId: String): Flow<List<MaintenancePlanEntity>> = planDao.observeByVehicle(vehicleId)

    suspend fun getRecord(id: String): MaintenanceRecordEntity? = recordDao.getById(id)

    suspend fun addRecord(input: RecordInput): String {
        val now = System.currentTimeMillis()
        val record = MaintenanceRecordEntity(
            id = UUID.randomUUID().toString(),
            vehicleId = input.vehicleId,
            title = input.title.trim(),
            category = input.category,
            recordType = input.recordType,
            date = input.date,
            odometer = input.odometer,
            description = input.description,
            partsCost = input.partsCost,
            laborCost = input.laborCost,
            extraCost = input.extraCost,
            totalCost = input.totalCost,
            workshop = input.workshop,
            technician = input.technician,
            invoiceUri = input.invoiceUri,
            note = input.note,
            isIssue = input.isIssue,
            isResolved = if (input.isIssue) input.isResolved else true,
            isSafety = input.isIssue && input.isSafety,
            createdAt = now,
            updatedAt = now,
            syncStatus = syncManager.newEntitySyncStatus()
        )
        recordDao.upsert(record)
        syncManager.enqueueUpsert(EntityType.RECORD, record.id, json.encodeToString(record))
        odometerRepository.refreshVehicleOdometer(record.vehicleId)
        return record.id
    }

    suspend fun updateRecord(record: MaintenanceRecordEntity) {
        val updated = record.copy(
            totalCost = record.partsCost + record.laborCost + record.extraCost,
            updatedAt = System.currentTimeMillis(),
            syncStatus = syncManager.newEntitySyncStatus()
        )
        recordDao.upsert(updated)
        syncManager.enqueueUpsert(EntityType.RECORD, updated.id, json.encodeToString(updated))
    }

    suspend fun deleteRecord(record: MaintenanceRecordEntity) {
        recordDao.deleteById(record.id)
        syncManager.enqueueDelete(EntityType.RECORD, record.id)
        odometerRepository.refreshVehicleOdometer(record.vehicleId)
    }

    suspend fun addPlan(input: PlanInput): String {
        val now = System.currentTimeMillis()
        val plan = MaintenancePlanEntity(
            id = UUID.randomUUID().toString(),
            vehicleId = input.vehicleId,
            title = input.title.trim(),
            category = input.category,
            intervalKm = input.intervalKm,
            intervalMonths = input.intervalMonths,
            lastDoneDate = input.lastDoneDate,
            lastDoneOdometer = input.lastDoneOdometer,
            source = input.source,
            isEnabled = true,
            isSafety = input.isSafety,
            createdAt = now,
            updatedAt = now,
            syncStatus = syncManager.newEntitySyncStatus()
        )
        planDao.upsert(plan)
        syncManager.enqueueUpsert(EntityType.PLAN, plan.id, json.encodeToString(plan))
        return plan.id
    }

    suspend fun updatePlan(plan: MaintenancePlanEntity) {
        val updated = plan.copy(updatedAt = System.currentTimeMillis(), syncStatus = syncManager.newEntitySyncStatus())
        planDao.upsert(updated)
        syncManager.enqueueUpsert(EntityType.PLAN, updated.id, json.encodeToString(updated))
    }

    suspend fun deletePlan(plan: MaintenancePlanEntity) {
        planDao.deleteById(plan.id)
        syncManager.enqueueDelete(EntityType.PLAN, plan.id)
    }

    /**
     * Mark a plan as done: updates last-done values and creates a maintenance record,
     * so the activity also appears in the timeline, costs and achievements.
     */
    suspend fun completePlan(
        plan: MaintenancePlanEntity,
        date: Long,
        odometer: Long,
        cost: Long,
        workshop: String = ""
    ): String {
        val recordId = addRecord(
            RecordInput(
                vehicleId = plan.vehicleId,
                title = plan.title,
                category = plan.category,
                recordType = RecordTypes.SERVICE,
                date = date,
                odometer = odometer,
                partsCost = cost,
                workshop = workshop,
                note = "انجام طبق برنامه نگهداری"
            )
        )
        updatePlan(plan.copy(lastDoneDate = date, lastDoneOdometer = odometer))
        return recordId
    }
}

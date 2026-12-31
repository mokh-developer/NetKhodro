package com.m.netkhodro.feature.components.data

import com.m.netkhodro.core.database.PartDao
import com.m.netkhodro.core.database.PartEntity
import com.m.netkhodro.core.sync.EntityType
import com.m.netkhodro.core.sync.SyncManager
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class PartInput(
    val vehicleId: String,
    val name: String,
    val brand: String = "",
    val model: String = "",
    val partNumber: String = "",
    val installDate: Long,
    val installOdometer: Long,
    val expectedLifeKm: Long? = null,
    val expectedLifeMonths: Int? = null,
    val purchasePrice: Long = 0,
    val installCost: Long = 0,
    val note: String = ""
)

@Singleton
class PartRepository @Inject constructor(
    private val partDao: PartDao,
    private val syncManager: SyncManager,
    private val json: Json
) {
    fun observeParts(vehicleId: String): Flow<List<PartEntity>> = partDao.observeByVehicle(vehicleId)

    suspend fun addPart(input: PartInput): String {
        val now = System.currentTimeMillis()
        val part = PartEntity(
            id = UUID.randomUUID().toString(),
            vehicleId = input.vehicleId,
            name = input.name.trim(),
            brand = input.brand,
            model = input.model,
            partNumber = input.partNumber,
            installDate = input.installDate,
            installOdometer = input.installOdometer,
            expectedLifeKm = input.expectedLifeKm,
            expectedLifeMonths = input.expectedLifeMonths,
            purchasePrice = input.purchasePrice,
            installCost = input.installCost,
            note = input.note,
            createdAt = now,
            updatedAt = now,
            syncStatus = syncManager.newEntitySyncStatus()
        )
        partDao.upsert(part)
        syncManager.enqueueUpsert(EntityType.PART, part.id, json.encodeToString(part))
        return part.id
    }

    suspend fun updatePart(part: PartEntity) {
        val updated = part.copy(updatedAt = System.currentTimeMillis(), syncStatus = syncManager.newEntitySyncStatus())
        partDao.upsert(updated)
        syncManager.enqueueUpsert(EntityType.PART, updated.id, json.encodeToString(updated))
    }

    suspend fun deletePart(part: PartEntity) {
        partDao.deleteById(part.id)
        syncManager.enqueueDelete(EntityType.PART, part.id)
    }
}

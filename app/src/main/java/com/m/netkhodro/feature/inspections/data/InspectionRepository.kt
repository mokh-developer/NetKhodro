package com.m.netkhodro.feature.inspections.data

import com.m.netkhodro.core.database.InspectionDao
import com.m.netkhodro.core.database.InspectionEntity
import com.m.netkhodro.core.database.InspectionItemEntity
import com.m.netkhodro.core.sync.EntityType
import com.m.netkhodro.core.sync.SyncManager
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class InspectionItemInput(val name: String, val status: String, val note: String = "")

@Singleton
class InspectionRepository @Inject constructor(
    private val inspectionDao: InspectionDao,
    private val syncManager: SyncManager,
    private val json: Json
) {
    fun observeInspections(vehicleId: String): Flow<List<InspectionEntity>> = inspectionDao.observeByVehicle(vehicleId)
    fun observeItems(vehicleId: String): Flow<List<InspectionItemEntity>> = inspectionDao.observeItemsByVehicle(vehicleId)

    suspend fun addInspection(
        vehicleId: String,
        date: Long,
        odometer: Long,
        note: String,
        items: List<InspectionItemInput>
    ): String {
        val now = System.currentTimeMillis()
        val inspection = InspectionEntity(
            id = UUID.randomUUID().toString(),
            vehicleId = vehicleId,
            date = date,
            odometer = odometer,
            note = note,
            createdAt = now,
            updatedAt = now,
            syncStatus = syncManager.newEntitySyncStatus()
        )
        val itemEntities = items.map {
            InspectionItemEntity(
                id = UUID.randomUUID().toString(),
                inspectionId = inspection.id,
                name = it.name,
                status = it.status,
                note = it.note
            )
        }
        inspectionDao.upsertInspection(inspection)
        inspectionDao.upsertItems(itemEntities)
        syncManager.enqueueUpsert(EntityType.INSPECTION, inspection.id, json.encodeToString(inspection))
        return inspection.id
    }

    suspend fun deleteInspection(inspection: InspectionEntity) {
        inspectionDao.deleteItems(inspection.id)
        inspectionDao.deleteById(inspection.id)
        syncManager.enqueueDelete(EntityType.INSPECTION, inspection.id)
    }

    suspend fun getItems(inspectionId: String): List<InspectionItemEntity> = inspectionDao.getItems(inspectionId)
}

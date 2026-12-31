package com.m.netkhodro.core.database

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface VehicleDao {
    @Query("SELECT * FROM vehicles WHERE userId = :userId AND isArchived = 0 ORDER BY createdAt DESC")
    fun observeActive(userId: String): Flow<List<VehicleEntity>>

    @Query("SELECT * FROM vehicles WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeAll(userId: String): Flow<List<VehicleEntity>>

    @Query("SELECT * FROM vehicles WHERE id = :id")
    fun observeById(id: String): Flow<VehicleEntity?>

    @Query("SELECT * FROM vehicles WHERE id = :id")
    suspend fun getById(id: String): VehicleEntity?

    @Query("SELECT * FROM vehicles WHERE userId = :userId ORDER BY createdAt DESC")
    suspend fun getActiveOnce(userId: String): List<VehicleEntity>

    @Upsert
    suspend fun upsert(vehicle: VehicleEntity)

    @Delete
    suspend fun delete(vehicle: VehicleEntity)

    @Query("DELETE FROM vehicles WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("UPDATE vehicles SET currentOdometer = :km, updatedAt = :now WHERE id = :id AND currentOdometer < :km")
    suspend fun updateOdometer(id: String, km: Long, now: Long)

    @Query("UPDATE vehicles SET syncStatus = :status, remoteId = :remoteId WHERE id = :id")
    suspend fun markSynced(id: String, status: String, remoteId: String?)
}

@Dao
interface MaintenanceRecordDao {
    @Query("SELECT * FROM maintenance_records WHERE vehicleId = :vehicleId ORDER BY date DESC")
    fun observeByVehicle(vehicleId: String): Flow<List<MaintenanceRecordEntity>>

    @Query("SELECT * FROM maintenance_records WHERE vehicleId = :vehicleId AND recordType = :type ORDER BY date DESC")
    fun observeByType(vehicleId: String, type: String): Flow<List<MaintenanceRecordEntity>>

    @Query("SELECT * FROM maintenance_records WHERE id = :id")
    suspend fun getById(id: String): MaintenanceRecordEntity?

    @Query("SELECT * FROM maintenance_records WHERE vehicleId = :vehicleId ORDER BY date DESC")
    suspend fun getByVehicleOnce(vehicleId: String): List<MaintenanceRecordEntity>

    @Upsert
    suspend fun upsert(record: MaintenanceRecordEntity)

    @Query("DELETE FROM maintenance_records WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM maintenance_records WHERE vehicleId = :vehicleId")
    suspend fun deleteByVehicle(vehicleId: String)

    @Query("SELECT MAX(odometer) FROM maintenance_records WHERE vehicleId = :vehicleId")
    suspend fun maxOdometer(vehicleId: String): Long?

    @Query("UPDATE maintenance_records SET syncStatus = :status, remoteId = :remoteId WHERE id = :id")
    suspend fun markSynced(id: String, status: String, remoteId: String?)
}

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses WHERE vehicleId = :vehicleId ORDER BY date DESC")
    fun observeByVehicle(vehicleId: String): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE id = :id")
    fun observeById(id: String): Flow<ExpenseEntity?>

    @Query("SELECT * FROM expenses WHERE vehicleId = :vehicleId ORDER BY date DESC")
    suspend fun getByVehicleOnce(vehicleId: String): List<ExpenseEntity>

    @Upsert
    suspend fun upsert(expense: ExpenseEntity)

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM expenses WHERE vehicleId = :vehicleId")
    suspend fun deleteByVehicle(vehicleId: String)

    @Query("UPDATE expenses SET syncStatus = :status, remoteId = :remoteId WHERE id = :id")
    suspend fun markSynced(id: String, status: String, remoteId: String?)
}

@Dao
interface PartDao {
    @Query("SELECT * FROM parts WHERE vehicleId = :vehicleId ORDER BY installDate DESC")
    fun observeByVehicle(vehicleId: String): Flow<List<PartEntity>>

    @Query("SELECT * FROM parts WHERE vehicleId = :vehicleId ORDER BY installDate DESC")
    suspend fun getByVehicleOnce(vehicleId: String): List<PartEntity>

    @Upsert
    suspend fun upsert(part: PartEntity)

    @Query("DELETE FROM parts WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM parts WHERE vehicleId = :vehicleId")
    suspend fun deleteByVehicle(vehicleId: String)

    @Query("UPDATE parts SET syncStatus = :status, remoteId = :remoteId WHERE id = :id")
    suspend fun markSynced(id: String, status: String, remoteId: String?)
}

@Dao
interface OdometerDao {
    @Query("SELECT * FROM odometer_records WHERE vehicleId = :vehicleId ORDER BY date DESC")
    fun observeByVehicle(vehicleId: String): Flow<List<OdometerRecordEntity>>

    @Query("SELECT * FROM odometer_records WHERE vehicleId = :vehicleId ORDER BY date ASC")
    suspend fun getByVehicleOnce(vehicleId: String): List<OdometerRecordEntity>

    @Upsert
    suspend fun upsert(record: OdometerRecordEntity)

    @Query("DELETE FROM odometer_records WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM odometer_records WHERE vehicleId = :vehicleId")
    suspend fun deleteByVehicle(vehicleId: String)

    @Query("UPDATE odometer_records SET syncStatus = :status, remoteId = :remoteId WHERE id = :id")
    suspend fun markSynced(id: String, status: String, remoteId: String?)
}

@Dao
interface MaintenancePlanDao {
    @Query("SELECT * FROM maintenance_plans WHERE vehicleId = :vehicleId ORDER BY createdAt ASC")
    fun observeByVehicle(vehicleId: String): Flow<List<MaintenancePlanEntity>>

    @Query("SELECT * FROM maintenance_plans WHERE vehicleId = :vehicleId ORDER BY createdAt ASC")
    suspend fun getByVehicleOnce(vehicleId: String): List<MaintenancePlanEntity>

    @Query("SELECT * FROM maintenance_plans WHERE id = :id")
    suspend fun getById(id: String): MaintenancePlanEntity?

    @Upsert
    suspend fun upsert(plan: MaintenancePlanEntity)

    @Query("DELETE FROM maintenance_plans WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM maintenance_plans WHERE vehicleId = :vehicleId")
    suspend fun deleteByVehicle(vehicleId: String)

    @Query("UPDATE maintenance_plans SET syncStatus = :status, remoteId = :remoteId WHERE id = :id")
    suspend fun markSynced(id: String, status: String, remoteId: String?)
}

@Dao
interface InspectionDao {
    @Query("SELECT * FROM inspections WHERE vehicleId = :vehicleId ORDER BY date DESC")
    fun observeByVehicle(vehicleId: String): Flow<List<InspectionEntity>>

    @Query("SELECT * FROM inspections WHERE vehicleId = :vehicleId ORDER BY date DESC")
    suspend fun getByVehicleOnce(vehicleId: String): List<InspectionEntity>

    @Transaction
    @Query("SELECT * FROM inspection_items WHERE inspectionId = :inspectionId")
    suspend fun getItems(inspectionId: String): List<InspectionItemEntity>

    @Transaction
    @Query("SELECT * FROM inspection_items WHERE inspectionId IN (SELECT id FROM inspections WHERE vehicleId = :vehicleId)")
    fun observeItemsByVehicle(vehicleId: String): Flow<List<InspectionItemEntity>>

    @Upsert
    suspend fun upsertInspection(inspection: InspectionEntity)

    @Upsert
    suspend fun upsertItems(items: List<InspectionItemEntity>)

    @Query("DELETE FROM inspection_items WHERE inspectionId = :inspectionId")
    suspend fun deleteItems(inspectionId: String)

    @Query("DELETE FROM inspections WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM inspections WHERE vehicleId = :vehicleId")
    suspend fun deleteByVehicle(vehicleId: String)

    @Query("DELETE FROM inspection_items WHERE inspectionId IN (SELECT id FROM inspections WHERE vehicleId = :vehicleId)")
    suspend fun deleteItemsByVehicle(vehicleId: String)

    @Query("UPDATE inspections SET syncStatus = :status, remoteId = :remoteId WHERE id = :id")
    suspend fun markSynced(id: String, status: String, remoteId: String?)
}

@Dao
interface AchievementDao {
    @Query("SELECT * FROM achievements ORDER BY unlockedAt DESC")
    fun observeAll(): Flow<List<AchievementEntity>>

    @Query("SELECT * FROM achievements")
    suspend fun getAll(): List<AchievementEntity>

    @Upsert
    suspend fun upsert(achievement: AchievementEntity)

    @Upsert
    suspend fun upsertAll(achievements: List<AchievementEntity>)
}

@Dao
interface SyncDao {
    @Query("SELECT * FROM sync_operations WHERE status IN ('PENDING', 'SYNCING', 'FAILED') ORDER BY createdAt ASC")
    fun observeQueue(): Flow<List<SyncOperationEntity>>

    @Query("SELECT * FROM sync_operations WHERE status IN ('PENDING', 'FAILED') ORDER BY createdAt ASC LIMIT :limit")
    suspend fun getPending(limit: Int = 50): List<SyncOperationEntity>

    @Query("SELECT COUNT(*) FROM sync_operations WHERE status = 'PENDING'")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT * FROM sync_operations WHERE entityType = :type AND entityId = :entityId AND operation = :operation AND status IN ('PENDING', 'FAILED') LIMIT 1")
    suspend fun findPending(type: String, entityId: String, operation: String): SyncOperationEntity?

    @Upsert
    suspend fun upsert(operation: SyncOperationEntity)

    @Query("UPDATE sync_operations SET status = :status, attempts = attempts + 1, lastError = :error, updatedAt = :now WHERE id = :id")
    suspend fun markStatus(id: String, status: String, error: String, now: Long)

    @Query("UPDATE sync_operations SET status = :status, updatedAt = :now WHERE id = :id")
    suspend fun setStatus(id: String, status: String, now: Long)

    @Query("DELETE FROM sync_operations WHERE status = 'SYNCED'")
    suspend fun clearSynced()

    @Query("SELECT * FROM sync_operations ORDER BY createdAt DESC LIMIT 100")
    fun observeAll(): Flow<List<SyncOperationEntity>>
}

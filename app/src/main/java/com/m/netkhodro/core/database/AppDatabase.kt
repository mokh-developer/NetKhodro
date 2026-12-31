package com.m.netkhodro.core.database

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        VehicleEntity::class,
        MaintenanceRecordEntity::class,
        ExpenseEntity::class,
        PartEntity::class,
        OdometerRecordEntity::class,
        MaintenancePlanEntity::class,
        InspectionEntity::class,
        InspectionItemEntity::class,
        AchievementEntity::class,
        SyncOperationEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun vehicleDao(): VehicleDao
    abstract fun recordDao(): MaintenanceRecordDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun partDao(): PartDao
    abstract fun odometerDao(): OdometerDao
    abstract fun planDao(): MaintenancePlanDao
    abstract fun inspectionDao(): InspectionDao
    abstract fun achievementDao(): AchievementDao
    abstract fun syncDao(): SyncDao

    companion object {
        const val DB_NAME = "net_khodro.db"
    }
}

package com.m.netkhodro.core.database

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, AppDatabase.DB_NAME)
            .fallbackToDestructiveMigration()
            .build()

    @Provides fun vehicleDao(db: AppDatabase): VehicleDao = db.vehicleDao()
    @Provides fun recordDao(db: AppDatabase): MaintenanceRecordDao = db.recordDao()
    @Provides fun expenseDao(db: AppDatabase): ExpenseDao = db.expenseDao()
    @Provides fun partDao(db: AppDatabase): PartDao = db.partDao()
    @Provides fun odometerDao(db: AppDatabase): OdometerDao = db.odometerDao()
    @Provides fun planDao(db: AppDatabase): MaintenancePlanDao = db.planDao()
    @Provides fun inspectionDao(db: AppDatabase): InspectionDao = db.inspectionDao()
    @Provides fun achievementDao(db: AppDatabase): AchievementDao = db.achievementDao()
    @Provides fun syncDao(db: AppDatabase): SyncDao = db.syncDao()
}

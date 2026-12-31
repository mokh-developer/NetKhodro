package com.m.netkhodro.core.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Entity(tableName = "vehicles", indices = [Index("userId")])
@Serializable
data class VehicleEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val nickname: String,
    val vehicleType: String,
    val manufacturer: String,
    val brand: String,
    val model: String,
    val trim: String = "",
    val productionYear: Int = 0,
    val engineDisplacement: Int = 0,
    val fuelType: String = "",
    val transmissionType: String = "",
    val currentOdometer: Long = 0,
    val plate: String = "",
    val ownershipStatus: String = "",
    val usageLevel: String = "",
    val purchaseDate: Long? = null,
    val purchasePrice: Long? = null,
    val insuranceExpiry: Long? = null,
    val inspectionExpiry: Long? = null,
    val imageUri: String? = null,
    val isArchived: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
    val syncStatus: String = "LOCAL",
    val remoteId: String? = null
)

@Entity(
    tableName = "maintenance_records",
    indices = [Index("vehicleId"), Index("date"), Index("recordType")]
)
@Serializable
data class MaintenanceRecordEntity(
    @PrimaryKey val id: String,
    val vehicleId: String,
    val title: String,
    val category: String,
    val recordType: String, // SERVICE / REPAIR
    val date: Long,
    val odometer: Long,
    val description: String = "",
    val partsCost: Long = 0,
    val laborCost: Long = 0,
    val extraCost: Long = 0,
    val totalCost: Long = 0,
    val workshop: String = "",
    val technician: String = "",
    val invoiceUri: String? = null,
    val note: String = "",
    val isIssue: Boolean = false,
    val isResolved: Boolean = false,
    val isSafety: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
    val syncStatus: String = "LOCAL",
    val remoteId: String? = null
)

@Entity(tableName = "expenses", indices = [Index("vehicleId"), Index("date"), Index("category")])
@Serializable
data class ExpenseEntity(
    @PrimaryKey val id: String,
    val vehicleId: String,
    val title: String,
    val amount: Long,
    val date: Long,
    val category: String,
    val odometer: Long? = null,
    val description: String = "",
    val seller: String = "",
    val workshop: String = "",
    val invoiceUri: String? = null,
    val paymentMethod: String = "",
    val createdAt: Long,
    val updatedAt: Long,
    val syncStatus: String = "LOCAL",
    val remoteId: String? = null
)

@Entity(tableName = "parts", indices = [Index("vehicleId")])
@Serializable
data class PartEntity(
    @PrimaryKey val id: String,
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
    val note: String = "",
    val createdAt: Long,
    val updatedAt: Long,
    val syncStatus: String = "LOCAL",
    val remoteId: String? = null
)

@Entity(tableName = "odometer_records", indices = [Index("vehicleId"), Index("date")])
@Serializable
data class OdometerRecordEntity(
    @PrimaryKey val id: String,
    val vehicleId: String,
    val value: Long,
    val date: Long,
    val source: String,
    val note: String = "",
    val createdAt: Long,
    val updatedAt: Long,
    val syncStatus: String = "LOCAL",
    val remoteId: String? = null
)

@Entity(tableName = "maintenance_plans", indices = [Index("vehicleId")])
@Serializable
data class MaintenancePlanEntity(
    @PrimaryKey val id: String,
    val vehicleId: String,
    val title: String,
    val category: String,
    val intervalKm: Long? = null,
    val intervalMonths: Int? = null,
    val lastDoneDate: Long? = null,
    val lastDoneOdometer: Long? = null,
    val source: String = "MANUAL",
    val isEnabled: Boolean = true,
    val isSafety: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
    val syncStatus: String = "LOCAL",
    val remoteId: String? = null
)

@Entity(tableName = "inspections", indices = [Index("vehicleId"), Index("date")])
@Serializable
data class InspectionEntity(
    @PrimaryKey val id: String,
    val vehicleId: String,
    val date: Long,
    val odometer: Long,
    val note: String = "",
    val createdAt: Long,
    val updatedAt: Long,
    val syncStatus: String = "LOCAL",
    val remoteId: String? = null
)

@Entity(
    tableName = "inspection_items",
    foreignKeys = [
        ForeignKey(
            entity = InspectionEntity::class,
            parentColumns = ["id"],
            childColumns = ["inspectionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("inspectionId")]
)
@Serializable
data class InspectionItemEntity(
    @PrimaryKey val id: String,
    val inspectionId: String,
    val name: String,
    val status: String,
    val note: String = ""
)

@Entity(tableName = "achievements")
@Serializable
data class AchievementEntity(
    @PrimaryKey val key: String,
    val title: String,
    val description: String,
    val isUnlocked: Boolean = false,
    val unlockedAt: Long? = null
)

@Entity(tableName = "sync_operations", indices = [Index("status"), Index("entityType", "entityId")])
@Serializable
data class SyncOperationEntity(
    @PrimaryKey val id: String,
    val entityType: String,
    val entityId: String,
    val operation: String, // UPSERT / DELETE
    val payload: String,
    val status: String, // PENDING / SYNCING / SYNCED / FAILED
    val attempts: Int = 0,
    val lastError: String = "",
    val createdAt: Long,
    val updatedAt: Long
)

/** Draft of onboarding answers saved automatically between steps. */
@Serializable
data class OnboardingDraft(
    val vehicleType: String = "",
    val manufacturer: String = "",
    val brand: String = "",
    val model: String = "",
    val trim: String = "",
    val productionYear: String = "",
    val engineDisplacement: String = "",
    val fuelType: String = "",
    val transmissionType: String = "",
    val currentOdometer: String = "",
    val plate: String = "",
    val ownershipStatus: String = "",
    val usageLevel: String = "",
    val lastOilChangeKm: String = "",
    val lastOilChangeDate: Long? = null,
    val lastOilChangeWhen: String = "",
    val lastFilterChange: String = "",
    val lastBrakeService: String = "",
    val lastGearboxService: String = "",
    val lastInspection: String = "",
    val goals: Set<String> = emptySet(),
    val nickname: String = ""
)

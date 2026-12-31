package com.m.netkhodro.feature.vehicles.data

import com.m.netkhodro.core.database.*
import com.m.netkhodro.core.domain.model.PlanSources
import com.m.netkhodro.core.sync.EntityType
import com.m.netkhodro.core.sync.SyncManager
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class VehicleInput(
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
    val lastOilChangeKm: Long? = null,
    val lastOilChangeDate: Long? = null
)

@Singleton
class VehicleRepository @Inject constructor(
    private val vehicleDao: VehicleDao,
    private val planDao: MaintenancePlanDao,
    private val odometerDao: OdometerDao,
    private val recordDao: MaintenanceRecordDao,
    private val expenseDao: ExpenseDao,
    private val partDao: PartDao,
    private val inspectionDao: InspectionDao,
    private val syncManager: SyncManager,
    private val json: Json
) {
    fun observeActiveVehicles(userId: String): Flow<List<VehicleEntity>> = vehicleDao.observeActive(userId)
    fun observeAllVehicles(userId: String): Flow<List<VehicleEntity>> = vehicleDao.observeAll(userId)
    fun observeVehicle(id: String): Flow<VehicleEntity?> = vehicleDao.observeById(id)
    suspend fun getVehicle(id: String): VehicleEntity? = vehicleDao.getById(id)

    suspend fun addVehicle(userId: String, input: VehicleInput): String {
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        val vehicle = VehicleEntity(
            id = id,
            userId = userId,
            nickname = input.nickname.ifBlank { input.brand.ifBlank { "خودروی من" } },
            vehicleType = input.vehicleType,
            manufacturer = input.manufacturer,
            brand = input.brand,
            model = input.model,
            trim = input.trim,
            productionYear = input.productionYear,
            engineDisplacement = input.engineDisplacement,
            fuelType = input.fuelType,
            transmissionType = input.transmissionType,
            currentOdometer = input.currentOdometer,
            plate = input.plate,
            ownershipStatus = input.ownershipStatus,
            usageLevel = input.usageLevel,
            purchaseDate = input.purchaseDate,
            purchasePrice = input.purchasePrice,
            insuranceExpiry = input.insuranceExpiry,
            inspectionExpiry = input.inspectionExpiry,
            imageUri = input.imageUri,
            createdAt = now,
            updatedAt = now,
            syncStatus = syncManager.newEntitySyncStatus()
        )
        vehicleDao.upsert(vehicle)
        enqueueVehicle(vehicle)

        if (input.currentOdometer > 0) {
            val odometer = OdometerRecordEntity(
                id = UUID.randomUUID().toString(),
                vehicleId = id,
                value = input.currentOdometer,
                date = now,
                source = "MANUAL",
                note = "کیلومتر اولیه خودرو",
                createdAt = now,
                updatedAt = now,
                syncStatus = syncManager.newEntitySyncStatus()
            )
            odometerDao.upsert(odometer)
            syncManager.enqueueUpsert(EntityType.ODOMETER, odometer.id, json.encodeToString(odometer))
        }

        seedDefaultPlans(id, input.lastOilChangeKm, input.lastOilChangeDate, now)
        return id
    }

    suspend fun updateVehicle(existing: VehicleEntity, input: VehicleInput) {
        val now = System.currentTimeMillis()
        val updated = existing.copy(
            nickname = input.nickname.ifBlank { existing.nickname },
            vehicleType = input.vehicleType,
            manufacturer = input.manufacturer,
            brand = input.brand,
            model = input.model,
            trim = input.trim,
            productionYear = input.productionYear,
            engineDisplacement = input.engineDisplacement,
            fuelType = input.fuelType,
            transmissionType = input.transmissionType,
            currentOdometer = maxOf(existing.currentOdometer, input.currentOdometer),
            plate = input.plate,
            ownershipStatus = input.ownershipStatus,
            usageLevel = input.usageLevel,
            purchaseDate = input.purchaseDate,
            purchasePrice = input.purchasePrice,
            insuranceExpiry = input.insuranceExpiry,
            inspectionExpiry = input.inspectionExpiry,
            imageUri = input.imageUri,
            updatedAt = now,
            syncStatus = syncManager.newEntitySyncStatus()
        )
        vehicleDao.upsert(updated)
        enqueueVehicle(updated)
    }

    suspend fun renameVehicle(vehicle: VehicleEntity, nickname: String) {
        val updated = vehicle.copy(nickname = nickname.trim(), updatedAt = System.currentTimeMillis(), syncStatus = syncManager.newEntitySyncStatus())
        vehicleDao.upsert(updated)
        enqueueVehicle(updated)
    }

    suspend fun setArchived(vehicle: VehicleEntity, archived: Boolean) {
        val updated = vehicle.copy(isArchived = archived, updatedAt = System.currentTimeMillis(), syncStatus = syncManager.newEntitySyncStatus())
        vehicleDao.upsert(updated)
        enqueueVehicle(updated)
    }

    suspend fun deleteVehicle(vehicle: VehicleEntity) {
        planDao.deleteByVehicle(vehicle.id)
        odometerDao.deleteByVehicle(vehicle.id)
        recordDao.deleteByVehicle(vehicle.id)
        expenseDao.deleteByVehicle(vehicle.id)
        partDao.deleteByVehicle(vehicle.id)
        inspectionDao.deleteItemsByVehicle(vehicle.id)
        inspectionDao.deleteByVehicle(vehicle.id)
        vehicleDao.deleteById(vehicle.id)
        syncManager.enqueueDelete(EntityType.VEHICLE, vehicle.id)
    }

    private suspend fun enqueueVehicle(vehicle: VehicleEntity) {
        syncManager.enqueueUpsert(EntityType.VEHICLE, vehicle.id, json.encodeToString(vehicle))
    }

    private suspend fun seedDefaultPlans(vehicleId: String, lastOilKm: Long?, lastOilDate: Long?, now: Long) {
        // These intervals are common defaults and are fully editable by the user.
        data class Seed(val title: String, val category: String, val km: Long?, val months: Int?, val safety: Boolean)
        val seeds = listOf(
            Seed("تعویض روغن موتور", "روغن موتور", 5000, 6, false),
            Seed("تعویض فیلتر هوا", "فیلتر هوا", 15000, 12, false),
            Seed("تعویض روغن گیربکس", "روغن گیربکس", 40000, 24, false),
            Seed("سرویس سیستم ترمز", "سیستم ترمز", 20000, 12, true),
            Seed("بازرسی فنی دوره‌ای", "سیستم فرمان", null, 12, true)
        )
        seeds.forEachIndexed { index, seed ->
            val isOil = index == 0
            val plan = MaintenancePlanEntity(
                id = UUID.randomUUID().toString(),
                vehicleId = vehicleId,
                title = seed.title,
                category = seed.category,
                intervalKm = seed.km,
                intervalMonths = seed.months,
                lastDoneDate = if (isOil) lastOilDate else null,
                lastDoneOdometer = if (isOil) lastOilKm else null,
                source = PlanSources.MANUAL,
                isEnabled = true,
                isSafety = seed.safety,
                createdAt = now + index,
                updatedAt = now + index,
                syncStatus = syncManager.newEntitySyncStatus()
            )
            planDao.upsert(plan)
            syncManager.enqueueUpsert(EntityType.PLAN, plan.id, json.encodeToString(plan))
        }
    }
}

sealed class OdometerResult {
    data class Success(val km: Long) : OdometerResult()
    data class Error(val message: String, val canForce: Boolean = false) : OdometerResult()
}

@Singleton
class OdometerRepository @Inject constructor(
    private val odometerDao: OdometerDao,
    private val vehicleDao: VehicleDao,
    private val recordDao: MaintenanceRecordDao,
    private val expenseDao: ExpenseDao,
    private val syncManager: SyncManager,
    private val json: Json
) {
    fun observeRecords(vehicleId: String): Flow<List<OdometerRecordEntity>> = odometerDao.observeByVehicle(vehicleId)

    /**
     * Add an odometer reading. Decrease is always rejected (must correct the old entry).
     * An unrealistically fast increase is rejected unless [force] is true.
     */
    suspend fun addRecord(
        vehicleId: String,
        km: Long,
        date: Long,
        source: String,
        note: String = "",
        force: Boolean = false
    ): OdometerResult {
        if (km <= 0) return OdometerResult.Error("کیلومتر باید بزرگ‌تر از صفر باشد.")
        val existing = odometerDao.getByVehicleOnce(vehicleId)
        val previous = existing.filter { it.date <= date }.maxByOrNull { it.date } ?: existing.maxByOrNull { it.date }
        if (previous != null) {
            val days = ((date - previous.date) / 86_400_000L).coerceAtLeast(0)
            when (com.m.netkhodro.core.domain.logic.OdometerAnalytics.validate(previous.value, km, days)) {
                com.m.netkhodro.core.domain.logic.OdometerValidation.DECREASE ->
                    return OdometerResult.Error(
                        "کیلومتر واردشده از آخرین ثبت (${com.m.netkhodro.core.utils.PersianUtils.formatNumber(previous.value)}) کمتر است. اگر ثبت قبلی اشتباه بوده، آن را اصلاح کنید."
                    )
                com.m.netkhodro.core.domain.logic.OdometerValidation.TOO_FAST -> if (!force) {
                    return OdometerResult.Error(
                        "افزایش کیلومتر نسبت به تاریخ قبلی غیرمنطقی است. اگر عدد درست است، ثبت را تأیید کنید.",
                        canForce = true
                    )
                }
                else -> Unit
            }
        }
        val now = System.currentTimeMillis()
        val record = OdometerRecordEntity(
            id = UUID.randomUUID().toString(),
            vehicleId = vehicleId,
            value = km,
            date = date,
            source = source,
            note = note,
            createdAt = now,
            updatedAt = now,
            syncStatus = syncManager.newEntitySyncStatus()
        )
        odometerDao.upsert(record)
        syncManager.enqueueUpsert(EntityType.ODOMETER, record.id, json.encodeToString(record))
        refreshVehicleOdometer(vehicleId)
        return OdometerResult.Success(km)
    }

    /** Correct an existing record (allows fixing a mistaken entry). */
    suspend fun correctRecord(updated: OdometerRecordEntity) {
        val now = System.currentTimeMillis()
        val copy = updated.copy(updatedAt = now, syncStatus = syncManager.newEntitySyncStatus())
        odometerDao.upsert(copy)
        syncManager.enqueueUpsert(EntityType.ODOMETER, copy.id, json.encodeToString(copy))
        refreshVehicleOdometer(copy.vehicleId)
    }

    suspend fun deleteRecord(record: OdometerRecordEntity) {
        odometerDao.deleteById(record.id)
        syncManager.enqueueDelete(EntityType.ODOMETER, record.id)
        refreshVehicleOdometer(record.vehicleId)
    }

    /** Set vehicle odometer to the highest known reading from all sources. */
    suspend fun refreshVehicleOdometer(vehicleId: String) {
        val odometerMax = odometerDao.getByVehicleOnce(vehicleId).maxOfOrNull { it.value } ?: 0
        val recordMax = recordDao.getByVehicleOnce(vehicleId).filter { it.recordType != "REPAIR" || true }.maxOfOrNull { it.odometer } ?: 0
        val expenseMax = expenseDao.getByVehicleOnce(vehicleId).maxOfOrNull { it.odometer ?: 0 } ?: 0
        val max = maxOf(odometerMax, recordMax, expenseMax)
        val vehicle = vehicleDao.getById(vehicleId) ?: return
        if (max > 0 && max != vehicle.currentOdometer) {
            val updated = vehicle.copy(
                currentOdometer = max,
                updatedAt = System.currentTimeMillis(),
                syncStatus = syncManager.newEntitySyncStatus()
            )
            vehicleDao.upsert(updated)
            syncManager.enqueueUpsert(EntityType.VEHICLE, updated.id, json.encodeToString(updated))
        }
    }
}

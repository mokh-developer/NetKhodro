package com.m.netkhodro.feature.reports.data

import com.m.netkhodro.core.database.*
import com.m.netkhodro.core.domain.logic.*
import com.m.netkhodro.core.domain.model.InspectionStatuses
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject
import javax.inject.Singleton

data class VehicleSnapshot(
    val vehicle: VehicleEntity,
    val records: List<MaintenanceRecordEntity>,
    val expenses: List<ExpenseEntity>,
    val parts: List<PartEntity>,
    val odometerRecords: List<OdometerRecordEntity>,
    val plans: List<MaintenancePlanEntity>,
    val inspections: List<InspectionEntity>,
    val inspectionItems: List<InspectionItemEntity>
)

data class VehicleAnalysis(
    val serviceDues: List<ServiceDue>,
    val partDues: List<PartDue>,
    val costItems: List<CostItem>,
    val costSummary: CostSummary,
    val health: HealthAssessment,
    val readiness: ReadinessAssessment,
    val tco: TcoResult,
    val odometerStats: OdometerStats,
    val lastInspectionDate: Long?,
    val worstInspectionStatus: String?
)

/** Pure computation of all indexes from a vehicle snapshot. Testable without Android. */
object VehicleAnalyzer {
    fun analyze(
        snapshot: VehicleSnapshot,
        reminderDaysBefore: Int = 14,
        reminderKmBefore: Long = 500,
        now: Long = System.currentTimeMillis()
    ): VehicleAnalysis {
        val vehicle = snapshot.vehicle
        val serviceDues = MaintenanceScheduler.evaluateAll(
            snapshot.plans, vehicle.currentOdometer, now, reminderDaysBefore, reminderKmBefore
        )
        val partDues = snapshot.parts.map {
            MaintenanceScheduler.evaluatePart(it, vehicle.currentOdometer, now, reminderDaysBefore, reminderKmBefore)
        }.sortedBy { partStatusOrder(it.status) }

        val costItems = CostAnalytics.itemsFrom(snapshot.expenses, snapshot.records)
        val costSummary = CostAnalytics.summarize(costItems, vehicle.currentOdometer, now)

        val lastInspection = snapshot.inspections.maxByOrNull { it.date }
        val latestItems = if (lastInspection != null) {
            snapshot.inspectionItems.filter { it.inspectionId == lastInspection.id }
        } else emptyList()
        val worstStatus = worstInspectionStatus(latestItems.map { it.status })

        val assessmentInput = AssessmentInput(
            serviceDues = serviceDues,
            records = snapshot.records,
            partDues = partDues,
            lastInspectionDate = lastInspection?.date,
            worstInspectionStatus = worstStatus,
            odometerRecordsCount = snapshot.odometerRecords.size,
            hasPlans = snapshot.plans.isNotEmpty(),
            now = now
        )
        val health = HealthCalculator.evaluate(assessmentInput)
        val readiness = ReadinessCalculator.evaluate(assessmentInput)

        val tco = EconomicCalculator.calculate(
            TcoInput(
                purchasePrice = vehicle.purchasePrice,
                saleValue = null,
                ownershipStart = vehicle.purchaseDate,
                items = costItems,
                currentOdometer = vehicle.currentOdometer,
                now = now
            )
        )
        val odometerStats = OdometerAnalytics.analyze(snapshot.odometerRecords)

        return VehicleAnalysis(
            serviceDues = serviceDues,
            partDues = partDues,
            costItems = costItems,
            costSummary = costSummary,
            health = health,
            readiness = readiness,
            tco = tco,
            odometerStats = odometerStats,
            lastInspectionDate = lastInspection?.date,
            worstInspectionStatus = worstStatus
        )
    }

    fun worstInspectionStatus(statuses: List<String>): String? {
        if (statuses.isEmpty()) return null
        val rank = mapOf(
            InspectionStatuses.OK to 0,
            InspectionStatuses.CHECK to 1,
            InspectionStatuses.REPAIR to 2,
            InspectionStatuses.CRITICAL to 3
        )
        return statuses.maxByOrNull { rank[it] ?: 0 }
    }

    private fun partStatusOrder(status: DueStatus): Int = when (status) {
        DueStatus.OVERDUE -> 0
        DueStatus.DUE_SOON -> 1
        DueStatus.UNKNOWN -> 2
        DueStatus.OK -> 3
    }
}

@Singleton
class VehicleAnalyticsRepository @Inject constructor(
    private val vehicleDao: VehicleDao,
    private val recordDao: MaintenanceRecordDao,
    private val expenseDao: ExpenseDao,
    private val partDao: PartDao,
    private val odometerDao: OdometerDao,
    private val planDao: MaintenancePlanDao,
    private val inspectionDao: InspectionDao
) {
    private data class Base(
        val vehicle: VehicleEntity?,
        val records: List<MaintenanceRecordEntity>,
        val expenses: List<ExpenseEntity>,
        val parts: List<PartEntity>,
        val odometerRecords: List<OdometerRecordEntity>
    )

    private data class Extra(
        val plans: List<MaintenancePlanEntity>,
        val inspections: List<InspectionEntity>,
        val items: List<InspectionItemEntity>
    )

    fun observeSnapshot(vehicleId: String): Flow<VehicleSnapshot?> {
        val base = combine(
            vehicleDao.observeById(vehicleId),
            recordDao.observeByVehicle(vehicleId),
            expenseDao.observeByVehicle(vehicleId),
            partDao.observeByVehicle(vehicleId),
            odometerDao.observeByVehicle(vehicleId)
        ) { v, r, e, p, o -> Base(v, r, e, p, o) }

        val extra = combine(
            planDao.observeByVehicle(vehicleId),
            inspectionDao.observeByVehicle(vehicleId),
            inspectionDao.observeItemsByVehicle(vehicleId)
        ) { plans, inspections, items -> Extra(plans, inspections, items) }

        return combine(base, extra) { b, x ->
            val v = b.vehicle ?: return@combine null
            VehicleSnapshot(v, b.records, b.expenses, b.parts, b.odometerRecords, x.plans, x.inspections, x.items)
        }
    }
}

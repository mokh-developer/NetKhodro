package com.m.netkhodro.core.domain.logic

import com.m.netkhodro.core.database.MaintenancePlanEntity
import com.m.netkhodro.core.database.PartEntity
import com.m.netkhodro.core.utils.JalaliDate
import com.m.netkhodro.core.utils.JalaliDateUtils

enum class DueStatus(val label: String) {
    OK("در برنامه"),
    DUE_SOON("نزدیک موعد"),
    OVERDUE("عقب‌افتاده"),
    UNKNOWN("بدون سابقه")
}

enum class DueBasis { TIME, KM, BOTH }

data class ServiceDue(
    val planId: String,
    val title: String,
    val category: String,
    val isSafety: Boolean,
    val nextDueDate: Long?,
    val nextDueOdometer: Long?,
    val remainingDays: Int?,
    val remainingKm: Long?,
    val status: DueStatus,
    val basis: DueBasis,
    val intervalKm: Long?,
    val intervalMonths: Int?
)

data class PartDue(
    val part: PartEntity,
    val nextReplaceDate: Long?,
    val nextReplaceOdometer: Long?,
    val remainingDays: Int?,
    val remainingKm: Long?,
    val status: DueStatus
)

/**
 * Maintenance scheduler. Every plan can have a time interval, a kilometer interval, or both.
 * When both exist, whichever comes first is the basis of the due status.
 */
object MaintenanceScheduler {
    const val DEFAULT_WARN_DAYS = 14
    const val DEFAULT_WARN_KM = 500L

    fun evaluate(
        plan: MaintenancePlanEntity,
        currentOdometer: Long,
        now: Long = System.currentTimeMillis(),
        warnDays: Int = DEFAULT_WARN_DAYS,
        warnKm: Long = DEFAULT_WARN_KM
    ): ServiceDue {
        val today = JalaliDateUtils.today()
        val nextDate: Long? = if (plan.intervalMonths != null && plan.intervalMonths > 0 && plan.lastDoneDate != null) {
            val base = JalaliDateUtils.fromMillis(plan.lastDoneDate)
            val next = JalaliDateUtils.plusMonths(base, plan.intervalMonths)
            JalaliDateUtils.toMillis(next)
        } else null

        val nextKm: Long? = if (plan.intervalKm != null && plan.intervalKm > 0 && plan.lastDoneOdometer != null) {
            plan.lastDoneOdometer + plan.intervalKm
        } else null

        val remainingDays = nextDate?.let {
            JalaliDateUtils.daysBetween(today, JalaliDateUtils.fromMillis(it))
        }
        val remainingKm = nextKm?.let { it - currentOdometer }

        val status = when {
            nextDate == null && nextKm == null -> DueStatus.UNKNOWN
            (remainingDays != null && remainingDays <= 0) || (remainingKm != null && remainingKm <= 0) -> DueStatus.OVERDUE
            (remainingDays != null && remainingDays <= warnDays) || (remainingKm != null && remainingKm <= warnKm) -> DueStatus.DUE_SOON
            else -> DueStatus.OK
        }

        val basis = when {
            nextDate != null && nextKm != null -> DueBasis.BOTH
            nextDate != null -> DueBasis.TIME
            else -> DueBasis.KM
        }

        return ServiceDue(
            planId = plan.id,
            title = plan.title,
            category = plan.category,
            isSafety = plan.isSafety,
            nextDueDate = nextDate,
            nextDueOdometer = nextKm,
            remainingDays = remainingDays,
            remainingKm = remainingKm,
            status = status,
            basis = basis,
            intervalKm = plan.intervalKm,
            intervalMonths = plan.intervalMonths
        )
    }

    fun evaluateAll(
        plans: List<MaintenancePlanEntity>,
        currentOdometer: Long,
        now: Long = System.currentTimeMillis(),
        warnDays: Int = DEFAULT_WARN_DAYS,
        warnKm: Long = DEFAULT_WARN_KM
    ): List<ServiceDue> = plans.filter { it.isEnabled }.map { evaluate(it, currentOdometer, now, warnDays, warnKm) }
        .sortedWith(compareBy({ statusOrder(it.status) }, { it.remainingDays ?: Int.MAX_VALUE }, { it.remainingKm ?: Long.MAX_VALUE }))

    private fun statusOrder(status: DueStatus): Int = when (status) {
        DueStatus.OVERDUE -> 0
        DueStatus.DUE_SOON -> 1
        DueStatus.UNKNOWN -> 2
        DueStatus.OK -> 3
    }

    /** Compute the due state of a consumable part. */
    fun evaluatePart(
        part: PartEntity,
        currentOdometer: Long,
        now: Long = System.currentTimeMillis(),
        warnDays: Int = DEFAULT_WARN_DAYS,
        warnKm: Long = DEFAULT_WARN_KM
    ): PartDue {
        val today = JalaliDateUtils.today()
        val nextDate = if (part.expectedLifeMonths != null && part.expectedLifeMonths > 0) {
            JalaliDateUtils.toMillis(
                JalaliDateUtils.plusMonths(JalaliDateUtils.fromMillis(part.installDate), part.expectedLifeMonths)
            )
        } else null
        val nextKm = if (part.expectedLifeKm != null && part.expectedLifeKm > 0) {
            part.installOdometer + part.expectedLifeKm
        } else null
        val remainingDays = nextDate?.let { JalaliDateUtils.daysBetween(today, JalaliDateUtils.fromMillis(it)) }
        val remainingKm = nextKm?.let { it - currentOdometer }
        val status = when {
            nextDate == null && nextKm == null -> DueStatus.OK
            (remainingDays != null && remainingDays <= 0) || (remainingKm != null && remainingKm <= 0) -> DueStatus.OVERDUE
            (remainingDays != null && remainingDays <= warnDays) || (remainingKm != null && remainingKm <= warnKm) -> DueStatus.DUE_SOON
            else -> DueStatus.OK
        }
        return PartDue(part, nextDate, nextKm, remainingDays, remainingKm, status)
    }
}

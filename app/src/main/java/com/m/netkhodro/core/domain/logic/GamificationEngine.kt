package com.m.netkhodro.core.domain.logic

import com.m.netkhodro.core.database.ExpenseEntity
import com.m.netkhodro.core.database.InspectionEntity
import com.m.netkhodro.core.database.MaintenanceRecordEntity
import com.m.netkhodro.core.database.OdometerRecordEntity
import com.m.netkhodro.core.database.VehicleEntity
import com.m.netkhodro.core.utils.JalaliDate
import com.m.netkhodro.core.utils.JalaliDateUtils

data class Badge(
    val key: String,
    val title: String,
    val description: String,
    val unlocked: Boolean,
    val progress: Int,
    val target: Int
)

data class Mission(
    val key: String,
    val title: String,
    val target: Int,
    val progress: Int,
    val done: Boolean
)

data class GamificationSummary(
    val points: Int,
    val levelTitle: String,
    val streakDays: Int,
    val badges: List<Badge>,
    val missions: List<Mission>,
    val totalRecords: Int
)

data class GamificationInput(
    val vehicles: List<VehicleEntity>,
    val records: List<MaintenanceRecordEntity>,
    val expenses: List<ExpenseEntity>,
    val odometerRecords: List<OdometerRecordEntity>,
    val inspections: List<InspectionEntity>,
    val overdueServiceCount: Int,
    val now: Long = System.currentTimeMillis()
)

/**
 * Care points, badges, monthly missions and streaks.
 * Points reward honest documentation only; no artificial actions are suggested.
 */
object GamificationEngine {
    fun evaluate(input: GamificationInput): GamificationSummary {
        val today = JalaliDateUtils.today()
        val monthStart = JalaliDateUtils.toMillis(JalaliDate(today.year, today.month, 1))
        val monthEnd = JalaliDateUtils.toMillis(JalaliDateUtils.plusMonths(JalaliDate(today.year, today.month, 1), 1))

        val recordsCount = input.records.size
        val odometerCount = input.odometerRecords.size
        val expenseCount = input.expenses.size
        val inspectionCount = input.inspections.size

        val completeProfileCount = input.vehicles.count { v ->
            v.plate.isNotBlank() && v.insuranceExpiry != null && v.inspectionExpiry != null && v.purchaseDate != null
        }

        val badges = listOf(
            Badge("first_service", "اولین سرویس", "اولین سرویس یا تعمیر خودرو را ثبت کردی.", recordsCount >= 1, recordsCount.coerceAtMost(1), 1),
            Badge("regular_keeper", "مراقب همیشگی", "پنج سرویس یا تعمیر ثبت کن.", recordsCount >= 5, recordsCount.coerceAtMost(5), 5),
            Badge("odometer_logger", "ثبت‌کننده منظم کیلومتر", "پنج بار کیلومتر خودرو را ثبت کن.", odometerCount >= 5, odometerCount.coerceAtMost(5), 5),
            Badge(
                "maintenance_champion", "قهرمان نگهداری", "پانزده عملیات ثبت کن و سرویس عقب‌افتاده نداشته باش.",
                recordsCount >= 15 && input.overdueServiceCount == 0,
                recordsCount.coerceAtMost(15), 15
            ),
            Badge("complete_profile", "پرونده کامل خودرو", "مشخصات، بیمه، معاینه فنی و تاریخ خرید خودرو را کامل کن.", completeProfileCount >= 1, completeProfileCount.coerceAtMost(1), 1),
            Badge("cost_master", "استاد کنترل هزینه", "ده هزینه ثبت کن و هزینه هر کیلومتر را فعال کن.", expenseCount >= 10, expenseCount.coerceAtMost(10), 10)
        )

        val monthRecords = input.records.count { it.date in monthStart until monthEnd }
        val monthOdometer = input.odometerRecords.count { it.date in monthStart until monthEnd }
        val monthExpenses = input.expenses.count { it.date in monthStart until monthEnd }
        val monthInspections = input.inspections.count { it.date in monthStart until monthEnd }

        val missions = listOf(
            Mission("month_records", "ثبت ۲ سرویس یا تعمیر در این ماه", 2, monthRecords.coerceAtMost(2), monthRecords >= 2),
            Mission("month_odometer", "ثبت ۴ کیلومتر در این ماه", 4, monthOdometer.coerceAtMost(4), monthOdometer >= 4),
            Mission("month_expenses", "ثبت ۳ هزینه در این ماه", 3, monthExpenses.coerceAtMost(3), monthExpenses >= 3),
            Mission("month_inspection", "انجام ۱ بازرسی در این ماه", 1, monthInspections.coerceAtMost(1), monthInspections >= 1)
        )

        val unlockedBadges = badges.count { it.unlocked }
        val points = recordsCount * 10 + odometerCount * 5 + expenseCount * 3 + inspectionCount * 15 + unlockedBadges * 20
        val levelTitle = when {
            points >= 350 -> "قهرمان نگهداری"
            points >= 150 -> "نگهبان خودرو"
            points >= 50 -> "مراقب خودرو"
            else -> "تازه‌کار"
        }

        return GamificationSummary(
            points = points,
            levelTitle = levelTitle,
            streakDays = calculateStreak(input),
            badges = badges,
            missions = missions,
            totalRecords = recordsCount + odometerCount + expenseCount + inspectionCount
        )
    }

    /** Number of consecutive days with at least one recorded activity, ending today or yesterday. */
    fun calculateStreak(input: GamificationInput): Int {
        val dates = mutableListOf<Long>()
        dates += input.records.map { it.date }
        dates += input.expenses.map { it.date }
        dates += input.odometerRecords.map { it.date }
        dates += input.inspections.map { it.date }
        if (dates.isEmpty()) return 0
        val days = dates.map { JalaliDateUtils.fromMillis(it) }.distinct().sortedDescending()
        val today = JalaliDateUtils.today()
        val first = days.first()
        val gap = JalaliDateUtils.daysBetween(first, today)
        if (gap > 1) return 0
        var streak = 1
        var cursor = first
        for (i in 1 until days.size) {
            val d = days[i]
            if (JalaliDateUtils.daysBetween(d, cursor) == 1) {
                streak++
                cursor = d
            } else if (JalaliDateUtils.daysBetween(d, cursor) > 1) {
                break
            }
        }
        return streak
    }
}

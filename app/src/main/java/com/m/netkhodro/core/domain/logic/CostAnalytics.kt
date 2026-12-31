package com.m.netkhodro.core.domain.logic

import com.m.netkhodro.core.database.ExpenseEntity
import com.m.netkhodro.core.database.MaintenanceRecordEntity
import com.m.netkhodro.core.domain.model.ExpenseCategories
import com.m.netkhodro.core.domain.model.RecordTypes
import com.m.netkhodro.core.utils.JalaliDate
import com.m.netkhodro.core.utils.JalaliDateUtils

data class CostItem(
    val id: String,
    val title: String,
    val amount: Long,
    val date: Long,
    val category: String,
    val odometer: Long? = null
)

data class CostAnomaly(
    val category: String?,
    val currentAmount: Long,
    val previousAverage: Long,
    val increasePercent: Int
)

data class MonthTotal(
    val label: String,
    val startMillis: Long,
    val total: Long
)

data class CostSummary(
    val total: Long,
    val currentMonth: Long,
    val lastMonth: Long,
    val currentYear: Long,
    val byCategory: List<Pair<String, Long>>,
    val costPerKm: Long?,
    val monthlyAverage: Long?,
    val dailyAverage: Long?,
    val activeMonths: Int,
    val monthTotals: List<MonthTotal>,
    val anomalies: List<CostAnomaly>,
    val changeVsLastMonthPercent: Int?,
    val hasData: Boolean
)

/**
 * Cost analytics for one vehicle. Record costs (services/repairs) and standalone expenses
 * are combined here. This is the single source of truth for cost calculations.
 */
object CostAnalytics {

    fun itemsFrom(expenses: List<ExpenseEntity>, records: List<MaintenanceRecordEntity>): List<CostItem> {
        val fromExpenses = expenses.map {
            CostItem(it.id, it.title, it.amount, it.date, it.category, it.odometer)
        }
        val fromRecords = records.filter { it.totalCost > 0 }.map {
            CostItem(
                id = it.id,
                title = it.title,
                amount = it.totalCost,
                date = it.date,
                category = if (it.recordType == RecordTypes.REPAIR) ExpenseCategories.REPAIRS else ExpenseCategories.MAINTENANCE,
                odometer = it.odometer
            )
        }
        return (fromExpenses + fromRecords).sortedBy { it.date }
    }

    fun summarize(
        items: List<CostItem>,
        currentOdometer: Long,
        now: Long = System.currentTimeMillis()
    ): CostSummary {
        val today = JalaliDateUtils.fromMillis(now)
        val currentMonthStart = JalaliDateUtils.toMillis(JalaliDate(today.year, today.month, 1))
        val nextMonthStart = JalaliDateUtils.toMillis(JalaliDateUtils.plusMonths(today, 1).copy(day = 1))
        val lastMonthDate = JalaliDateUtils.plusMonths(today, -1)
        val lastMonthStart = JalaliDateUtils.toMillis(JalaliDate(lastMonthDate.year, lastMonthDate.month, 1))
        val yearStart = JalaliDateUtils.toMillis(JalaliDate(today.year, 1, 1))
        val yearEnd = JalaliDateUtils.toMillis(JalaliDate(today.year + 1, 1, 1))

        val total = items.sumOf { it.amount }
        val currentMonth = items.filter { it.date in currentMonthStart until nextMonthStart }.sumOf { it.amount }
        val lastMonth = items.filter { it.date in lastMonthStart until currentMonthStart }.sumOf { it.amount }
        val currentYear = items.filter { it.date in yearStart until yearEnd }.sumOf { it.amount }

        val byCategory = items.groupBy { it.category }
            .map { (cat, list) -> cat to list.sumOf { it.amount } }
            .sortedByDescending { it.second }

        // Cost per km is only shown when odometer data is meaningful.
        val costPerKm: Long? = if (currentOdometer >= 100) total / currentOdometer else null

        val monthTotals: List<MonthTotal> = buildList {
            for (offset in 5 downTo 0) {
                val d = JalaliDateUtils.plusMonths(JalaliDate(today.year, today.month, 1), -offset)
                val start = JalaliDateUtils.toMillis(d)
                val end = JalaliDateUtils.toMillis(JalaliDateUtils.plusMonths(d, 1))
                val sum = items.filter { it.date in start until end }.sumOf { it.amount }
                add(MonthTotal("${JalaliDateUtils.monthName(d.month)} ${com.m.netkhodro.core.utils.PersianUtils.toPersianDigits(d.year)}", start, sum))
            }
        }

        // Active months: from first cost item month (or current month) to now.
        val activeMonths: Int = if (items.isEmpty()) 0 else {
            val first = JalaliDateUtils.fromMillis(items.minOf { it.date })
            val months = (today.year - first.year) * 12 + (today.month - first.month) + 1
            months.coerceAtLeast(1)
        }
        // Monthly average uses at least 3 months to avoid misleading numbers from a single month.
        val monthlyAverage: Long? = if (items.isEmpty()) null else total / activeMonths.coerceAtLeast(1)
        val dailyAverage: Long? = if (items.isEmpty()) null else {
            val firstDay = JalaliDateUtils.fromMillis(items.minOf { it.date })
            val days = JalaliDateUtils.daysBetween(firstDay, today).coerceAtLeast(1)
            total / days
        }

        val changePercent: Int? = if (lastMonth > 0) {
            ((currentMonth - lastMonth) * 100.0 / lastMonth).toInt()
        } else null

        // Cost anomaly: this month compared with the average of the previous three complete months.
        val anomalies = mutableListOf<CostAnomaly>()
        if (activeMonths >= 3) {
            val prevStarts = (-3..-1).map { off ->
                val d = JalaliDateUtils.plusMonths(JalaliDate(today.year, today.month, 1), off)
                JalaliDateUtils.toMillis(d) to JalaliDateUtils.toMillis(JalaliDateUtils.plusMonths(d, 1))
            }
            val prevMonthly = prevStarts.map { (s, e) -> items.filter { it.date in s until e }.sumOf { it.amount } }
            val nonZeroCount = prevMonthly.count { it > 0 }
            val prevAvg = if (prevMonthly.isEmpty()) 0 else prevMonthly.sum() / prevMonthly.size
            if (nonZeroCount >= 2 && prevAvg > 0 && currentMonth > prevAvg * 1.5) {
                anomalies += CostAnomaly(
                    category = null,
                    currentAmount = currentMonth,
                    previousAverage = prevAvg,
                    increasePercent = ((currentMonth - prevAvg) * 100.0 / prevAvg).toInt()
                )
            }
            // Per-category anomaly (e.g. repairs)
            val categories = items.map { it.category }.distinct()
            for (cat in categories) {
                val prevCat = prevStarts.map { (s, e) ->
                    items.filter { it.category == cat && it.date in s until e }.sumOf { it.amount }
                }
                val prevCatAvg = if (prevCat.isEmpty()) 0 else prevCat.sum() / prevCat.size
                val currentCat = items.filter { it.category == cat && it.date in currentMonthStart until nextMonthStart }.sumOf { it.amount }
                if (prevCat.count { it > 0 } >= 2 && prevCatAvg > 0 && currentCat > prevCatAvg * 1.5) {
                    anomalies += CostAnomaly(
                        category = cat,
                        currentAmount = currentCat,
                        previousAverage = prevCatAvg,
                        increasePercent = ((currentCat - prevCatAvg) * 100.0 / prevCatAvg).toInt()
                    )
                }
            }
        }

        return CostSummary(
            total = total,
            currentMonth = currentMonth,
            lastMonth = lastMonth,
            currentYear = currentYear,
            byCategory = byCategory,
            costPerKm = costPerKm,
            monthlyAverage = monthlyAverage,
            dailyAverage = dailyAverage,
            activeMonths = activeMonths,
            monthTotals = monthTotals,
            anomalies = anomalies.distinctBy { it.category },
            changeVsLastMonthPercent = changePercent,
            hasData = items.isNotEmpty()
        )
    }

    /** Average monthly cost over the last [months] complete months (excluding the current partial month). */
    fun averageOfPreviousMonths(items: List<CostItem>, now: Long, months: Int = 3): Long? {
        val today = JalaliDateUtils.fromMillis(now)
        val totals = (-months..-1).map { off ->
            val d = JalaliDateUtils.plusMonths(JalaliDate(today.year, today.month, 1), off)
            val start = JalaliDateUtils.toMillis(d)
            val end = JalaliDateUtils.toMillis(JalaliDateUtils.plusMonths(d, 1))
            items.filter { it.date in start until end }.sumOf { it.amount }
        }
        if (totals.all { it == 0L }) return null
        val nonZero = totals.filter { it > 0 }
        if (nonZero.size < 2) return null
        return totals.sum() / totals.size
    }
}

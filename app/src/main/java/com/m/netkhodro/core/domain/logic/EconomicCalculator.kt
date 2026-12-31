package com.m.netkhodro.core.domain.logic

import com.m.netkhodro.core.utils.JalaliDate
import com.m.netkhodro.core.utils.JalaliDateUtils
import kotlin.math.sqrt

data class ForecastRange(
    val months: Int,
    val expected: Long,
    val low: Long,
    val high: Long,
    val confidenceLabel: String
)

data class TcoInput(
    val purchasePrice: Long?,
    val saleValue: Long?,
    val ownershipStart: Long?,
    val items: List<CostItem>,
    val currentOdometer: Long,
    val now: Long = System.currentTimeMillis(),
    val upcomingCostEstimate: Long = 0
)

data class TcoResult(
    val runningCost: Long,
    val purchasePrice: Long?,
    val saleValue: Long?,
    val totalOwnership: Long,
    val netCost: Long?,
    val monthly: Long?,
    val yearly: Long?,
    val perKm: Long?,
    val monthsOwned: Int,
    val byCategory: List<Pair<String, Long>>,
    val forecast: ForecastRange?,
    val limitations: List<String>
)

/** Total cost of ownership (TCO) and future cost forecast for one vehicle. */
object EconomicCalculator {

    fun calculate(input: TcoInput): TcoResult {
        val limitations = mutableListOf<String>()
        val runningCost = input.items.sumOf { it.amount }
        val purchase = input.purchasePrice
        if (purchase == null || purchase <= 0) {
            limitations += "قیمت خرید ثبت نشده است؛ هزینه مالکیت بدون قیمت خرید محاسبه شده است."
        }
        val totalOwnership = runningCost + (purchase ?: 0)
        val netCost = if (purchase != null && input.saleValue != null) totalOwnership - input.saleValue else null
        if (input.saleValue == null) {
            limitations += "ارزش فروش تخمینی ثبت نشده است؛ هزینه خالص مالکیت محاسبه نشده است."
        }

        val today = JalaliDateUtils.fromMillis(input.now)
        val startMillis = input.ownershipStart ?: input.items.minOfOrNull { it.date }
        val monthsOwned: Int = if (startMillis == null) 0 else {
            val start = JalaliDateUtils.fromMillis(startMillis)
            val months = (today.year - start.year) * 12 + (today.month - start.month) + 1
            months.coerceAtLeast(1)
        }
        val monthly = if (monthsOwned > 0) totalOwnership / monthsOwned else null
        val yearly = monthly?.times(12)

        val perKm = if (input.currentOdometer >= 100) runningCost / input.currentOdometer else {
            limitations += "کیلومتر خودرو برای محاسبه هزینه هر کیلومتر کافی نیست."
            null
        }
        if (input.items.isEmpty()) {
            limitations += "هنوز هزینه‌ای برای این خودرو ثبت نشده است."
        }

        val byCategory = input.items.groupBy { it.category }
            .map { (c, list) -> c to list.sumOf { it.amount } }
            .sortedByDescending { it.second }

        val forecast = if (input.items.isNotEmpty()) forecast(input.items, input.now, 6, input.upcomingCostEstimate) else null

        return TcoResult(
            runningCost = runningCost,
            purchasePrice = purchase,
            saleValue = input.saleValue,
            totalOwnership = totalOwnership,
            netCost = netCost,
            monthly = monthly,
            yearly = yearly,
            perKm = perKm,
            monthsOwned = monthsOwned,
            byCategory = byCategory,
            forecast = forecast,
            limitations = limitations
        )
    }

    /**
     * Forecast future costs from the last months of real data, with an uncertainty range.
     * When there is little data the range is wider and confidence is lower.
     */
    fun forecast(
        items: List<CostItem>,
        now: Long = System.currentTimeMillis(),
        months: Int = 3,
        upcomingCostEstimate: Long = 0
    ): ForecastRange? {
        if (items.isEmpty()) return null
        val today = JalaliDateUtils.fromMillis(now)
        val monthlyTotals = (-6..-1).map { off ->
            val d = JalaliDateUtils.plusMonths(JalaliDate(today.year, today.month, 1), off)
            val start = JalaliDateUtils.toMillis(d)
            val end = JalaliDateUtils.toMillis(JalaliDateUtils.plusMonths(d, 1))
            items.filter { it.date in start until end }.sumOf { it.amount }
        }
        val monthsWithData = monthlyTotals.count { it > 0 }
        if (monthsWithData == 0) {
            // Fall back to the most recent item month to avoid a false zero forecast.
            val latest = items.maxOf { it.date }
            val base = items.filter { it.date >= latest - 30L * 86_400_000L }.sumOf { it.amount }
            if (base <= 0) return null
            return ForecastRange(
                months = months,
                expected = base * months + upcomingCostEstimate,
                low = (base * months * 0.6).toLong(),
                high = (base * months * 1.6).toLong() + upcomingCostEstimate,
                confidenceLabel = "کم"
            )
        }
        val avg = monthlyTotals.sum() / monthsWithData.coerceAtLeast(1)
        val variance = monthlyTotals.map { (it - avg) * (it - avg) }.sum() / 6.0
        val stdDev = sqrt(variance)
        var uncertainty = maxOf(stdDev, avg * 0.15)
        val confidence: String = when {
            monthsWithData < 3 -> {
                uncertainty += avg * 0.25
                "کم"
            }
            monthsWithData < 5 -> "متوسط"
            else -> "مناسب"
        }
        val expected = avg * months + upcomingCostEstimate
        val margin = (uncertainty * months).toLong()
        return ForecastRange(
            months = months,
            expected = expected,
            low = (expected - margin).coerceAtLeast(0),
            high = expected + margin,
            confidenceLabel = confidence
        )
    }
}

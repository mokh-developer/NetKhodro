package com.m.netkhodro.core.domain.logic

import com.m.netkhodro.core.database.ExpenseEntity
import com.m.netkhodro.core.database.MaintenanceRecordEntity
import com.m.netkhodro.core.database.OdometerRecordEntity
import com.m.netkhodro.core.utils.JalaliDateUtils
import kotlin.math.roundToLong

enum class OdometerValidation { OK, DECREASE, TOO_FAST }

data class OdometerStats(
    val latestKm: Long,
    val recordsCount: Int,
    val avgDailyKm: Double?,
    val avgMonthlyKm: Double?,
    val avgYearlyKm: Double?,
    val suspiciousCount: Int,
    val trend: List<Pair<Long, Long>>
)

data class OdometerPrediction(
    val targetKm: Long,
    val predictedDate: Long?,
    val uncertaintyDays: Int?,
    val basis: String
)

object OdometerAnalytics {
    private const val MAX_REASONABLE_DAILY_KM = 600.0

    /**
     * Validate a new odometer entry against the previous one.
     * An entry is irrational when it is lower than the previous value,
     * or when it implies an impossible daily driving rate.
     */
    fun validate(previousKm: Long?, newKm: Long, daysBetween: Long): OdometerValidation {
        if (newKm < 0) return OdometerValidation.DECREASE
        if (previousKm == null) return OdometerValidation.OK
        if (newKm < previousKm) return OdometerValidation.DECREASE
        if (newKm == previousKm) return OdometerValidation.OK
        if (daysBetween <= 0) {
            return if (newKm - previousKm > 1000) OdometerValidation.TOO_FAST else OdometerValidation.OK
        }
        val rate = (newKm - previousKm).toDouble() / daysBetween
        return if (rate > MAX_REASONABLE_DAILY_KM) OdometerValidation.TOO_FAST else OdometerValidation.OK
    }

    fun analyze(records: List<OdometerRecordEntity>): OdometerStats {
        val sorted = records.sortedBy { it.date }
        if (sorted.isEmpty()) {
            return OdometerStats(0, 0, null, null, null, 0, emptyList())
        }
        val latest = sorted.maxByOrNull { it.date }!!
        var suspicious = 0
        for (i in 1 until sorted.size) {
            val prev = sorted[i - 1]
            val cur = sorted[i]
            val days = ((cur.date - prev.date) / 86_400_000L).coerceAtLeast(0)
            if (validate(prev.value, cur.value, days) != OdometerValidation.OK) suspicious++
        }
        val first = sorted.first()
        val totalDays = ((latest.date - first.date) / 86_400_000L)
        val kmDiff = (latest.value - first.value).coerceAtLeast(0)
        val avgDaily: Double? = if (sorted.size >= 2 && totalDays > 0 && kmDiff > 0) kmDiff.toDouble() / totalDays else null

        return OdometerStats(
            latestKm = latest.value,
            recordsCount = sorted.size,
            avgDailyKm = avgDaily,
            avgMonthlyKm = avgDaily?.times(30.4),
            avgYearlyKm = avgDaily?.times(365),
            suspiciousCount = suspicious,
            trend = sorted.map { it.date to it.value }
        )
    }

    /** Predict the date a target odometer will be reached from real records. */
    fun predictDate(records: List<OdometerRecordEntity>, targetKm: Long, now: Long = System.currentTimeMillis()): OdometerPrediction {
        val stats = analyze(records)
        val daily = stats.avgDailyKm
        if (daily == null || daily <= 0) {
            return OdometerPrediction(targetKm, null, null, "داده کافی برای تخمین وجود ندارد؛ حداقل دو ثبت کیلومتر با فاصله زمانی لازم است.")
        }
        val remaining = targetKm - stats.latestKm
        if (remaining <= 0) return OdometerPrediction(targetKm, now, 0, "این کیلومتر رسیده یا گذشته است.")
        val days = (remaining / daily).roundToLong()
        val predicted = now + days * 86_400_000L
        // Uncertainty grows when the average is based on few records.
        val uncertainty = when {
            stats.recordsCount < 3 -> (days * 0.45).roundToLong().coerceAtLeast(7)
            stats.recordsCount < 5 -> (days * 0.25).roundToLong().coerceAtLeast(5)
            else -> (days * 0.15).roundToLong().coerceAtLeast(3)
        }.toInt()
        return OdometerPrediction(
            targetKm = targetKm,
            predictedDate = predicted,
            uncertaintyDays = uncertainty,
            basis = "بر اساس میانگین ${PersianNumberBridge.oneDecimal(daily)} کیلومتر در روز از ${stats.recordsCount} ثبت واقعی"
        )
    }

    /** Build synthetic odometer records from service/repair records and expenses (fuel). */
    fun collectKnownOdometerPoints(
        odometerRecords: List<OdometerRecordEntity>,
        maintenanceRecords: List<MaintenanceRecordEntity>,
        expenses: List<ExpenseEntity>
    ): List<Pair<Long, Long>> {
        val points = mutableListOf<Pair<Long, Long>>()
        odometerRecords.forEach { if (it.value > 0) points += it.date to it.value }
        maintenanceRecords.forEach { if (it.odometer > 0) points += it.date to it.odometer }
        expenses.forEach { e -> e.odometer?.let { if (it > 0) points += e.date to it } }
        return points.distinct().sortedBy { it.first }
    }
}

/** Tiny bridge so domain messages can format decimals without Android/Compose. */
object PersianNumberBridge {
    fun oneDecimal(value: Double): String =
        com.m.netkhodro.core.utils.PersianUtils.toPersianDigits(
            (kotlin.math.round(value * 10) / 10.0).toString().removeSuffix(".0")
        )

    fun daysUntil(targetDate: Long, now: Long = System.currentTimeMillis()): Int =
        JalaliDateUtils.daysBetween(JalaliDateUtils.fromMillis(now), JalaliDateUtils.fromMillis(targetDate))
}

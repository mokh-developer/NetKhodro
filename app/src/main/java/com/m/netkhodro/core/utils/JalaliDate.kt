package com.m.netkhodro.core.utils

import java.util.Calendar
import java.util.TimeZone

data class JalaliDate(val year: Int, val month: Int, val day: Int) : Comparable<JalaliDate> {
    override fun compareTo(other: JalaliDate): Int {
        if (year != other.year) return year.compareTo(other.year)
        if (month != other.month) return month.compareTo(other.month)
        return day.compareTo(other.day)
    }
}

/**
 * Jalali (Shamsi) calendar conversion and formatting.
 * Pure Kotlin implementation (based on the well-known jalaali algorithm), testable on JVM.
 */
object JalaliDateUtils {
    private val monthNames = arrayOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
    )

    private val breaks = intArrayOf(
        -61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181, 1210,
        1635, 2060, 2097, 2192, 2262, 2324, 2394, 2456, 3178
    )

    private fun div(a: Int, b: Int): Int = a / b
    private fun mod(a: Int, b: Int): Int = a % b

    private data class JalCal(val leap: Int, val gy: Int, val march: Int)
    private data class GregorianDate(val gy: Int, val gm: Int, val gd: Int)

    private fun jalCal(jy: Int): JalCal {
        val bl = breaks.size
        val gy = jy + 621
        var leapJ = -14
        var jp = breaks[0]
        var jump = 0
        var i = 1
        while (i < bl) {
            val jm = breaks[i]
            jump = jm - jp
            if (jy < jm) break
            leapJ += div(jump, 33) * 8 + div(mod(jump, 33), 4)
            jp = jm
            i++
        }
        var n = jy - jp
        leapJ += div(n, 33) * 8 + div(mod(n, 33) + 3, 4)
        if (mod(jump, 33) == 4 && jump - n == 4) leapJ += 1
        val leapG = div(gy, 4) - div((div(gy, 100) + 1) * 3, 4) - 150
        val march = 20 + leapJ - leapG
        if (jump - n < 6) n = n - jump + div(jump + 4, 33) * 33
        var leap = mod(mod(n + 1, 33) - 1, 4)
        if (leap == -1) leap = 4
        return JalCal(leap, gy, march)
    }

    /** Gregorian date to absolute day number (JDN-like). */
    private fun g2d(gy: Int, gm: Int, gd: Int): Int {
        var d = div((gy + div(gm - 8, 6) + 100100) * 1461, 4) +
            div(153 * mod(gm + 9, 12) + 2, 5) + gd - 34840408
        d -= div(div(gy + 100100 + div(gm - 8, 6), 100) * 3, 4) - 752
        return d
    }

    private fun d2g(jdn: Int): GregorianDate {
        var j = 4 * jdn + 139361631
        j += div(div(4 * jdn + 183187720, 146097) * 3, 4) * 4 - 3908
        val i = div(mod(j, 1461), 4) * 5 + 308
        val gd = div(mod(i, 153), 5) + 1
        val gm = mod(div(i, 153), 12) + 1
        val gy = div(j, 1461) - 100100 + div(8 - gm, 6)
        return GregorianDate(gy, gm, gd)
    }

    private fun j2d(jy: Int, jm: Int, jd: Int): Int {
        val r = jalCal(jy)
        return g2d(r.gy, 3, r.march) + (jm - 1) * 31 - div(jm, 7) * (jm - 7) + jd - 1
    }

    private fun d2j(jdn: Int): JalaliDate {
        val gy = d2g(jdn).gy
        var jy = gy - 621
        val r = jalCal(jy)
        val jdn1f = g2d(gy, 3, r.march)
        var k = jdn - jdn1f
        if (k >= 0) {
            if (k <= 185) {
                return JalaliDate(jy, 1 + div(k, 31), mod(k, 31) + 1)
            }
            k -= 186
        } else {
            jy -= 1
            k += 179
            if (r.leap == 1) k += 1
        }
        return JalaliDate(jy, 7 + div(k, 30), mod(k, 30) + 1)
    }

    fun toJalali(gy: Int, gm: Int, gd: Int): JalaliDate = d2j(g2d(gy, gm, gd))

    fun toGregorian(date: JalaliDate): Triple<Int, Int, Int> {
        val g = d2g(j2d(date.year, date.month, date.day))
        return Triple(g.gy, g.gm, g.gd)
    }

    fun isLeapYear(jy: Int): Boolean = jalCal(jy).leap == 0

    fun monthLength(jy: Int, jm: Int): Int = when {
        jm <= 6 -> 31
        jm <= 11 -> 30
        isLeapYear(jy) -> 30
        else -> 29
    }

    fun monthName(month: Int): String = monthNames[(month - 1).coerceIn(0, 11)]

    /** Convert a date to epoch millis at local midnight. */
    fun toMillis(date: JalaliDate, timeZone: TimeZone = TimeZone.getDefault()): Long {
        val (gy, gm, gd) = toGregorian(date)
        val cal = Calendar.getInstance(timeZone)
        cal.clear()
        cal.set(gy, gm - 1, gd, 0, 0, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun fromMillis(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): JalaliDate {
        val cal = Calendar.getInstance(timeZone)
        cal.timeInMillis = millis
        return toJalali(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
    }

    fun today(timeZone: TimeZone = TimeZone.getDefault()): JalaliDate = fromMillis(System.currentTimeMillis(), timeZone)

    /** Persian-digit formatted date: ۱۴۰۵/۰۳/۱۲ */
    fun format(millis: Long): String {
        val d = fromMillis(millis)
        return PersianUtils.toPersianDigits(
            "%04d/%02d/%02d".format(d.year, d.month, d.day)
        )
    }

    fun format(date: JalaliDate): String = PersianUtils.toPersianDigits(
        "%04d/%02d/%02d".format(date.year, date.month, date.day)
    )

    /** ۱۲ خرداد ۱۴۰۵ */
    fun formatLong(millis: Long): String {
        val d = fromMillis(millis)
        return "${PersianUtils.toPersianDigits(d.day)} ${monthName(d.month)} ${PersianUtils.toPersianDigits(d.year)}"
    }

    fun formatLong(date: JalaliDate): String =
        "${PersianUtils.toPersianDigits(date.day)} ${monthName(date.month)} ${PersianUtils.toPersianDigits(date.year)}"

    fun formatMonthYear(millis: Long): String {
        val d = fromMillis(millis)
        return "${monthName(d.month)} ${PersianUtils.toPersianDigits(d.year)}"
    }

    fun dayOfWeekName(millis: Long): String {
        val cal = Calendar.getInstance()
        cal.timeInMillis = millis
        val names = arrayOf("شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه")
        // Calendar.SATURDAY == 7; map Saturday to index 0
        val index = (cal.get(Calendar.DAY_OF_WEEK) + 1) % 7
        return names[index]
    }

    fun daysBetween(from: JalaliDate, to: JalaliDate): Int = j2d(to.year, to.month, to.day) - j2d(from.year, from.month, from.day)

    fun plusDays(date: JalaliDate, days: Int): JalaliDate = d2j(j2d(date.year, date.month, date.day) + days)

    fun plusMonths(date: JalaliDate, months: Int): JalaliDate {
        val total = (date.year * 12 + (date.month - 1)) + months
        val ny = total / 12
        val nm = total % 12 + 1
        val nd = date.day.coerceAtMost(monthLength(ny, nm))
        return JalaliDate(ny, nm, nd)
    }

    fun startOfMonth(date: JalaliDate): JalaliDate = JalaliDate(date.year, date.month, 1)

    /** Parse a Jalali date written as ۱۴۰۲/۰۵/۱۲ or 1402-5-12. Returns null when invalid. */
    fun parseJalali(input: String): JalaliDate? {
        val normalized = PersianUtils.toEnglishDigits(input).trim().replace("-", "/")
        val parts = normalized.split("/").filter { it.isNotBlank() }
        if (parts.size != 3) return null
        val year = parts[0].toIntOrNull() ?: return null
        val month = parts[1].toIntOrNull() ?: return null
        val day = parts[2].toIntOrNull() ?: return null
        if (year !in 1300..1500 || month !in 1..12) return null
        if (day !in 1..monthLength(year, month)) return null
        return JalaliDate(year, month, day)
    }

    fun startOfYear(date: JalaliDate): JalaliDate = JalaliDate(date.year, 1, 1)

    /** Start of today in epoch millis. */
    fun startOfTodayMillis(): Long = toMillis(today())

    fun daysInCurrentMonthMillis(): Pair<Long, Long> {
        val t = today()
        val start = toMillis(JalaliDate(t.year, t.month, 1))
        val end = toMillis(plusMonths(JalaliDate(t.year, t.month, 1), 1))
        return start to end
    }

    fun daysInCurrentYearMillis(): Pair<Long, Long> {
        val t = today()
        val start = toMillis(JalaliDate(t.year, 1, 1))
        val end = toMillis(JalaliDate(t.year + 1, 1, 1))
        return start to end
    }
}

package com.m.netkhodro.core.utils

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * Pure, testable helpers for Persian digits and currency formatting.
 * All UI numbers must pass through these helpers.
 */
object PersianUtils {
    private val persianDigits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')
    private val arabicDigits = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')

    private val separatorFormat = DecimalFormat("#,###", DecimalFormatSymbols(Locale.US))

    fun toPersianDigits(input: String): String = buildString(input.length) {
        for (ch in input) {
            when {
                ch in '0'..'9' -> append(persianDigits[ch - '0'])
                ch in arabicDigits -> append(persianDigits[arabicDigits.indexOf(ch)])
                else -> append(ch)
            }
        }
    }

    fun toPersianDigits(value: Long): String = toPersianDigits(value.toString())
    fun toPersianDigits(value: Int): String = toPersianDigits(value.toString())

    fun toEnglishDigits(input: String): String = buildString(input.length) {
        for (ch in input) {
            when {
                ch in persianDigits -> append(('0' + persianDigits.indexOf(ch)))
                ch in arabicDigits -> append(('0' + arabicDigits.indexOf(ch)))
                else -> append(ch)
            }
        }
    }

    /** Format a number with Persian digits and thousands separators. */
    fun formatNumber(value: Long): String = toPersianDigits(separatorFormat.format(value))

    /** Format an amount in Toman, e.g. "۱٬۲۵۰٬۰۰۰ تومان". */
    fun formatToman(amount: Long): String = "${formatNumber(amount)} تومان"

    /** Short Toman format for tight spaces (million / thousand). */
    fun formatTomanShort(amount: Long): String {
        val abs = kotlin.math.abs(amount)
        return when {
            abs >= 1_000_000_000L -> "${formatOneDecimal(amount / 1_000_000_000.0)} میلیارد تومان"
            abs >= 1_000_000L -> "${formatOneDecimal(amount / 1_000_000.0)} میلیون تومان"
            abs >= 1_000L -> "${formatOneDecimal(amount / 1_000.0)} هزار تومان"
            else -> "${formatNumber(amount)} تومان"
        }
    }

    private fun formatOneDecimal(value: Double): String {
        val rounded = kotlin.math.round(value * 10.0) / 10.0
        val text = if (rounded == rounded.toLong().toDouble()) {
            rounded.toLong().toString()
        } else {
            String.format(Locale.US, "%.1f", rounded)
        }
        return toPersianDigits(text)
    }

    /** Parse a user-entered number that may contain Persian digits and separators. */
    fun parseNumber(input: String): Long? {
        val cleaned = toEnglishDigits(input)
            .replace(",", "")
            .replace("٬", "")
            .replace("،", "")
            .replace(" ", "")
            .trim()
        if (cleaned.isEmpty()) return null
        return cleaned.toLongOrNull()
    }

    /** Convert an odometer or mileage number to Persian digits with separators. */
    fun formatKm(km: Long): String = "${formatNumber(km)} کیلومتر"

    fun isValidIranianMobile(mobile: String): Boolean {
        val normalized = toEnglishDigits(mobile).trim()
        return Regex("^09\\d{9}$").matches(normalized)
    }

    fun normalizeMobile(mobile: String): String = toEnglishDigits(mobile).filter { it.isDigit() }
}

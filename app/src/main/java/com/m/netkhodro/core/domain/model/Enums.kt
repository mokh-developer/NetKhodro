package com.m.netkhodro.core.domain.model

/** Shared domain constants with Persian labels. */
object VehicleTypes {
    const val SEDAN = "SEDAN"
    const val SUV = "SUV"
    const val PICKUP = "PICKUP"
    const val VAN = "VAN"
    const val OTHER = "OTHER"

    val all = listOf(SEDAN, SUV, PICKUP, VAN, OTHER)
    fun label(code: String): String = when (code) {
        SEDAN -> "سواری"
        SUV -> "شاسی‌بلند"
        PICKUP -> "وانت"
        VAN -> "ون"
        else -> "سایر"
    }
}

object FuelTypes {
    const val GASOLINE = "GASOLINE"
    const val DIESEL = "DIESEL"
    const val HYBRID = "HYBRID"
    const val ELECTRIC = "ELECTRIC"
    const val CNG = "CNG"

    val all = listOf(GASOLINE, DIESEL, HYBRID, ELECTRIC, CNG)
    fun label(code: String): String = when (code) {
        GASOLINE -> "بنزینی"
        DIESEL -> "دیزلی"
        HYBRID -> "هیبریدی"
        ELECTRIC -> "برقی"
        CNG -> "دوگانه‌سوز (CNG)"
        else -> "نامشخص"
    }
}

object TransmissionTypes {
    const val MANUAL = "MANUAL"
    const val AUTOMATIC = "AUTOMATIC"
    const val CVT = "CVT"
    const val DCT = "DCT"

    val all = listOf(MANUAL, AUTOMATIC, CVT, DCT)
    fun label(code: String): String = when (code) {
        MANUAL -> "دنده‌ای"
        AUTOMATIC -> "اتوماتیک"
        CVT -> "CVT"
        DCT -> "دنده‌ای خودکار (DCT)"
        else -> "نامشخص"
    }
}

object OwnershipStatuses {
    const val JUST_BOUGHT = "JUST_BOUGHT"
    const val LESS_THAN_YEAR = "LESS_THAN_YEAR"
    const val MORE_THAN_YEAR = "MORE_THAN_YEAR"
    const val ORIGINAL_OWNER = "ORIGINAL_OWNER"

    val all = listOf(JUST_BOUGHT, LESS_THAN_YEAR, MORE_THAN_YEAR, ORIGINAL_OWNER)
    fun label(code: String): String = when (code) {
        JUST_BOUGHT -> "تازه خریداری شده"
        LESS_THAN_YEAR -> "کمتر از یک سال"
        MORE_THAN_YEAR -> "بیش از یک سال"
        ORIGINAL_OWNER -> "مالک از زمان خرید اولیه"
        else -> "نامشخص"
    }
}

object UsageLevels {
    const val LOW = "LOW"
    const val NORMAL = "NORMAL"
    const val HIGH = "HIGH"
    const val HEAVY = "HEAVY"

    val all = listOf(LOW, NORMAL, HIGH, HEAVY)
    fun label(code: String): String = when (code) {
        LOW -> "استفاده کم"
        NORMAL -> "استفاده معمولی"
        HIGH -> "استفاده زیاد"
        HEAVY -> "استفاده سنگین و روزانه"
        else -> "نامشخص"
    }
}

object RecordTypes {
    const val SERVICE = "SERVICE"
    const val REPAIR = "REPAIR"

    fun label(code: String): String = when (code) {
        SERVICE -> "سرویس دوره‌ای"
        REPAIR -> "تعمیر"
        else -> "عملیات"
    }
}

object MaintenanceCategories {
    val serviceCategories = listOf(
        "روغن موتور", "فیلتر روغن", "فیلتر هوا", "فیلتر کابین", "فیلتر سوخت",
        "شمع و جرقه‌زنی", "روغن گیربکس", "دیفرانسیل", "سیستم خنک‌کننده",
        "باتری", "تسمه‌ها", "سیستم فرمان", "سیستم تعلیق", "سیستم ترمز",
        "لاستیک‌ها", "کولر", "سیستم برق", "چراغ‌ها", "اگزوز", "سایر سرویس‌ها"
    )

    val repairCategories = listOf(
        "موتور", "گیربکس", "جلوبندی", "سیستم ترمز", "برق", "سیستم سوخت‌رسانی",
        "خنک‌کننده", "فرمان", "بدنه", "تهویه مطبوع", "سایر تعمیرات"
    )

    /** Categories related to driving safety. */
    val safetyCategories = setOf("سیستم ترمز", "سیستم فرمان", "لاستیک‌ها", "سیستم تعلیق", "جلوبندی", "چراغ‌ها")

    fun categoriesFor(recordType: String): List<String> =
        if (recordType == RecordTypes.REPAIR) repairCategories else serviceCategories
}

object ExpenseCategories {
    const val MAINTENANCE = "MAINTENANCE"
    const val REPAIRS = "REPAIRS"
    const val PARTS = "PARTS"
    const val OIL_FILTER = "OIL_FILTER"
    const val TIRES = "TIRES"
    const val BATTERY = "BATTERY"
    const val FUEL = "FUEL"
    const val INSURANCE = "INSURANCE"
    const val INSPECTION = "INSPECTION"
    const val TOLLS = "TOLLS"
    const val CAR_WASH = "CAR_WASH"
    const val BODY_PAINT = "BODY_PAINT"
    const val PARKING = "PARKING"
    const val OTHER = "OTHER"

    val all = listOf(
        MAINTENANCE, REPAIRS, PARTS, OIL_FILTER, TIRES, BATTERY, FUEL, INSURANCE,
        INSPECTION, TOLLS, CAR_WASH, BODY_PAINT, PARKING, OTHER
    )

    fun label(code: String): String = when (code) {
        MAINTENANCE -> "نگهداری"
        REPAIRS -> "تعمیرات"
        PARTS -> "قطعات"
        OIL_FILTER -> "روغن و فیلتر"
        TIRES -> "لاستیک"
        BATTERY -> "باتری"
        FUEL -> "سوخت"
        INSURANCE -> "بیمه"
        INSPECTION -> "معاینه فنی"
        TOLLS -> "عوارض"
        CAR_WASH -> "کارواش"
        BODY_PAINT -> "بدنه و رنگ"
        PARKING -> "پارکینگ"
        else -> "سایر هزینه‌ها"
    }
}

object PaymentMethods {
    const val CASH = "CASH"
    const val CARD = "CARD"
    const val ONLINE = "ONLINE"
    const val INSTALLMENT = "INSTALLMENT"

    val all = listOf(CASH, CARD, ONLINE, INSTALLMENT)
    fun label(code: String): String = when (code) {
        CASH -> "نقدی"
        CARD -> "کارت بانکی"
        ONLINE -> "پرداخت آنلاین"
        INSTALLMENT -> "اقساطی"
        else -> "نامشخص"
    }
}

object OdometerSources {
    const val MANUAL = "MANUAL"
    const val SERVICE = "SERVICE"
    const val REPAIR = "REPAIR"
    const val FUEL = "FUEL"
    const val PERIODIC = "PERIODIC"

    fun label(code: String): String = when (code) {
        MANUAL -> "ثبت دستی"
        SERVICE -> "هنگام سرویس"
        REPAIR -> "هنگام تعمیر"
        FUEL -> "هنگام سوخت‌گیری"
        PERIODIC -> "ثبت دوره‌ای"
        else -> "ثبت کیلومتر"
    }
}

object PlanSources {
    const val MANUFACTURER = "MANUFACTURER"
    const val MECHANIC = "MECHANIC"
    const val MANUAL = "MANUAL"

    val all = listOf(MANUFACTURER, MECHANIC, MANUAL)
    fun label(code: String): String = when (code) {
        MANUFACTURER -> "دفترچه سازنده"
        MECHANIC -> "توصیه تعمیرکار"
        MANUAL -> "تنظیم دستی"
        else -> "نامشخص"
    }
}

object InspectionStatuses {
    const val OK = "OK"
    const val CHECK = "CHECK"
    const val REPAIR = "REPAIR"
    const val CRITICAL = "CRITICAL"

    val all = listOf(OK, CHECK, REPAIR, CRITICAL)
    fun label(code: String): String = when (code) {
        OK -> "سالم"
        CHECK -> "نیازمند بررسی"
        REPAIR -> "نیازمند تعمیر"
        CRITICAL -> "بحرانی"
        else -> "نامشخص"
    }
}

object InspectionChecklist {
    val defaultItems = listOf(
        "روغن موتور", "آب رادیاتور", "باتری", "لاستیک‌ها", "ترمز",
        "نشتی مایعات", "تسمه‌ها", "صدای موتور", "چراغ‌های هشدار",
        "سیستم فرمان", "سیستم تعلیق"
    )
}

object SyncStatus {
    const val LOCAL = "LOCAL"       // ذخیره‌شده در دستگاه (حالت محلی)
    const val PENDING = "PENDING"   // در انتظار ارسال
    const val SYNCING = "SYNCING"   // در حال همگام‌سازی
    const val SYNCED = "SYNCED"     // همگام‌شده
    const val FAILED = "FAILED"     // دارای خطا

    fun label(code: String): String = when (code) {
        LOCAL -> "ذخیره‌شده در دستگاه"
        PENDING -> "در انتظار ارسال"
        SYNCING -> "در حال همگام‌سازی"
        SYNCED -> "همگام‌شده"
        FAILED -> "دارای خطا"
        else -> "نامشخص"
    }
}

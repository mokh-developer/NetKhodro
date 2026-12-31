package com.m.netkhodro.core.domain.logic

import com.m.netkhodro.core.database.MaintenanceRecordEntity
import com.m.netkhodro.core.domain.model.InspectionStatuses

enum class HealthLevel(val label: String) {
    GOOD("مناسب"),
    NEEDS_ATTENTION("نیازمند توجه"),
    URGENT("نیازمند رسیدگی فوری"),
    INSUFFICIENT_DATA("اطلاعات ناکافی")
}

data class HealthAssessment(
    val level: HealthLevel,
    val score: Int?,
    val reasons: List<String>,
    val actions: List<String>,
    val disclaimer: String
)

enum class ReadinessLevel(val label: String) {
    READY("آماده استفاده بر اساس اطلاعات موجود"),
    NEEDS_CHECK("نیازمند بررسی"),
    MAJOR_ISSUE("دارای مشکل مهم"),
    UNKNOWN("آماده‌به‌کاری نامشخص")
}

data class ReadinessAssessment(
    val level: ReadinessLevel,
    val reasons: List<String>,
    val actions: List<String>,
    val safetyWarning: String?
)

data class AssessmentInput(
    val serviceDues: List<ServiceDue>,
    val records: List<MaintenanceRecordEntity>,
    val partDues: List<PartDue>,
    val lastInspectionDate: Long?,
    val worstInspectionStatus: String?,
    val odometerRecordsCount: Int,
    val hasPlans: Boolean,
    val now: Long = System.currentTimeMillis(),
    val inspectionOverdueDays: Int = 365
)

/**
 * «شاخص سلامت نگهداری» — Maintenance-record health index.
 * It reflects recorded maintenance data only. It does not claim real mechanical health.
 */
object HealthCalculator {
    private const val DISCLAIMER =
        "این شاخص فقط بر اساس اطلاعات ثبت‌شده توسط شماست و جایگزین بازدید فنی و تشخیص مکانیک نیست."

    fun evaluate(input: AssessmentInput): HealthAssessment {
        val openIssues = input.records.filter { it.isIssue && !it.isResolved }
        val openSafetyIssues = openIssues.filter { it.isSafety }
        val overdue = input.serviceDues.filter { it.status == DueStatus.OVERDUE }
        val overdueSafety = overdue.filter { it.isSafety }
        val dueSoon = input.serviceDues.filter { it.status == DueStatus.DUE_SOON }
        val overdueParts = input.partDues.filter { it.status == DueStatus.OVERDUE }
        val hasAnyData = input.records.isNotEmpty() || input.hasPlans ||
            input.lastInspectionDate != null || input.odometerRecordsCount > 0

        if (!hasAnyData) {
            return HealthAssessment(
                level = HealthLevel.INSUFFICIENT_DATA,
                score = null,
                reasons = listOf("هنوز سرویس، بازرسی یا برنامه‌ای برای این خودرو ثبت نشده است."),
                actions = listOf("اولین سرویس یا بازرسی خودرو را ثبت کنید تا شاخص سلامت محاسبه شود."),
                disclaimer = DISCLAIMER
            )
        }

        val reasons = mutableListOf<String>()
        val actions = mutableListOf<String>()
        var score = 100

        if (openSafetyIssues.isNotEmpty()) {
            score -= 35
            reasons += "${com.m.netkhodro.core.utils.PersianUtils.toPersianDigits(openSafetyIssues.size)} ایراد ایمنی حل‌نشده ثبت شده است."
            actions += "ایراد ایمنی را در اولین فرصت بررسی و رفع کنید."
        }
        openIssues.filter { !it.isSafety }.forEach {
            score -= 8
        }
        if (openIssues.any { !it.isSafety }) {
            reasons += "${com.m.netkhodro.core.utils.PersianUtils.toPersianDigits(openIssues.count { !it.isSafety })} ایراد حل‌نشده ثبت شده است."
            actions += "ایرادهای باز را پس از رفع، در پرونده خودرو «حل‌شده» کنید."
        }
        if (overdueSafety.isNotEmpty()) {
            score -= 22 * overdueSafety.size
            reasons += "سرویس ایمنی عقب‌افتاده: ${overdueSafety.joinToString("، ") { it.title }}"
            actions += "سرویس‌های ایمنی عقب‌افتاده را همین هفته انجام دهید."
        }
        val overdueNormal = overdue.filter { !it.isSafety }
        if (overdueNormal.isNotEmpty()) {
            score -= 14 * overdueNormal.size
            reasons += "سرویس عقب‌افتاده: ${overdueNormal.joinToString("، ") { it.title }}"
            actions += "موعد سرویس‌های عقب‌افتاده را در تقویم بررسی کنید."
        }
        if (dueSoon.isNotEmpty()) {
            score -= 4 * dueSoon.size
            reasons += "سرویس نزدیک به موعد: ${dueSoon.joinToString("، ") { it.title }}"
        }
        if (overdueParts.isNotEmpty()) {
            score -= 8 * overdueParts.size
            reasons += "قطعه در موعد تعویض: ${overdueParts.joinToString("، ") { it.part.name }}"
            actions += "قطعات نزدیک به پایان عمر مفید را بررسی کنید."
        }
        when (input.worstInspectionStatus) {
            InspectionStatuses.CRITICAL -> {
                score -= 25
                reasons += "در آخرین بازرسی، مورد بحرانی ثبت شده است."
                actions += "مورد بحرانی بازرسی را فوراً به تعمیرگاه نشان دهید."
            }
            InspectionStatuses.REPAIR -> {
                score -= 12
                reasons += "در آخرین بازرسی، مورد نیازمند تعمیر ثبت شده است."
                actions += "موارد نیازمند تعمیر بازرسی را رفع کنید."
            }
            InspectionStatuses.CHECK -> {
                score -= 4
                reasons += "برخی موارد بازرسی نیازمند بررسی هستند."
            }
        }
        val lastInspection = input.lastInspectionDate
        if (lastInspection == null) {
            reasons += "بازرسی فنی ثبت‌شده‌ای وجود ندارد."
            actions += "یک بازرسی چک‌لیستی انجام و ثبت کنید."
        } else if (input.now - lastInspection > input.inspectionOverdueDays * 86_400_000L) {
            score -= 6
            reasons += "بیش از یک سال از آخرین بازرسی گذشته است."
            actions += "بازرسی دوره‌ای جدید ثبت کنید."
        }
        if (input.records.isNotEmpty() && input.odometerRecordsCount == 0) {
            score -= 3
            reasons += "کیلومتر خودرو به‌صورت مستقل ثبت نشده و محاسبات دقیق‌تر نمی‌شود."
            actions += "کیلومتر فعلی را ثبت کنید."
        }

        score = score.coerceIn(0, 100)

        val level = when {
            openSafetyIssues.isNotEmpty() || overdueSafety.isNotEmpty() || input.worstInspectionStatus == InspectionStatuses.CRITICAL ->
                HealthLevel.URGENT
            overdue.isNotEmpty() || openIssues.isNotEmpty() || overdueParts.isNotEmpty() ||
                input.worstInspectionStatus == InspectionStatuses.REPAIR -> HealthLevel.NEEDS_ATTENTION
            else -> HealthLevel.GOOD
        }

        if (reasons.isEmpty()) {
            reasons += "سرویس عقب‌افتاده یا ایراد ثبت‌شده‌ای وجود ندارد."
        }
        if (actions.isEmpty()) {
            actions += "برنامه نگهداری خودرو را به‌روز نگه دارید."
        }

        return HealthAssessment(level, score, reasons, actions, DISCLAIMER)
    }
}

/**
 * «شاخص آماده‌به‌کاری» — readiness index. Answers: based on recorded data,
 * how ready is the car for daily use?
 */
object ReadinessCalculator {
    private val safetyPartKeywords = listOf("باتری", "لاستیک", "ترمز", "خنک", "رادیاتور")

    fun evaluate(input: AssessmentInput): ReadinessAssessment {
        val openIssues = input.records.filter { it.isIssue && !it.isResolved }
        val openSafetyIssues = openIssues.filter { it.isSafety }
        val overdueSafety = input.serviceDues.filter { it.status == DueStatus.OVERDUE && it.isSafety }
        val overdueOthers = input.serviceDues.filter { it.status == DueStatus.OVERDUE && !it.isSafety }
        val safetyPartsDue = input.partDues.filter {
            it.status != DueStatus.OK && safetyPartKeywords.any { kw -> it.part.name.contains(kw) }
        }
        val hasAnyData = input.records.isNotEmpty() || input.hasPlans ||
            input.lastInspectionDate != null || input.odometerRecordsCount > 0

        if (!hasAnyData) {
            return ReadinessAssessment(
                level = ReadinessLevel.UNKNOWN,
                reasons = listOf("اطلاعات کافی برای ارزیابی آماده‌به‌کاری ثبت نشده است."),
                actions = listOf("یک بازرسی چک‌لیستی انجام دهید و سرویس‌های اخیر را ثبت کنید."),
                safetyWarning = null
            )
        }

        val reasons = mutableListOf<String>()
        val actions = mutableListOf<String>()
        var safetyWarning: String? = null

        if (openSafetyIssues.isNotEmpty()) {
            safetyWarning = "ایراد ایمنی حل‌نشده ثبت شده است. تا بررسی توسط تعمیرگاه، از رانندگی پرخطر پرهیز کنید."
            reasons += "ایراد ایمنی حل‌نشده: ${openSafetyIssues.joinToString("، ") { it.title }}"
            actions += "ایراد ایمنی را در تعمیرگاه بررسی کنید."
        }
        if (input.worstInspectionStatus == InspectionStatuses.CRITICAL) {
            safetyWarning = safetyWarning ?: "آخرین بازرسی یک مورد بحرانی داشته است."
            reasons += "مورد بحرانی در آخرین بازرسی."
            actions += "مورد بحرانی بازرسی را فوراً بررسی کنید."
        }

        val major = openSafetyIssues.isNotEmpty() || input.worstInspectionStatus == InspectionStatuses.CRITICAL

        if (!major) {
            if (overdueSafety.isNotEmpty()) {
                reasons += "سرویس ایمنی عقب‌افتاده: ${overdueSafety.joinToString("، ") { it.title }}"
                actions += "سرویس ایمنی عقب‌افتاده را انجام دهید."
                safetyWarning = "سرویس ایمنی عقب‌افتاده دارید؛ لطفاً پیش از سفرهای طولانی آن را انجام دهید."
            }
            if (safetyPartsDue.isNotEmpty()) {
                reasons += "قطعات ایمنی نیازمند بررسی: ${safetyPartsDue.joinToString("، ") { it.part.name }}"
                actions += "وضعیت باتری، لاستیک و ترمز را بررسی کنید."
            }
            if (input.worstInspectionStatus == InspectionStatuses.REPAIR) {
                reasons += "در آخرین بازرسی، مورد نیازمند تعمیر وجود دارد."
            }
            if (overdueOthers.isNotEmpty()) {
                reasons += "سرویس عقب‌افتاده: ${overdueOthers.joinToString("، ") { it.title }}"
            }
            openIssues.filter { !it.isSafety }.forEach {
                reasons += "ایراد حل‌نشده: ${it.title}"
            }
        }

        val level = when {
            major -> ReadinessLevel.MAJOR_ISSUE
            reasons.isNotEmpty() -> ReadinessLevel.NEEDS_CHECK
            else -> ReadinessLevel.READY
        }

        if (reasons.isEmpty()) {
            reasons += "بر اساس اطلاعات ثبت‌شده، سرویس عقب‌افتاده یا ایراد بازی وجود ندارد."
        }
        if (actions.isEmpty()) {
            actions += "برای اطمینان از آماده‌به‌کاری، بازرسی دوره‌ای را ادامه دهید."
        }

        return ReadinessAssessment(level, reasons, actions, safetyWarning)
    }
}

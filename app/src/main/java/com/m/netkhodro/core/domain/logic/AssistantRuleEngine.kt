package com.m.netkhodro.core.domain.logic

import com.m.netkhodro.core.database.ExpenseEntity
import com.m.netkhodro.core.database.InspectionEntity
import com.m.netkhodro.core.database.MaintenanceRecordEntity
import com.m.netkhodro.core.database.OdometerRecordEntity
import com.m.netkhodro.core.database.VehicleEntity
import com.m.netkhodro.core.designsystem.character.CharacterMood
import com.m.netkhodro.core.domain.model.ExpenseCategories
import com.m.netkhodro.core.domain.model.OwnershipStatuses
import com.m.netkhodro.core.domain.model.RecordTypes
import com.m.netkhodro.core.utils.JalaliDate
import com.m.netkhodro.core.utils.JalaliDateUtils
import com.m.netkhodro.core.utils.PersianUtils

data class AssistantInsight(
    val id: String,
    val ruleId: String,
    val text: String,
    val mood: CharacterMood,
    val priority: Int,
    val actionLabel: String? = null,
    val actionRoute: String? = null
)

data class AssistantContext(
    val vehicle: VehicleEntity?,
    val serviceDues: List<ServiceDue>,
    val records: List<MaintenanceRecordEntity>,
    val expenses: List<ExpenseEntity>,
    val odometerRecords: List<OdometerRecordEntity>,
    val inspections: List<InspectionEntity>,
    val costSummary: CostSummary?,
    val now: Long = System.currentTimeMillis()
)

/**
 * Extension point for assistant rules. Rules are pure, testable and can be enabled
 * or disabled individually. A remote AI model can later be plugged in behind the
 * same interface without changing the engine.
 */
interface AssistantRule {
    val id: String
    val enabled: Boolean get() = true
    fun evaluate(ctx: AssistantContext): AssistantInsight?
}

class AssistantRuleEngine(
    private val rules: List<AssistantRule> = defaultRules()
) {
    /**
     * Evaluate all enabled rules. [suppressedIds] contains ids already shown to the user
     * (used to avoid repeated messages). Insights are sorted by priority (highest first).
     */
    fun evaluate(ctx: AssistantContext, suppressedIds: Set<String> = emptySet()): List<AssistantInsight> {
        val results = rules.filter { it.enabled }
            .mapNotNull { rule ->
                runCatching { rule.evaluate(ctx) }.getOrNull()?.takeIf { it.id !in suppressedIds }
            }
        return results.sortedWith(compareByDescending<AssistantInsight> { it.priority }.thenBy { it.id })
    }

    companion object {
        fun defaultRules(): List<AssistantRule> = listOf(
            NewPurchaseRule(),
            OverdueSafetyRule(),
            OpenIssueRule(),
            OverdueServiceRule(),
            DueSoonRule(),
            CostAnomalyRule(),
            RepeatedRepairRule(),
            InsuranceExpiryRule(),
            InspectionExpiryRule(),
            MileageStaleRule(),
            FirstRecordRule(),
            NoRecordsRule(),
            CostPatternRule(),
            AllGoodRule()
        )
    }
}

/** Vehicle was just bought and has no history yet. */
class NewPurchaseRule : AssistantRule {
    override val id = "new_purchase"
    override fun evaluate(ctx: AssistantContext): AssistantInsight? {
        val v = ctx.vehicle ?: return null
        if (v.ownershipStatus != OwnershipStatuses.JUST_BOUGHT) return null
        if (ctx.records.isNotEmpty()) return null
        return AssistantInsight(
            id = "new_purchase_${v.id}",
            ruleId = id,
            text = "پس ماشینت رو تازه خریدی! مبارکه! بیا با هم یه پرونده کامل براش بسازیم.",
            mood = CharacterMood.CONGRATULATING,
            priority = 80
        )
    }
}

/** An overdue service related to driving safety. */
class OverdueSafetyRule : AssistantRule {
    override val id = "overdue_safety"
    override fun evaluate(ctx: AssistantContext): AssistantInsight? {
        val due = ctx.serviceDues.firstOrNull { it.status == DueStatus.OVERDUE && it.isSafety } ?: return null
        return AssistantInsight(
            id = "overdue_safety_${due.planId}",
            ruleId = id,
            text = "سرویس ایمنی «${due.title}» از موعد گذشته. بهتره زودتر بهش رسیدگی کنی تا توی راه مشکلی پیش نیاد.",
            mood = CharacterMood.WARNING,
            priority = 100
        )
    }
}

/** An unresolved safety issue recorded by the user. */
class OpenIssueRule : AssistantRule {
    override val id = "open_issue"
    override fun evaluate(ctx: AssistantContext): AssistantInsight? {
        val issue = ctx.records.firstOrNull { it.isIssue && !it.isResolved && it.isSafety }
            ?: ctx.records.firstOrNull { it.isIssue && !it.isResolved }
            ?: return null
        val isSafety = issue.isSafety
        return AssistantInsight(
            id = "open_issue_${issue.id}",
            ruleId = id,
            text = if (isSafety) {
                "ایراد ایمنی «${issue.title}» هنوز باز است. لطفاً قبل از سفرهای طولانی بررسی‌اش کن."
            } else {
                "ایراد «${issue.title}» هنوز حل‌نشده ثبت شده. بعد از رفع، وضعیتش را «حل‌شده» کن."
            },
            mood = if (isSafety) CharacterMood.WARNING else CharacterMood.WORRIED,
            priority = if (isSafety) 95 else 70
        )
    }
}

/** Any overdue service. */
class OverdueServiceRule : AssistantRule {
    override val id = "overdue_service"
    override fun evaluate(ctx: AssistantContext): AssistantInsight? {
        val due = ctx.serviceDues.firstOrNull { it.status == DueStatus.OVERDUE && !it.isSafety } ?: return null
        val kmText = due.remainingKm?.let { " (${PersianUtils.formatNumber(-it)} کیلومتر گذشته)" } ?: ""
        val dayText = due.remainingDays?.let { " (${PersianUtils.toPersianDigits(-it)} روز گذشته)" } ?: ""
        return AssistantInsight(
            id = "overdue_service_${due.planId}",
            ruleId = id,
            text = "یه سرویس عقب‌افتاده داری: «${due.title}»$kmText$dayText. بهتره بهش رسیدگی کنی.",
            mood = CharacterMood.WORRIED,
            priority = 85
        )
    }
}

/** A service that is close to its due date or kilometer. */
class DueSoonRule : AssistantRule {
    override val id = "due_soon"
    override fun evaluate(ctx: AssistantContext): AssistantInsight? {
        val due = ctx.serviceDues.firstOrNull { it.status == DueStatus.DUE_SOON } ?: return null
        val detail = when {
            due.remainingDays != null && due.remainingDays in 0..30 ->
                "${PersianUtils.toPersianDigits(due.remainingDays)} روز دیگه"
            due.remainingKm != null && due.remainingKm >= 0 ->
                "${PersianUtils.formatNumber(due.remainingKm)} کیلومتر دیگه"
            else -> "به‌زودی"
        }
        return AssistantInsight(
            id = "due_soon_${due.planId}",
            ruleId = id,
            text = "موعد «${due.title}» نزدیک شده؛ حدود $detail. بهتره توی برنامه‌ات قرارش بدی.",
            mood = CharacterMood.GUIDE,
            priority = 60
        )
    }
}

/** This month's cost increased clearly compared with recent months. */
class CostAnomalyRule : AssistantRule {
    override val id = "cost_anomaly"
    override fun evaluate(ctx: AssistantContext): AssistantInsight? {
        val summary = ctx.costSummary ?: return null
        val anomaly = summary.anomalies.firstOrNull() ?: return null
        val label = anomaly.category?.let { ExpenseCategories.label(it) } ?: "هزینه‌ها"
        val percent = PersianUtils.toPersianDigits(anomaly.increasePercent)
        return AssistantInsight(
            id = "cost_anomaly_${ctx.vehicle?.id}_${ctx.costSummary.currentMonth}",
            ruleId = id,
            text = "هزینه «$label» این ماه نسبت به میانگین سه ماه گذشته حدود $percent درصد افزایش داشته. بیا جزئیاتش رو بررسی کنیم.",
            mood = CharacterMood.ANALYST,
            priority = 75
        )
    }
}

/** The same repair category was repeated during the last year. */
class RepeatedRepairRule : AssistantRule {
    override val id = "repeated_repair"
    override fun evaluate(ctx: AssistantContext): AssistantInsight? {
        val since = ctx.now - 365L * 86_400_000L
        val repairs = ctx.records.filter { it.recordType == RecordTypes.REPAIR && it.date >= since }
        val repeated = repairs.groupBy { it.category }.entries.firstOrNull { it.value.size >= 2 } ?: return null
        if (repeated.key.isBlank()) return null
        return AssistantInsight(
            id = "repeated_repair_${ctx.vehicle?.id}_${repeated.key}",
            ruleId = id,
            text = "تعمیر «${repeated.key}» در یک سال گذشته ${PersianUtils.toPersianDigits(repeated.value.size)} بار تکرار شده. شاید بهتره ریشه‌ای بررسی بشه.",
            mood = CharacterMood.ANALYST,
            priority = 55
        )
    }
}

/** Insurance date is near or passed. */
class InsuranceExpiryRule : AssistantRule {
    override val id = "insurance_expiry"
    override fun evaluate(ctx: AssistantContext): AssistantInsight? {
        val v = ctx.vehicle ?: return null
        val expiry = v.insuranceExpiry ?: return null
        val days = JalaliDateUtils.daysBetween(JalaliDateUtils.today(), JalaliDateUtils.fromMillis(expiry))
        if (days > 30) return null
        val text = if (days < 0) {
            "تاریخ بیمه‌نامه ماشینت گذشته. برای جلوگیری از جریمه، هرچه زودتر تمدیدش کن."
        } else {
            "${PersianUtils.toPersianDigits(days)} روز تا پایان بیمه‌نامه ماشینت مونده."
        }
        return AssistantInsight(
            id = "insurance_${v.id}_${expiry}",
            ruleId = id,
            text = text,
            mood = if (days < 0) CharacterMood.WARNING else CharacterMood.GUIDE,
            priority = if (days < 0) 90 else 50
        )
    }
}

/** Technical inspection date is near or passed. */
class InspectionExpiryRule : AssistantRule {
    override val id = "inspection_expiry"
    override fun evaluate(ctx: AssistantContext): AssistantInsight? {
        val v = ctx.vehicle ?: return null
        val expiry = v.inspectionExpiry ?: return null
        val days = JalaliDateUtils.daysBetween(JalaliDateUtils.today(), JalaliDateUtils.fromMillis(expiry))
        if (days > 30) return null
        return AssistantInsight(
            id = "inspection_${v.id}_${expiry}",
            ruleId = id,
            text = if (days < 0) "مدت معاینه فنی ماشینت تموم شده. برای تمدید برنامه‌ریزی کن."
            else "${PersianUtils.toPersianDigits(days)} روز تا موعد معاینه فنی ماشینت مونده.",
            mood = if (days < 0) CharacterMood.WARNING else CharacterMood.GUIDE,
            priority = if (days < 0) 88 else 48
        )
    }
}

/** Odometer has not been updated for a long time. */
class MileageStaleRule : AssistantRule {
    override val id = "mileage_stale"
    override fun evaluate(ctx: AssistantContext): AssistantInsight? {
        val v = ctx.vehicle ?: return null
        if (ctx.odometerRecords.isEmpty() && ctx.records.isEmpty()) return null
        val latest = (ctx.odometerRecords.map { it.date } + ctx.records.map { it.date }).maxOrNull() ?: return null
        val days = ((ctx.now - latest) / 86_400_000L)
        if (days < 45) return null
        return AssistantInsight(
            id = "mileage_stale_${v.id}_${latest}",
            ruleId = id,
            text = "مدتی از آخرین ثبت کیلومتر ماشینت گذشته. با ثبت کیلومتر جدید، یادآوری سرویس‌ها دقیق‌تر می‌شه.",
            mood = CharacterMood.ENCOURAGING,
            priority = 35
        )
    }
}

/** First ever maintenance record was added. */
class FirstRecordRule : AssistantRule {
    override val id = "first_record"
    override fun evaluate(ctx: AssistantContext): AssistantInsight? {
        if (ctx.records.size != 1) return null
        val latest = ctx.records.first()
        if (ctx.now - latest.createdAt > 7L * 86_400_000L) return null
        return AssistantInsight(
            id = "first_record_${latest.id}",
            ruleId = id,
            text = "آفرین! «${latest.title}» ثبت شد. اولین قدم پرونده خودرو برداشته شد.",
            mood = CharacterMood.CONGRATULATING,
            priority = 65
        )
    }
}

/** Vehicle exists but no records yet. */
class NoRecordsRule : AssistantRule {
    override val id = "no_records"
    override fun evaluate(ctx: AssistantContext): AssistantInsight? {
        val v = ctx.vehicle ?: return null
        if (ctx.records.isNotEmpty() || v.ownershipStatus == OwnershipStatuses.JUST_BOUGHT) return null
        return AssistantInsight(
            id = "no_records_${v.id}",
            ruleId = id,
            text = "برای ماشینت هنوز سرویسی ثبت نکردی. آخرین تعویض روغن رو ثبت کن تا برنامه نگهداری‌اش شکل بگیره.",
            mood = CharacterMood.GUIDE,
            priority = 40
        )
    }
}

/** Enough monthly cost data exists to talk about patterns. */
class CostPatternRule : AssistantRule {
    override val id = "cost_pattern"
    override fun evaluate(ctx: AssistantContext): AssistantInsight? {
        val summary = ctx.costSummary ?: return null
        if (summary.activeMonths < 3 || !summary.hasData) return null
        val avg = summary.monthlyAverage ?: return null
        return AssistantInsight(
            id = "cost_pattern_${ctx.vehicle?.id}_${summary.activeMonths}",
            ruleId = id,
            text = "چند ماهه اطلاعات ماشینت رو ثبت می‌کنی. میانگین هزینه ماهانه‌اش حدود ${PersianUtils.formatTomanShort(avg)} هست.",
            mood = CharacterMood.ANALYST,
            priority = 25
        )
    }
}

/** Fallback positive message. */
class AllGoodRule : AssistantRule {
    override val id = "all_good"
    override fun evaluate(ctx: AssistantContext): AssistantInsight? {
        if (ctx.vehicle == null) return null
        if (ctx.serviceDues.any { it.status == DueStatus.OVERDUE || it.status == DueStatus.DUE_SOON }) return null
        if (ctx.records.any { it.isIssue && !it.isResolved }) return null
        return AssistantInsight(
            id = "all_good_${ctx.vehicle.id}",
            ruleId = id,
            text = "همه‌چیز مرتبه! سرویس عقب‌افتاده‌ای نداری. همین‌طور با دقت پیش برو.",
            mood = CharacterMood.HAPPY,
            priority = 10
        )
    }
}

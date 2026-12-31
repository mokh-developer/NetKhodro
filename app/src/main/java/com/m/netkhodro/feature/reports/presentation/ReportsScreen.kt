package com.m.netkhodro.feature.reports.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.m.netkhodro.core.database.VehicleEntity
import com.m.netkhodro.core.designsystem.components.*
import com.m.netkhodro.core.designsystem.theme.NkColors
import com.m.netkhodro.core.domain.logic.DueStatus
import com.m.netkhodro.core.domain.logic.HealthLevel
import com.m.netkhodro.core.domain.logic.PersianNumberBridge
import com.m.netkhodro.core.domain.logic.ReadinessLevel
import com.m.netkhodro.core.domain.model.ExpenseCategories
import com.m.netkhodro.core.domain.model.InspectionStatuses
import com.m.netkhodro.core.domain.model.MaintenanceCategories
import com.m.netkhodro.core.navigation.Routes
import com.m.netkhodro.core.utils.JalaliDateUtils
import com.m.netkhodro.core.utils.PersianUtils
import com.m.netkhodro.feature.reports.data.VehicleAnalysis
import com.m.netkhodro.feature.reports.data.VehicleAnalyticsRepository
import com.m.netkhodro.feature.reports.data.VehicleAnalyzer
import com.m.netkhodro.feature.reports.data.VehicleSnapshot
import com.m.netkhodro.feature.vehicles.data.ActiveVehicleProvider
import com.m.netkhodro.feature.vehicles.presentation.ChipRow
import com.m.netkhodro.feature.vehicles.presentation.MainViewModel
import com.m.netkhodro.feature.vehicles.presentation.VehicleHeader
import com.m.netkhodro.feature.vehicles.presentation.VehicleSelectorSheet
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class ReportsUiState(
    val loading: Boolean = true,
    val hasVehicle: Boolean = false,
    val vehicleName: String = "",
    val snapshot: VehicleSnapshot? = null,
    val analysis: VehicleAnalysis? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ReportsViewModel @Inject constructor(
    provider: ActiveVehicleProvider,
    private val analyticsRepository: VehicleAnalyticsRepository
) : ViewModel() {

    private data class Selection(
        val vehicles: List<VehicleEntity>,
        val active: VehicleEntity?,
        val warnDays: Int,
        val warnKm: Long
    )

    val uiState: StateFlow<ReportsUiState> = provider.observe().flatMapLatest { selection ->
        val active = selection?.active
        if (active == null) {
            flowOf(ReportsUiState(loading = false))
        } else {
            analyticsRepository.observeSnapshot(active.id).map { snapshot ->
                if (snapshot == null) {
                    ReportsUiState(loading = false, hasVehicle = true, vehicleName = active.nickname)
                } else {
                    val analysis = VehicleAnalyzer.analyze(snapshot)
                    ReportsUiState(
                        loading = false,
                        hasVehicle = true,
                        vehicleName = active.nickname,
                        snapshot = snapshot,
                        analysis = analysis
                    )
                }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ReportsUiState())
}

@Composable
fun ReportsScreen(
    onNavigate: (String) -> Unit,
    viewModel: ReportsViewModel = hiltViewModel(),
    mainViewModel: MainViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val mainState by mainViewModel.uiState.collectAsStateWithLifecycle()
    var showSelector by remember { mutableStateOf(false) }
    var tab by remember { mutableStateOf("cost") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NkColors.Background)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Text("گزارش‌ها", style = MaterialTheme.typography.headlineSmall, color = NkColors.TextPrimary)
        Spacer(Modifier.height(8.dp))
        VehicleHeader(state = mainState, onClick = { showSelector = true })
        Spacer(Modifier.height(10.dp))
        ChipRow(
            options = listOf("cost", "health", "economy"),
            selected = tab,
            label = {
                when (it) {
                    "cost" -> "هزینه‌ها"
                    "health" -> "سلامت و آماده‌به‌کاری"
                    else -> "اقتصاد خودرو"
                }
            }
        ) { tab = it }
        Spacer(Modifier.height(10.dp))

        val snapshot = state.snapshot
        val analysis = state.analysis
        if (state.loading) {
            LoadingBox()
        } else if (!state.hasVehicle || snapshot == null || analysis == null) {
            EmptyState(
                title = "گزارشی برای نمایش نیست",
                message = "برای دیدن گزارش‌ها اول خودروی خود را ثبت کنید.",
                icon = Icons.Filled.BarChart,
                actionText = "افزودن خودرو",
                onAction = { onNavigate(Routes.vehicleForm()) }
            )
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (tab) {
                    "cost" -> CostTab(snapshot, analysis)
                    "health" -> HealthTab(snapshot, analysis)
                    else -> EconomyTab(analysis)
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    if (showSelector) {
        VehicleSelectorSheet(
            state = mainState,
            onDismiss = { showSelector = false },
            onSelect = { vehicle ->
                mainViewModel.selectVehicle(vehicle.id)
                showSelector = false
            },
            onAddVehicle = {
                showSelector = false
                onNavigate(Routes.vehicleForm())
            },
            onManage = { vehicle ->
                showSelector = false
                onNavigate(Routes.vehicleProfile(vehicle.id))
            }
        )
    }
}

@Composable
private fun CostTab(snapshot: VehicleSnapshot, analysis: VehicleAnalysis) {
    val summary = analysis.costSummary
    if (!summary.hasData) {
        NkCard(contentPadding = 14) {
            Text(
                "هنوز هزینه‌ای ثبت نشده است. با ثبت هزینه‌ها و سرویس‌ها، گزارش هزینه‌ها ساخته می‌شود.",
                style = MaterialTheme.typography.bodyMedium,
                color = NkColors.TextSecondary
            )
        }
        return
    }

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MetricCard("هزینه این ماه", PersianUtils.formatTomanShort(summary.currentMonth), modifier = Modifier.weight(1f))
        MetricCard("هزینه ماه قبل", PersianUtils.formatTomanShort(summary.lastMonth), modifier = Modifier.weight(1f))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MetricCard("هزینه امسال", PersianUtils.formatTomanShort(summary.currentYear), modifier = Modifier.weight(1f))
        MetricCard("هزینه کل ثبت‌شده", PersianUtils.formatTomanShort(summary.total), modifier = Modifier.weight(1f))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MetricCard(
            "میانگین ماهانه",
            summary.monthlyAverage?.let { PersianUtils.formatTomanShort(it) } ?: "داده کافی نیست",
            modifier = Modifier.weight(1f)
        )
        MetricCard(
            "هزینه هر کیلومتر",
            summary.costPerKm?.let { "${PersianUtils.formatNumber(it)} تومان" } ?: "داده کافی نیست",
            modifier = Modifier.weight(1f)
        )
    }

    summary.changeVsLastMonthPercent?.let { percent ->
        val status = if (percent > 0) NkStatus.WARNING else NkStatus.SUCCESS
        val text = if (percent > 0) "هزینه این ماه ${PersianUtils.toPersianDigits(percent)} درصد بیشتر از ماه قبل است."
        else "هزینه این ماه ${PersianUtils.toPersianDigits(-percent)} درصد کمتر از ماه قبل است."
        InfoBanner(text = text, status = status)
    }
    summary.anomalies.firstOrNull()?.let { anomaly ->
        val label = anomaly.category?.let { ExpenseCategories.label(it) } ?: "هزینه‌ها"
        InfoBanner(
            text = "افزایش واضح در «$label»: این ماه ${PersianUtils.formatTomanShort(anomaly.currentAmount)} در برابر میانگین ${PersianUtils.formatTomanShort(anomaly.previousAverage)}.",
            status = NkStatus.WARNING
        )
    }

    NkCard(contentPadding = 14) {
        Column {
            Text("هزینه ۶ ماه اخیر", style = MaterialTheme.typography.titleMedium, color = NkColors.TextPrimary)
            Spacer(Modifier.height(12.dp))
            val maxTotal = summary.monthTotals.maxOfOrNull { it.total }?.coerceAtLeast(1L) ?: 1L
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                summary.monthTotals.forEach { month ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        val barHeight = if (month.total > 0) {
                            (100f * month.total.toFloat() / maxTotal.toFloat()).dp.coerceAtLeast(6.dp)
                        } else {
                            2.dp
                        }
                        Box(
                            modifier = Modifier
                                .width(22.dp)
                                .height(barHeight)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (month.total > 0) NkColors.Primary else NkColors.SurfaceVariant)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            month.label.substringBefore(" "),
                            style = MaterialTheme.typography.labelSmall,
                            color = NkColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            PersianUtils.formatTomanShort(month.total),
                            style = MaterialTheme.typography.labelSmall,
                            color = NkColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    NkCard(contentPadding = 14) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("هزینه به تفکیک دسته", style = MaterialTheme.typography.titleMedium, color = NkColors.TextPrimary)
            val maxCategory = summary.byCategory.maxOfOrNull { it.second }?.coerceAtLeast(1L) ?: 1L
            summary.byCategory.forEach { (category, amount) ->
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            ExpenseCategories.label(category),
                            style = MaterialTheme.typography.bodyMedium,
                            color = NkColors.TextPrimary
                        )
                        Text(
                            PersianUtils.formatToman(amount),
                            style = MaterialTheme.typography.labelLarge,
                            color = NkColors.Primary
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { amount.toFloat() / maxCategory.toFloat() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50)),
                        color = NkColors.Primary,
                        trackColor = NkColors.SurfaceVariant
                    )
                }
            }
        }
    }

    val serviceCost = snapshot.records.filter { it.totalCost > 0 }.sumOf { it.totalCost }
    if (serviceCost > 0) {
        InfoBanner(
            text = "هزینه سرویس‌ها و تعمیرهای ثبت‌شده در پرونده خودرو (${PersianUtils.formatToman(serviceCost)}) در این گزارش لحاظ شده است.",
            status = NkStatus.INFO
        )
    }
}

@Composable
private fun HealthTab(snapshot: VehicleSnapshot, analysis: VehicleAnalysis) {
    val health = analysis.health
    val healthStatus = when (health.level) {
        HealthLevel.GOOD -> NkStatus.SUCCESS
        HealthLevel.NEEDS_ATTENTION -> NkStatus.WARNING
        HealthLevel.URGENT -> NkStatus.DANGER
        HealthLevel.INSUFFICIENT_DATA -> NkStatus.NEUTRAL
    }
    NkCard(contentPadding = 14) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "شاخص سلامت نگهداری",
                    style = MaterialTheme.typography.titleMedium,
                    color = NkColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                StatusChip(health.level.label, healthStatus)
            }
            health.score?.let { score ->
                Text(
                    "امتیاز ثبت‌شده: ${PersianUtils.toPersianDigits(score)} از ۱۰۰",
                    style = MaterialTheme.typography.titleSmall,
                    color = healthStatus.color()
                )
                LinearProgressIndicator(
                    progress = { score / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50)),
                    color = healthStatus.color(),
                    trackColor = NkColors.SurfaceVariant
                )
            }
            BulletList(title = "دلایل", items = health.reasons)
            BulletList(title = "کارهای پیشنهادی", items = health.actions)
            Text(health.disclaimer, style = MaterialTheme.typography.bodySmall, color = NkColors.TextSecondary)
        }
    }

    val readiness = analysis.readiness
    val readinessStatus = when (readiness.level) {
        ReadinessLevel.READY -> NkStatus.SUCCESS
        ReadinessLevel.NEEDS_CHECK -> NkStatus.WARNING
        ReadinessLevel.MAJOR_ISSUE -> NkStatus.DANGER
        ReadinessLevel.UNKNOWN -> NkStatus.NEUTRAL
    }
    NkCard(contentPadding = 14) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "شاخص آماده‌به‌کاری",
                    style = MaterialTheme.typography.titleMedium,
                    color = NkColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                StatusChip(readiness.level.label, readinessStatus)
            }
            readiness.safetyWarning?.let {
                InfoBanner(text = it, status = NkStatus.DANGER)
            }
            BulletList(title = "دلایل", items = readiness.reasons)
            BulletList(title = "کارهای پیشنهادی", items = readiness.actions)
        }
    }

    NkCard(contentPadding = 14) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("وضعیت بازرسی و کیلومتر", style = MaterialTheme.typography.titleMedium, color = NkColors.TextPrimary)
            InfoLine(
                "آخرین بازرسی",
                analysis.lastInspectionDate?.let { JalaliDateUtils.formatLong(it) } ?: "ثبت نشده"
            )
            InfoLine(
                "بدترین وضعیت بازرسی",
                analysis.worstInspectionStatus?.let { InspectionStatuses.label(it) } ?: "ثبت نشده"
            )
            val stats = analysis.odometerStats
            InfoLine("تعداد ثبت کیلومتر", PersianUtils.toPersianDigits(stats.recordsCount))
            InfoLine(
                "میانگین کیلومتر روزانه",
                stats.avgDailyKm?.let { "${PersianNumberBridge.oneDecimal(it)} کیلومتر" } ?: "داده کافی نیست"
            )
            InfoLine(
                "میانگین کیلومتر ماهانه",
                stats.avgMonthlyKm?.let { PersianUtils.formatNumber(kotlin.math.round(it).toLong()) + " کیلومتر" } ?: "داده کافی نیست"
            )
            if (stats.suspiciousCount > 0) {
                InfoBanner(
                    text = "در ${PersianUtils.toPersianDigits(stats.suspiciousCount)} ثبت کیلومتر، عدد غیرعادی دیده شده است. لطفاً آن‌ها را بررسی کنید.",
                    status = NkStatus.WARNING
                )
            }
        }
    }

    val dueCounts = analysis.serviceDues.groupBy { it.status }
    val overdueCount = dueCounts[DueStatus.OVERDUE]?.size ?: 0
    val partAlerts = analysis.partDues.filter { it.status != DueStatus.OK }
    if (overdueCount > 0 || partAlerts.isNotEmpty()) {
        NkCard(contentPadding = 14) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("موارد نیازمند توجه", style = MaterialTheme.typography.titleMedium, color = NkColors.TextPrimary)
                analysis.serviceDues.filter { it.status == DueStatus.OVERDUE || it.status == DueStatus.DUE_SOON }.forEach { due ->
                    InfoLine(
                        due.title,
                        if (due.status == DueStatus.OVERDUE) "عقب‌افتاده" else "نزدیک موعد"
                    )
                }
                partAlerts.forEach { part ->
                    InfoLine(
                        part.part.name,
                        if (part.status == DueStatus.OVERDUE) "به موعد تعویض رسیده" else "نزدیک تعویض"
                    )
                }
            }
        }
    }
    if (snapshot.plans.isEmpty() && snapshot.records.isEmpty()) {
        InfoBanner(
            text = "هرچه سرویس‌ها، بازرسی‌ها و برنامه نگهداری بیشتری ثبت کنید، شاخص‌ها دقیق‌تر می‌شوند.",
            status = NkStatus.INFO
        )
    }
}

@Composable
private fun EconomyTab(analysis: VehicleAnalysis) {
    val tco = analysis.tco
    NkCard(contentPadding = 14) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("هزینه مالکیت (TCO)", style = MaterialTheme.typography.titleMedium, color = NkColors.TextPrimary)
            InfoLine("مجموع هزینه جاری ثبت‌شده", PersianUtils.formatToman(tco.runningCost))
            InfoLine("قیمت خرید", tco.purchasePrice?.let { PersianUtils.formatToman(it) } ?: "ثبت نشده")
            InfoLine("مجموع هزینه مالکیت", PersianUtils.formatToman(tco.totalOwnership))
            InfoLine("هزینه خالص مالکیت", tco.netCost?.let { PersianUtils.formatToman(it) } ?: "نیازمند ارزش فروش")
            InfoLine("مدت مالکیت", "${PersianUtils.toPersianDigits(tco.monthsOwned)} ماه")
            InfoLine("هزینه ماهانه", tco.monthly?.let { PersianUtils.formatToman(it) } ?: "داده کافی نیست")
            InfoLine("هزینه سالانه", tco.yearly?.let { PersianUtils.formatToman(it) } ?: "داده کافی نیست")
            InfoLine("هزینه هر کیلومتر", tco.perKm?.let { "${PersianUtils.formatNumber(it)} تومان" } ?: "داده کافی نیست")
        }
    }

    tco.forecast?.let { forecast ->
        NkCard(contentPadding = 14) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "پیش‌بینی هزینه ${PersianUtils.toPersianDigits(forecast.months)} ماه آینده",
                    style = MaterialTheme.typography.titleMedium,
                    color = NkColors.TextPrimary
                )
                InfoLine("برآورد", PersianUtils.formatToman(forecast.expected))
                InfoLine("کمینه", PersianUtils.formatToman(forecast.low))
                InfoLine("بیشینه", PersianUtils.formatToman(forecast.high))
                InfoLine("سطح اطمینان", forecast.confidenceLabel)
                Text(
                    "این پیش‌بینی از میانگین هزینه ماه‌های واقعی ثبت‌شده ساخته شده و تخمینی است، نه قطعی.",
                    style = MaterialTheme.typography.bodySmall,
                    color = NkColors.TextSecondary
                )
            }
        }
    } ?: InfoBanner(
        text = "برای پیش‌بینی هزینه، اول چند هزینه واقعی ثبت کنید.",
        status = NkStatus.INFO
    )

    if (tco.byCategory.isNotEmpty()) {
        NkCard(contentPadding = 14) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("سهم دسته‌ها در هزینه مالکیت", style = MaterialTheme.typography.titleMedium, color = NkColors.TextPrimary)
                tco.byCategory.forEach { (category, amount) ->
                    InfoLine(ExpenseCategories.label(category), PersianUtils.formatToman(amount))
                }
            }
        }
    }

    if (tco.limitations.isNotEmpty()) {
        NkCard(contentPadding = 14, background = NkColors.SurfaceVariant) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("محدودیت‌های محاسبه", style = MaterialTheme.typography.titleSmall, color = NkColors.TextPrimary)
                tco.limitations.forEach { limitation ->
                    Text("• $limitation", style = MaterialTheme.typography.bodySmall, color = NkColors.TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = NkColors.TextSecondary, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = NkColors.TextPrimary, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun BulletList(title: String, items: List<String>) {
    if (items.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = NkColors.TextPrimary)
        items.forEach { item ->
            Text("• $item", style = MaterialTheme.typography.bodySmall, color = NkColors.TextSecondary)
        }
    }
}

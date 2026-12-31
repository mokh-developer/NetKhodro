package com.m.netkhodro.feature.maintenance.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m.netkhodro.core.database.*
import com.m.netkhodro.core.designsystem.components.*
import com.m.netkhodro.core.designsystem.theme.NkColors
import com.m.netkhodro.core.domain.logic.DueStatus
import com.m.netkhodro.core.domain.logic.PersianNumberBridge
import com.m.netkhodro.core.domain.logic.ServiceDue
import com.m.netkhodro.core.domain.model.*
import com.m.netkhodro.core.navigation.Routes
import com.m.netkhodro.core.utils.JalaliDateUtils
import com.m.netkhodro.core.utils.PersianUtils
import com.m.netkhodro.feature.dashboard.presentation.remainingText
import com.m.netkhodro.feature.reports.data.VehicleSnapshot
import com.m.netkhodro.feature.vehicles.presentation.MainViewModel
import com.m.netkhodro.feature.vehicles.presentation.VehicleHeader
import com.m.netkhodro.feature.vehicles.presentation.VehicleSelectorSheet

@Composable
fun MaintenanceScreen(
    onNavigate: (String) -> Unit,
    viewModel: MaintenanceViewModel = hiltViewModel(),
    mainViewModel: MainViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val mainState by mainViewModel.uiState.collectAsStateWithLifecycle()
    var tab by remember { mutableStateOf(0) }
    var showSelector by remember { mutableStateOf(false) }
    val tabs = listOf("برنامه‌ها", "سوابق", "قطعات", "کیلومتر")
    var deleteConfirm by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    var completeTarget by remember { mutableStateOf<MaintenancePlanEntity?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NkColors.Background)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Text("نگهداری و تعمیرات", style = MaterialTheme.typography.headlineMedium, color = NkColors.TextPrimary)
        Spacer(Modifier.height(8.dp))
        VehicleHeader(state = mainState, onClick = { showSelector = true })
        Spacer(Modifier.height(8.dp))

        state.message?.let { message ->
            InfoBanner(text = message, status = NkStatus.SUCCESS)
            Spacer(Modifier.height(8.dp))
        }

        val snapshot = state.snapshot
        val analysis = state.analysis
        if (state.loading) {
            LoadingBox()
        } else if (snapshot == null || analysis == null) {
            EmptyState(
                title = "خودروی فعالی وجود ندارد",
                message = "ابتدا یک خودرو اضافه یا انتخاب کنید.",
                actionText = "افزودن خودرو",
                onAction = { onNavigate(Routes.vehicleForm()) }
            )
        } else {
            // Tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tabs.forEachIndexed { index, label ->
                    val selected = tab == index
                    Surface(
                        onClick = { tab = index },
                        shape = RoundedCornerShape(50),
                        color = if (selected) NkColors.Primary else NkColors.Surface,
                        border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) NkColors.Primary else NkColors.Outline)
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) Color.White else NkColors.TextPrimary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))

            when (tab) {
                0 -> PlansTab(
                    plans = snapshot.plans,
                    dues = analysis.serviceDues,
                    onAdd = { onNavigate(Routes.PLAN_FORM) },
                    onComplete = { completeTarget = it },
                    onToggle = { plan, enabled -> viewModel.togglePlan(plan, enabled) },
                    onDelete = { plan -> deleteConfirm = "حذف برنامه «${plan.title}»؟" to { viewModel.deletePlan(plan) } }
                )
                1 -> RecordsTab(
                    records = snapshot.records,
                    onAddService = { onNavigate(Routes.recordForm(RecordTypes.SERVICE)) },
                    onAddRepair = { onNavigate(Routes.recordForm(RecordTypes.REPAIR)) },
                    onEdit = { record -> onNavigate(Routes.recordForm(record.recordType, record.id)) },
                    onDelete = { record -> deleteConfirm = "حذف سابقه «${record.title}»؟" to { viewModel.deleteRecord(record) } }
                )
                2 -> PartsTab(
                    snapshot = snapshot,
                    analysis = analysis,
                    onAdd = { onNavigate(Routes.PART_FORM) },
                    onDelete = { part -> deleteConfirm = "حذف قطعه «${part.name}»؟" to { viewModel.deletePart(part) } }
                )
                else -> OdometerTab(
                    snapshot = snapshot,
                    analysis = analysis,
                    onAdd = { onNavigate(Routes.ODOMETER_FORM) },
                    onDelete = { record -> deleteConfirm = "حذف ثبت کیلومتر ${PersianUtils.formatKm(record.value)}؟" to { viewModel.deleteOdometer(record) } }
                )
            }
            Spacer(Modifier.height(24.dp))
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

    deleteConfirm?.let { (text, action) ->
        AlertDialog(
            onDismissRequest = { deleteConfirm = null },
            title = { Text("تأیید حذف") },
            text = { Text(text) },
            confirmButton = {
                TextButton(onClick = {
                    action()
                    deleteConfirm = null
                }) { Text("حذف", color = NkColors.Danger) }
            },
            dismissButton = { TextButton(onClick = { deleteConfirm = null }) { Text("انصراف") } }
        )
    }

    completeTarget?.let { plan ->
        CompletePlanDialog(
            plan = plan,
            currentOdometer = state.snapshot?.vehicle?.currentOdometer ?: 0,
            onDismiss = { completeTarget = null },
            onConfirm = { odometer, cost, workshop ->
                viewModel.completePlan(plan.id, odometer, cost, workshop)
                completeTarget = null
            }
        )
    }
}

@Composable
private fun PlansTab(
    plans: List<MaintenancePlanEntity>,
    dues: List<ServiceDue>,
    onAdd: () -> Unit,
    onComplete: (MaintenancePlanEntity) -> Unit,
    onToggle: (MaintenancePlanEntity, Boolean) -> Unit,
    onDelete: (MaintenancePlanEntity) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("برنامه نگهداری", style = MaterialTheme.typography.titleMedium, color = NkColors.TextPrimary, modifier = Modifier.weight(1f))
        Text("افزودن برنامه", style = MaterialTheme.typography.labelLarge, color = NkColors.Primary, modifier = Modifier.clickableText(onAdd))
    }
    Spacer(Modifier.height(6.dp))
    if (plans.isEmpty()) {
        NkCard(contentPadding = 12) {
            Text("برنامه‌ای ثبت نشده. یک برنامه نگهداری اضافه کنید.", style = MaterialTheme.typography.bodyMedium, color = NkColors.TextSecondary)
        }
        return
    }
    dues.forEach { due ->
        val plan = plans.firstOrNull { it.id == due.planId } ?: return@forEach
        NkCard(modifier = Modifier.padding(bottom = 8.dp), contentPadding = 12) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(due.title, style = MaterialTheme.typography.titleMedium, color = NkColors.TextPrimary, fontWeight = FontWeight.Bold)
                            if (due.isSafety) {
                                Spacer(Modifier.width(6.dp))
                                StatusChip("ایمنی", NkStatus.DANGER)
                            }
                        }
                        Text(dueIntervalText(due), style = MaterialTheme.typography.bodySmall, color = NkColors.TextSecondary)
                        Text(due.remainingText(), style = MaterialTheme.typography.bodySmall, color = NkColors.TextSecondary)
                        Text(
                            "منبع: ${PlanSources.label(plan.source)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = NkColors.TextHint
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        val status = when (due.status) {
                            DueStatus.OVERDUE -> NkStatus.DANGER
                            DueStatus.DUE_SOON -> NkStatus.WARNING
                            DueStatus.OK -> NkStatus.SUCCESS
                            DueStatus.UNKNOWN -> NkStatus.NEUTRAL
                        }
                        StatusChip(due.status.label, status)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            if (plan.isEnabled) "غیرفعال‌سازی" else "فعال‌سازی",
                            style = MaterialTheme.typography.labelSmall,
                            color = NkColors.TextSecondary,
                            modifier = Modifier.clickableText { onToggle(plan, !plan.isEnabled) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton(
                        text = "ثبت انجام",
                        onClick = { onComplete(plan) },
                        modifier = Modifier.weight(1f),
                        enabled = plan.isEnabled
                    )
                    SecondaryButton(
                        text = "حذف",
                        onClick = { onDelete(plan) },
                        modifier = Modifier.weight(0.5f)
                    )
                }
            }
        }
    }
}

private fun dueIntervalText(due: ServiceDue): String {
    val parts = mutableListOf<String>()
    due.intervalKm?.let { parts += "هر ${PersianUtils.formatNumber(it)} کیلومتر" }
    due.intervalMonths?.let { parts += "هر ${PersianUtils.toPersianDigits(it)} ماه" }
    return if (parts.isEmpty()) "بدون دوره مشخص" else parts.joinToString(" یا ")
}

@Composable
private fun RecordsTab(
    records: List<MaintenanceRecordEntity>,
    onAddService: () -> Unit,
    onAddRepair: () -> Unit,
    onEdit: (MaintenanceRecordEntity) -> Unit,
    onDelete: (MaintenanceRecordEntity) -> Unit
) {
    var filter by remember { mutableStateOf("ALL") }
    val filters = listOf("ALL" to "همه", RecordTypes.SERVICE to "سرویس", RecordTypes.REPAIR to "تعمیر", "ISSUE" to "ایراد")
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("سوابق عملیات", style = MaterialTheme.typography.titleMedium, color = NkColors.TextPrimary, modifier = Modifier.weight(1f))
        Text("ثبت سرویس", style = MaterialTheme.typography.labelLarge, color = NkColors.Primary, modifier = Modifier.clickableText(onAddService))
        Spacer(Modifier.width(12.dp))
        Text("ثبت تعمیر", style = MaterialTheme.typography.labelLarge, color = NkColors.Accent, modifier = Modifier.clickableText(onAddRepair))
    }
    Spacer(Modifier.height(6.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        filters.forEach { (code, label) ->
            val selected = filter == code
            Surface(
                onClick = { filter = code },
                shape = RoundedCornerShape(50),
                color = if (selected) NkColors.Secondary else NkColors.Surface,
                border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) NkColors.Secondary else NkColors.Outline)
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) Color.White else NkColors.TextPrimary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }
    }
    Spacer(Modifier.height(8.dp))
    val filtered = records.filter {
        when (filter) {
            "ALL" -> true
            "ISSUE" -> it.isIssue
            else -> it.recordType == filter
        }
    }
    if (filtered.isEmpty()) {
        NkCard(contentPadding = 12) {
            Text("سابقه‌ای در این بخش ثبت نشده است.", style = MaterialTheme.typography.bodyMedium, color = NkColors.TextSecondary)
        }
        return
    }
    filtered.forEach { record ->
        NkCard(modifier = Modifier.padding(bottom = 8.dp), contentPadding = 12, onClick = { onEdit(record) }) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(record.title, style = MaterialTheme.typography.titleMedium, color = NkColors.TextPrimary, fontWeight = FontWeight.Bold)
                        Text(
                            "${record.category} • ${JalaliDateUtils.format(record.date)} • ${PersianUtils.formatKm(record.odometer)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = NkColors.TextSecondary
                        )
                        if (record.workshop.isNotBlank()) {
                            Text("تعمیرگاه: ${record.workshop}", style = MaterialTheme.typography.bodySmall, color = NkColors.TextSecondary)
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(PersianUtils.formatTomanShort(record.totalCost), style = MaterialTheme.typography.labelLarge, color = NkColors.Primary, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (record.isIssue) {
                                StatusChip(
                                    if (record.isResolved) "حل‌شده" else "ایراد باز",
                                    if (record.isResolved) NkStatus.SUCCESS else NkStatus.DANGER
                                )
                            }
                            Text(
                                "حذف",
                                style = MaterialTheme.typography.labelSmall,
                                color = NkColors.Danger,
                                modifier = Modifier.clickableText { onDelete(record) }
                            )
                        }
                    }
                }
                if (record.description.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(record.description, style = MaterialTheme.typography.bodySmall, color = NkColors.TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun PartsTab(
    snapshot: VehicleSnapshot,
    analysis: com.m.netkhodro.feature.reports.data.VehicleAnalysis,
    onAdd: () -> Unit,
    onDelete: (PartEntity) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("قطعات مصرفی", style = MaterialTheme.typography.titleMedium, color = NkColors.TextPrimary, modifier = Modifier.weight(1f))
        Text("افزودن قطعه", style = MaterialTheme.typography.labelLarge, color = NkColors.Primary, modifier = Modifier.clickableText(onAdd))
    }
    Spacer(Modifier.height(6.dp))
    if (snapshot.parts.isEmpty()) {
        NkCard(contentPadding = 12) {
            Text("قطعه‌ای ثبت نشده. قطعات مصرفی مثل باتری، لاستیک و فیلتر را ثبت کنید تا موعد تعویضشان یادآوری شود.", style = MaterialTheme.typography.bodyMedium, color = NkColors.TextSecondary)
        }
        return
    }
    analysis.partDues.forEach { partDue ->
        val part = partDue.part
        val status = when (partDue.status) {
            DueStatus.OVERDUE -> NkStatus.DANGER
            DueStatus.DUE_SOON -> NkStatus.WARNING
            DueStatus.OK -> NkStatus.SUCCESS
            DueStatus.UNKNOWN -> NkStatus.NEUTRAL
        }
        NkCard(modifier = Modifier.padding(bottom = 8.dp), contentPadding = 12) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(part.name, style = MaterialTheme.typography.titleMedium, color = NkColors.TextPrimary, fontWeight = FontWeight.Bold)
                        Text(
                            listOf(part.brand, part.model, part.partNumber).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "بدون برند" },
                            style = MaterialTheme.typography.bodySmall,
                            color = NkColors.TextSecondary
                        )
                        Text(
                            "نصب: ${JalaliDateUtils.format(part.installDate)} • ${PersianUtils.formatKm(part.installOdometer)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = NkColors.TextSecondary
                        )
                        partDue.nextReplaceOdometer?.let {
                            Text("تعویض بعدی: حدود ${PersianUtils.formatKm(it)}", style = MaterialTheme.typography.bodySmall, color = NkColors.TextSecondary)
                        }
                        partDue.nextReplaceDate?.let {
                            Text("یا تا ${JalaliDateUtils.format(it)}", style = MaterialTheme.typography.bodySmall, color = NkColors.TextSecondary)
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        StatusChip(partDue.status.label, status)
                        Spacer(Modifier.height(6.dp))
                        Text("حذف", style = MaterialTheme.typography.labelSmall, color = NkColors.Danger, modifier = Modifier.clickableText { onDelete(part) })
                    }
                }
                if (part.purchasePrice + part.installCost > 0) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "هزینه قطعه و نصب: ${PersianUtils.formatToman(part.purchasePrice + part.installCost)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = NkColors.Primary
                    )
                }
            }
        }
    }
}

@Composable
private fun OdometerTab(
    snapshot: VehicleSnapshot,
    analysis: com.m.netkhodro.feature.reports.data.VehicleAnalysis,
    onAdd: () -> Unit,
    onDelete: (OdometerRecordEntity) -> Unit
) {
    val stats = analysis.odometerStats
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("تاریخچه کیلومتر", style = MaterialTheme.typography.titleMedium, color = NkColors.TextPrimary, modifier = Modifier.weight(1f))
        Text("ثبت کیلومتر", style = MaterialTheme.typography.labelLarge, color = NkColors.Primary, modifier = Modifier.clickableText(onAdd))
    }
    Spacer(Modifier.height(6.dp))
    NkCard(modifier = Modifier.padding(bottom = 8.dp), contentPadding = 12) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                OdometerStat("میانگین روزانه", stats.avgDailyKm?.let { "${PersianNumberBridge.oneDecimal(it)} کیلومتر" } ?: "—")
                OdometerStat("میانگین ماهانه", stats.avgMonthlyKm?.let { PersianUtils.formatKm(it.toLong()) } ?: "—")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                OdometerStat("پیمایش سالانه تخمینی", stats.avgYearlyKm?.let { PersianUtils.formatKm(it.toLong()) } ?: "—")
                OdometerStat("ثبت‌های مشکوک", PersianUtils.toPersianDigits(stats.suspiciousCount))
            }
            if (stats.avgDailyKm == null) {
                Text(
                    "برای تخمین روند، حداقل دو ثبت کیلومتر با فاصله زمانی لازم است.",
                    style = MaterialTheme.typography.bodySmall,
                    color = NkColors.TextSecondary
                )
            }
        }
    }
    if (snapshot.odometerRecords.isEmpty()) {
        NkCard(contentPadding = 12) {
            Text("هنوز کیلومتری ثبت نشده است.", style = MaterialTheme.typography.bodyMedium, color = NkColors.TextSecondary)
        }
        return
    }
    snapshot.odometerRecords.forEach { record ->
        NkCard(modifier = Modifier.padding(bottom = 8.dp), contentPadding = 12) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(PersianUtils.formatKm(record.value), style = MaterialTheme.typography.titleSmall, color = NkColors.TextPrimary, fontWeight = FontWeight.Bold)
                    Text(
                        "${JalaliDateUtils.format(record.date)} • ${OdometerSources.label(record.source)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = NkColors.TextSecondary
                    )
                    if (record.note.isNotBlank()) {
                        Text(record.note, style = MaterialTheme.typography.bodySmall, color = NkColors.TextHint)
                    }
                }
                Text("حذف", style = MaterialTheme.typography.labelSmall, color = NkColors.Danger, modifier = Modifier.clickableText { onDelete(record) })
            }
        }
    }
}

@Composable
private fun OdometerStat(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = NkColors.TextSecondary)
        Text(value, style = MaterialTheme.typography.titleSmall, color = NkColors.TextPrimary, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun CompletePlanDialog(
    plan: MaintenancePlanEntity,
    currentOdometer: Long,
    onDismiss: () -> Unit,
    onConfirm: (Long, Long, String) -> Unit
) {
    var odometer by remember { mutableStateOf(currentOdometer.toString()) }
    var cost by remember { mutableStateOf("") }
    var workshop by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ثبت انجام «${plan.title}»") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("تاریخ انجام: ${JalaliDateUtils.format(JalaliDateUtils.startOfTodayMillis())}", style = MaterialTheme.typography.bodySmall, color = NkColors.TextSecondary)
                NkTextField(
                    value = odometer,
                    onValueChange = { odometer = PersianUtils.toEnglishDigits(it).filter { c -> c.isDigit() }.take(7) },
                    label = "کیلومتر هنگام انجام",
                    keyboardType = KeyboardType.Number
                )
                NkTextField(
                    value = cost,
                    onValueChange = { cost = PersianUtils.toEnglishDigits(it).filter { c -> c.isDigit() } },
                    label = "هزینه (تومان، اختیاری)",
                    keyboardType = KeyboardType.Number
                )
                NkTextField(
                    value = workshop,
                    onValueChange = { workshop = it },
                    label = "تعمیرگاه (اختیاری)"
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onConfirm(PersianUtils.parseNumber(odometer) ?: currentOdometer, PersianUtils.parseNumber(cost) ?: 0, workshop)
            }) { Text("ثبت انجام") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

private fun Modifier.clickableText(onClick: () -> Unit): Modifier = this.clickable(onClick = onClick)

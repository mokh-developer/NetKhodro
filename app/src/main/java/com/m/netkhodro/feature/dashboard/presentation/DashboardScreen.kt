package com.m.netkhodro.feature.dashboard.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m.netkhodro.core.designsystem.character.CharacterMood
import com.m.netkhodro.core.designsystem.character.NatiCharacter
import com.m.netkhodro.core.designsystem.components.*
import com.m.netkhodro.core.designsystem.theme.NkColors
import com.m.netkhodro.core.domain.logic.DueStatus
import com.m.netkhodro.core.domain.logic.GamificationSummary
import com.m.netkhodro.core.domain.logic.HealthLevel
import com.m.netkhodro.core.domain.logic.ReadinessLevel
import com.m.netkhodro.core.domain.model.ExpenseCategories
import com.m.netkhodro.core.domain.model.RecordTypes
import com.m.netkhodro.core.navigation.Routes
import com.m.netkhodro.core.utils.JalaliDateUtils
import com.m.netkhodro.core.utils.PersianUtils
import com.m.netkhodro.feature.vehicles.presentation.MainViewModel
import com.m.netkhodro.feature.vehicles.presentation.VehicleAvatar
import com.m.netkhodro.feature.vehicles.presentation.VehicleHeader
import com.m.netkhodro.feature.vehicles.presentation.VehicleSelectorSheet

@Composable
fun DashboardScreen(
    onNavigate: (String) -> Unit,
    viewModel: DashboardViewModel = hiltViewModel(),
    mainViewModel: MainViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val mainState by mainViewModel.uiState.collectAsStateWithLifecycle()
    var showSelector by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NkColors.Background)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        // Greeting
        Row(verticalAlignment = Alignment.CenterVertically) {
            NatiCharacter(mood = CharacterMood.HAPPY, size = 46)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (state.greetingName.isNotBlank()) "سلام، ${state.greetingName}!" else "سلام!",
                    style = MaterialTheme.typography.titleLarge,
                    color = NkColors.TextPrimary
                )
                Text(
                    JalaliDateUtils.formatLong(System.currentTimeMillis()),
                    style = MaterialTheme.typography.bodySmall,
                    color = NkColors.TextSecondary
                )
            }
            Icon(
                Icons.Filled.AutoAwesome,
                contentDescription = "دستیار نت خودرو",
                tint = NkColors.Accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onNavigate(Routes.ASSISTANT) }
                    .padding(8.dp)
            )
        }
        Spacer(Modifier.height(10.dp))

        VehicleHeader(state = mainState, onClick = { showSelector = true })
        Spacer(Modifier.height(12.dp))

        if (state.loading) {
            LoadingBox()
        } else if (mainState.vehicles.isEmpty() && !state.hasVehicles) {
            NkCard(contentPadding = 20) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    NatiCharacter(mood = CharacterMood.ENCOURAGING, size = 90)
                    Spacer(Modifier.height(8.dp))
                    Text("بیا اولین خودرویت رو ثبت کنیم!", style = MaterialTheme.typography.titleLarge, color = NkColors.TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "با ثبت مشخصات خودرو، پرونده نگهداری، هزینه‌ها و سلامت آن را یک‌جا مدیریت می‌کنی.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = NkColors.TextSecondary,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Spacer(Modifier.height(14.dp))
                    PrimaryButton(text = "افزودن خودرو", onClick = { onNavigate(Routes.vehicleForm()) })
                }
            }
        } else {
            val snapshot = state.snapshot
            val analysis = state.analysis
            if (snapshot == null || analysis == null) {
                LoadingBox()
            } else {
                val vehicle = snapshot.vehicle
                // Vehicle card
                NkCard(contentPadding = 14) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        VehicleAvatar(vehicle, size = 58)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(vehicle.nickname, style = MaterialTheme.typography.titleLarge, color = NkColors.TextPrimary, fontWeight = FontWeight.Bold)
                            Text(
                                listOfNotNull(
                                    vehicle.brand.takeIf { it.isNotBlank() },
                                    vehicle.model.takeIf { it.isNotBlank() },
                                    vehicle.productionYear.takeIf { it > 0 }?.let { PersianUtils.toPersianDigits(it) }
                                ).joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = NkColors.TextSecondary
                            )
                            if (vehicle.plate.isNotBlank()) {
                                Text(vehicle.plate, style = MaterialTheme.typography.labelMedium, color = NkColors.Primary)
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("کارکرد فعلی", style = MaterialTheme.typography.labelSmall, color = NkColors.TextSecondary)
                            Text(PersianUtils.formatKm(vehicle.currentOdometer), style = MaterialTheme.typography.titleMedium, color = NkColors.Primary, fontWeight = FontWeight.Bold)
                            Text(
                                "ثبت کیلومتر",
                                style = MaterialTheme.typography.labelMedium,
                                color = NkColors.Accent,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onNavigate(Routes.ODOMETER_FORM) }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))

                // Index cards
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val healthStatus = when (analysis.health.level) {
                        HealthLevel.GOOD -> NkStatus.SUCCESS
                        HealthLevel.NEEDS_ATTENTION -> NkStatus.WARNING
                        HealthLevel.URGENT -> NkStatus.DANGER
                        HealthLevel.INSUFFICIENT_DATA -> NkStatus.NEUTRAL
                    }
                    MetricCard(
                        title = "شاخص سلامت نگهداری",
                        value = analysis.health.level.label,
                        subtitle = analysis.health.score?.let { "امتیاز ثبت: ${PersianUtils.toPersianDigits(it)} از ۱۰۰" },
                        status = healthStatus,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(Routes.REPORTS) }
                    )
                    val readinessStatus = when (analysis.readiness.level) {
                        ReadinessLevel.READY -> NkStatus.SUCCESS
                        ReadinessLevel.NEEDS_CHECK -> NkStatus.WARNING
                        ReadinessLevel.MAJOR_ISSUE -> NkStatus.DANGER
                        ReadinessLevel.UNKNOWN -> NkStatus.NEUTRAL
                    }
                    MetricCard(
                        title = "آماده‌به‌کاری",
                        value = analysis.readiness.level.label,
                        subtitle = analysis.readiness.safetyWarning ?: "بر اساس اطلاعات ثبت‌شده",
                        status = readinessStatus,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(Routes.REPORTS) }
                    )
                }
                Spacer(Modifier.height(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricCard(
                        title = "هزینه این ماه",
                        value = PersianUtils.formatTomanShort(analysis.costSummary.currentMonth),
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(Routes.EXPENSES) }
                    )
                    MetricCard(
                        title = "هزینه امسال",
                        value = PersianUtils.formatTomanShort(analysis.costSummary.currentYear),
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(Routes.EXPENSES) }
                    )
                }
                Spacer(Modifier.height(10.dp))

                // Economy card
                NkCard(onClick = { onNavigate(Routes.REPORTS) }, contentPadding = 14) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, tint = NkColors.Secondary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("اقتصاد خودرو (هزینه مالکیت)", style = MaterialTheme.typography.titleSmall, color = NkColors.Secondary)
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            Column {
                                Text("مجموع هزینه ثبت‌شده", style = MaterialTheme.typography.labelSmall, color = NkColors.TextSecondary)
                                Text(PersianUtils.formatToman(analysis.tco.runningCost), style = MaterialTheme.typography.titleMedium, color = NkColors.TextPrimary, fontWeight = FontWeight.Bold)
                            }
                            Column {
                                Text("هزینه هر کیلومتر", style = MaterialTheme.typography.labelSmall, color = NkColors.TextSecondary)
                                Text(
                                    analysis.tco.perKm?.let { "${PersianUtils.formatNumber(it)} تومان" } ?: "داده کافی نیست",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = NkColors.TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        analysis.tco.forecast?.let { forecast ->
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "پیش‌بینی ${PersianUtils.toPersianDigits(forecast.months)} ماه آینده: ${PersianUtils.formatTomanShort(forecast.expected)} (بازه ${PersianUtils.formatTomanShort(forecast.low)} تا ${PersianUtils.formatTomanShort(forecast.high)} • اطمینان ${forecast.confidenceLabel})",
                                style = MaterialTheme.typography.bodySmall,
                                color = NkColors.TextSecondary
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))

                // Assistant bubble
                Row(verticalAlignment = Alignment.Top) {
                    NatiCharacter(
                        mood = state.topInsight?.mood ?: CharacterMood.HAPPY,
                        size = 62
                    )
                    Spacer(Modifier.width(8.dp))
                    NkCard(onClick = { onNavigate(Routes.ASSISTANT) }, contentPadding = 12, modifier = Modifier.weight(1f)) {
                        Column {
                            Text(
                                state.topInsight?.text ?: "همه‌چیز مرتبه! من اینجام تا کمکت کنم ماشینت همیشه سالم بمونه.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = NkColors.TextPrimary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text("گفتگو با نتی", style = MaterialTheme.typography.labelMedium, color = NkColors.Primary)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))

                // Quick actions
                SectionHeader(title = "دسترسی سریع")
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickAction("ثبت سرویس", Icons.Filled.Build, Modifier.weight(1f)) { onNavigate(Routes.recordForm(RecordTypes.SERVICE)) }
                    QuickAction("ثبت تعمیر", Icons.Filled.Handyman, Modifier.weight(1f)) { onNavigate(Routes.recordForm(RecordTypes.REPAIR)) }
                    QuickAction("ثبت هزینه", Icons.Filled.Payments, Modifier.weight(1f)) { onNavigate(Routes.expenseForm()) }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickAction("ثبت کیلومتر", Icons.Filled.Speed, Modifier.weight(1f)) { onNavigate(Routes.ODOMETER_FORM) }
                    QuickAction("بازرسی خودرو", Icons.Filled.FactCheck, Modifier.weight(1f)) { onNavigate(Routes.INSPECTION_FORM) }
                    QuickAction("پرونده خودرو", Icons.Filled.Description, Modifier.weight(1f)) { onNavigate(Routes.vehicleProfile(vehicle.id)) }
                }
                Spacer(Modifier.height(14.dp))

                // Due services
                val upcoming = analysis.serviceDues.filter { it.status == DueStatus.OVERDUE || it.status == DueStatus.DUE_SOON }
                SectionHeader(
                    title = "سرویس‌های در پیش",
                    actionText = "همه",
                    onAction = { onNavigate(Routes.MAINTENANCE) }
                )
                if (upcoming.isEmpty()) {
                    NkCard(contentPadding = 12) {
                        Text("سرویس عقب‌افتاده یا نزدیک به موعدی نداری.", style = MaterialTheme.typography.bodyMedium, color = NkColors.TextSecondary)
                    }
                } else {
                    upcoming.take(3).forEach { due ->
                        NkCard(modifier = Modifier.padding(bottom = 8.dp), contentPadding = 12, onClick = { onNavigate(Routes.MAINTENANCE) }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(due.title, style = MaterialTheme.typography.titleMedium, color = NkColors.TextPrimary)
                                    Text(
                                        due.remainingText(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = NkColors.TextSecondary
                                    )
                                }
                                StatusChip(
                                    text = due.status.label,
                                    status = if (due.status == DueStatus.OVERDUE) NkStatus.DANGER else NkStatus.WARNING
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))

                // Latest records & expenses
                SectionHeader(title = "آخرین تعمیرات و سرویس‌ها", actionText = "همه", onAction = { onNavigate(Routes.TIMELINE.replace("{vehicleId}", vehicle.id)) }
                )
                val latestRecords = snapshot.records.sortedByDescending { it.date }.take(2)
                if (latestRecords.isEmpty()) {
                    Text("هنوز عملیاتی ثبت نشده است.", style = MaterialTheme.typography.bodySmall, color = NkColors.TextSecondary)
                } else {
                    latestRecords.forEach { record ->
                        NkCard(modifier = Modifier.padding(bottom = 8.dp), contentPadding = 12) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(record.title, style = MaterialTheme.typography.titleSmall, color = NkColors.TextPrimary)
                                    Text(
                                        "${JalaliDateUtils.format(record.date)} • ${PersianUtils.formatKm(record.odometer)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = NkColors.TextSecondary
                                    )
                                }
                                Text(PersianUtils.formatTomanShort(record.totalCost), style = MaterialTheme.typography.labelLarge, color = NkColors.Primary)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))

                SectionHeader(title = "آخرین هزینه‌ها", actionText = "همه", onAction = { onNavigate(Routes.EXPENSES) })
                val latestExpenses = snapshot.expenses.sortedByDescending { it.date }.take(2)
                if (latestExpenses.isEmpty()) {
                    Text("هنوز هزینه‌ای ثبت نشده است.", style = MaterialTheme.typography.bodySmall, color = NkColors.TextSecondary)
                } else {
                    latestExpenses.forEach { expense ->
                        NkCard(modifier = Modifier.padding(bottom = 8.dp), contentPadding = 12) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(expense.title, style = MaterialTheme.typography.titleSmall, color = NkColors.TextPrimary)
                                    Text(
                                        "${ExpenseCategories.label(expense.category)} • ${JalaliDateUtils.format(expense.date)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = NkColors.TextSecondary
                                    )
                                }
                                Text(PersianUtils.formatTomanShort(expense.amount), style = MaterialTheme.typography.labelLarge, color = NkColors.Primary)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))

                // Gamification
                state.gamification?.let { game ->
                    GamificationCard(game, onClick = { onNavigate(Routes.ACHIEVEMENTS) })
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
fun QuickAction(label: String, icon: ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    NkCard(modifier = modifier, onClick = onClick, contentPadding = 10) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(NkColors.PrimarySoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = NkColors.Primary, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = NkColors.TextPrimary, maxLines = 1)
        }
    }
}

@Composable
fun GamificationCard(game: GamificationSummary, onClick: () -> Unit) {
    NkCard(onClick = onClick, contentPadding = 14, background = NkColors.Secondary) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = NkColors.Accent, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("امتیاز مراقبت: ${PersianUtils.toPersianDigits(game.points)}", style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold)
                Text(
                    "سطح: ${game.levelTitle} • زنجیره ثبت: ${PersianUtils.toPersianDigits(game.streakDays)} روز",
                    style = MaterialTheme.typography.bodySmall,
                    color = NkColors.SecondaryLight
                )
            }
            Text("دستاوردها", style = MaterialTheme.typography.labelMedium, color = NkColors.Accent)
        }
    }
}

fun com.m.netkhodro.core.domain.logic.ServiceDue.remainingText(): String {
    val parts = mutableListOf<String>()
    remainingDays?.let { days ->
        parts += if (days < 0) "${PersianUtils.toPersianDigits(-days)} روز گذشته"
        else "${PersianUtils.toPersianDigits(days)} روز مانده"
    }
    remainingKm?.let { km ->
        parts += if (km < 0) "${PersianUtils.formatNumber(-km)} کیلومتر گذشته"
        else "${PersianUtils.formatNumber(km)} کیلومتر مانده"
    }
    return if (parts.isEmpty()) "بدون سابقه قبلی" else parts.joinToString(" • ")
}

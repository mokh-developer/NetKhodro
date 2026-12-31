package com.m.netkhodro.feature.vehicles.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m.netkhodro.core.designsystem.components.*
import com.m.netkhodro.core.designsystem.theme.NkColors
import com.m.netkhodro.core.domain.logic.HealthLevel
import com.m.netkhodro.core.domain.logic.ReadinessLevel
import com.m.netkhodro.core.domain.model.*
import com.m.netkhodro.core.utils.JalaliDateUtils
import com.m.netkhodro.core.utils.PersianUtils

@Composable
fun VehicleProfileScreen(
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onOpenTimeline: (String) -> Unit,
    onDeleted: () -> Unit,
    viewModel: VehicleProfileViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showRename by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var renameText by remember { mutableStateOf("") }

    LaunchedEffect(state.deleted) {
        if (state.deleted) onDeleted()
    }
    LaunchedEffect(state.message) {
        if (state.message != null) {
            kotlinx.coroutines.delay(2500)
            viewModel.clearMessage()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NkColors.Background)
            .statusBarsPadding()
    ) {
        NkTopBar(title = "پرونده خودرو", onBack = onBack)
        val snapshot = state.snapshot
        val analysis = state.analysis
        if (state.loading) {
            LoadingBox()
        } else if (snapshot == null) {
            EmptyState(title = "خودرو پیدا نشد", message = "ممکن است این خودرو حذف شده باشد.", icon = Icons.Filled.DirectionsCar)
        } else {
            val vehicle = snapshot.vehicle
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                state.message?.let { InfoBanner(text = it, status = NkStatus.SUCCESS) }
                NkCard(contentPadding = 14) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        VehicleAvatar(vehicle, size = 64)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(vehicle.nickname, style = MaterialTheme.typography.titleLarge, color = NkColors.TextPrimary, fontWeight = FontWeight.Bold)
                            Text(
                                listOf(vehicle.brand, vehicle.model, vehicle.trim).filter { it.isNotBlank() }.joinToString(" "),
                                style = MaterialTheme.typography.bodyMedium,
                                color = NkColors.TextSecondary
                            )
                            if (vehicle.plate.isNotBlank()) {
                                Text(vehicle.plate, style = MaterialTheme.typography.labelMedium, color = NkColors.Primary)
                            }
                            if (vehicle.isArchived) {
                                Spacer(Modifier.height(4.dp))
                                StatusChip("آرشیو شده", NkStatus.NEUTRAL)
                            }
                        }
                        SecondaryButton(
                            text = "ویرایش",
                            onClick = { onEdit(vehicle.id) },
                            modifier = Modifier.width(90.dp)
                        )
                    }
                }

                if (analysis != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val healthStatus = when (analysis.health.level) {
                            HealthLevel.GOOD -> NkStatus.SUCCESS
                            HealthLevel.NEEDS_ATTENTION -> NkStatus.WARNING
                            HealthLevel.URGENT -> NkStatus.DANGER
                            HealthLevel.INSUFFICIENT_DATA -> NkStatus.NEUTRAL
                        }
                        MetricCard(
                            "شاخص سلامت نگهداری",
                            analysis.health.level.label,
                            subtitle = analysis.health.score?.let { "امتیاز: ${PersianUtils.toPersianDigits(it)} از ۱۰۰" },
                            status = healthStatus,
                            modifier = Modifier.weight(1f)
                        )
                        val readinessStatus = when (analysis.readiness.level) {
                            ReadinessLevel.READY -> NkStatus.SUCCESS
                            ReadinessLevel.NEEDS_CHECK -> NkStatus.WARNING
                            ReadinessLevel.MAJOR_ISSUE -> NkStatus.DANGER
                            ReadinessLevel.UNKNOWN -> NkStatus.NEUTRAL
                        }
                        MetricCard(
                            "آماده‌به‌کاری",
                            analysis.readiness.level.label,
                            status = readinessStatus,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                NkCard(contentPadding = 14) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("مشخصات و اطلاعات", style = MaterialTheme.typography.titleMedium, color = NkColors.TextPrimary)
                        InfoRow("نوع خودرو", VehicleTypes.label(vehicle.vehicleType))
                        if (vehicle.manufacturer.isNotBlank()) InfoRow("سازنده", vehicle.manufacturer)
                        if (vehicle.productionYear > 0) InfoRow("سال تولید", PersianUtils.toPersianDigits(vehicle.productionYear))
                        if (vehicle.engineDisplacement > 0) InfoRow("حجم موتور", "${PersianUtils.formatNumber(vehicle.engineDisplacement.toLong())} سی‌سی")
                        if (vehicle.fuelType.isNotBlank()) InfoRow("نوع سوخت", FuelTypes.label(vehicle.fuelType))
                        if (vehicle.transmissionType.isNotBlank()) InfoRow("گیربکس", TransmissionTypes.label(vehicle.transmissionType))
                        InfoRow("کارکرد فعلی", PersianUtils.formatKm(vehicle.currentOdometer))
                        if (vehicle.ownershipStatus.isNotBlank()) InfoRow("وضعیت مالکیت", OwnershipStatuses.label(vehicle.ownershipStatus))
                        if (vehicle.usageLevel.isNotBlank()) InfoRow("وضعیت استفاده", UsageLevels.label(vehicle.usageLevel))
                        vehicle.purchaseDate?.let { InfoRow("تاریخ خرید", JalaliDateUtils.formatLong(it)) }
                        vehicle.purchasePrice?.let { InfoRow("قیمت خرید", PersianUtils.formatToman(it)) }
                        vehicle.insuranceExpiry?.let { InfoRow("پایان بیمه‌نامه", JalaliDateUtils.formatLong(it)) }
                        vehicle.inspectionExpiry?.let { InfoRow("پایان معاینه فنی", JalaliDateUtils.formatLong(it)) }
                    }
                }

                PrimaryButton(
                    text = "پرونده دیجیتال و خط زمانی",
                    onClick = { onOpenTimeline(vehicle.id) }
                )

                NkCard(contentPadding = 14) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("مدیریت خودرو", style = MaterialTheme.typography.titleMedium, color = NkColors.TextPrimary)
                        SecondaryButton(text = "تغییر نام مستعار", onClick = {
                            renameText = vehicle.nickname
                            showRename = true
                        })
                        SecondaryButton(
                            text = if (vehicle.isArchived) "خارج کردن از آرشیو" else "آرشیو خودرو",
                            onClick = { viewModel.archive(!vehicle.isArchived) }
                        )
                        SecondaryButton(text = "حذف خودرو", onClick = { showDelete = true })
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    if (showRename) {
        AlertDialog(
            onDismissRequest = { showRename = false },
            title = { Text("تغییر نام مستعار") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("نام مستعار") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.rename(renameText)
                    showRename = false
                }) { Text("ذخیره") }
            },
            dismissButton = {
                TextButton(onClick = { showRename = false }) { Text("انصراف") }
            }
        )
    }

    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text("حذف خودرو") },
            text = { Text("با حذف خودرو، تمام سرویس‌ها، هزینه‌ها، قطعات و سوابق آن حذف می‌شود. این کار قابل بازگشت نیست.") },
            confirmButton = {
                TextButton(onClick = {
                    showDelete = false
                    viewModel.delete()
                }) { Text("حذف", color = NkColors.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { showDelete = false }) { Text("انصراف") }
            }
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = NkColors.TextSecondary)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = NkColors.TextPrimary, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun TimelineScreen(
    onBack: () -> Unit,
    viewModel: VehicleProfileViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var filter by remember { mutableStateOf("ALL") }
    val filters = listOf(
        "ALL" to "همه",
        "SERVICE" to "سرویس",
        "REPAIR" to "تعمیر",
        "ISSUE" to "ایراد",
        "EXPENSE" to "هزینه",
        "PART" to "قطعه",
        "INSPECTION" to "بازرسی",
        "ODOMETER" to "کیلومتر",
        "PURCHASE" to "خرید"
    )
    val events = state.timelineEvents.filter { filter == "ALL" || it.type == filter }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NkColors.Background)
            .statusBarsPadding()
    ) {
        NkTopBar(title = "خط زمانی خودرو", onBack = onBack)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            filters.forEach { (code, label) ->
                val selected = code == filter
                Surface(
                    onClick = { filter = code },
                    shape = RoundedCornerShape(50),
                    color = if (selected) NkColors.Primary else NkColors.Surface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) NkColors.Primary else NkColors.Outline)
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) Color.White else NkColors.TextPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
        if (state.loading) {
            LoadingBox()
        } else if (events.isEmpty()) {
            EmptyState(
                title = "رویدادی ثبت نشده",
                message = "با ثبت سرویس، هزینه، قطعه یا بازرسی، خط زمانی خودرو پر می‌شود.",
                icon = Icons.Filled.Timeline
            )
        } else {
            LazyColumn(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(events, key = { it.id }) { event ->
                    TimelineEventCard(event)
                }
            }
        }
    }
}

@Composable
private fun TimelineEventCard(event: TimelineEvent) {
    val (label, status) = when (event.type) {
        "PURCHASE" -> "خرید خودرو" to NkStatus.INFO
        "SERVICE" -> "سرویس" to NkStatus.SUCCESS
        "REPAIR" -> "تعمیر" to NkStatus.WARNING
        "ISSUE" -> "ایراد" to NkStatus.DANGER
        "EXPENSE" -> "هزینه" to NkStatus.NEUTRAL
        "PART" -> "قطعه" to NkStatus.INFO
        "INSPECTION" -> "بازرسی" to NkStatus.SUCCESS
        else -> "کیلومتر" to NkStatus.NEUTRAL
    }
    NkCard(contentPadding = 12) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusChip(label, status)
                    Spacer(Modifier.width(8.dp))
                    Text(JalaliDateUtils.format(event.date), style = MaterialTheme.typography.labelMedium, color = NkColors.TextSecondary)
                }
                Spacer(Modifier.height(6.dp))
                Text(event.title, style = MaterialTheme.typography.titleMedium, color = NkColors.TextPrimary)
                if (event.subtitle.isNotBlank()) {
                    Text(event.subtitle, style = MaterialTheme.typography.bodySmall, color = NkColors.TextSecondary)
                }
            }
            event.amount?.let { amount ->
                Text(PersianUtils.formatTomanShort(amount), style = MaterialTheme.typography.labelLarge, color = NkColors.Primary)
            }
        }
    }
}

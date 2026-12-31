package com.m.netkhodro.feature.vehicles.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m.netkhodro.core.database.OdometerRecordEntity
import com.m.netkhodro.core.designsystem.components.*
import com.m.netkhodro.core.designsystem.theme.NkColors
import com.m.netkhodro.core.domain.model.OdometerSources
import com.m.netkhodro.core.utils.JalaliDateUtils
import com.m.netkhodro.core.utils.PersianUtils

@Composable
fun OdometerScreen(
    onBack: () -> Unit,
    viewModel: OdometerViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var kmText by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf(JalaliDateUtils.format(JalaliDateUtils.startOfTodayMillis())) }
    var source by remember { mutableStateOf(OdometerSources.MANUAL) }
    var note by remember { mutableStateOf("") }
    var editTarget by remember { mutableStateOf<OdometerRecordEntity?>(null) }
    var editValue by remember { mutableStateOf("") }

    LaunchedEffect(state.message) {
        if (state.message != null) {
            kmText = ""
            note = ""
            kotlinx.coroutines.delay(2500)
            viewModel.consumeMessage()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NkColors.Background)
            .statusBarsPadding()
    ) {
        NkTopBar(title = "مدیریت کیلومتر", onBack = onBack)
        val vehicle = state.vehicle
        if (state.loading) {
            LoadingBox()
        } else if (vehicle == null) {
            EmptyState(title = "خودروی فعالی وجود ندارد", message = "ابتدا یک خودرو انتخاب کنید.", icon = Icons.Filled.Speed)
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                state.message?.let { InfoBanner(text = it, status = NkStatus.SUCCESS) }
                state.error?.let { InfoBanner(text = it, status = NkStatus.DANGER) }

                NkCard(contentPadding = 12) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(vehicle.nickname, style = MaterialTheme.typography.titleMedium, color = NkColors.TextPrimary)
                            Text("کارکرد فعلی: ${PersianUtils.formatKm(vehicle.currentOdometer)}", style = MaterialTheme.typography.bodySmall, color = NkColors.TextSecondary)
                        }
                        StatusChip(OdometerSources.label(OdometerSources.MANUAL), NkStatus.INFO)
                    }
                }

                Text("ثبت کیلومتر جدید", style = MaterialTheme.typography.titleMedium, color = NkColors.TextPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NkTextField(
                        value = kmText,
                        onValueChange = { kmText = PersianUtils.toEnglishDigits(it).filter { c -> c.isDigit() }.take(7) },
                        label = "کیلومتر *",
                        placeholder = "مثلاً ۸۵۰۰۰",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f)
                    )
                    NkTextField(
                        value = dateText,
                        onValueChange = { dateText = it },
                        label = "تاریخ (شمسی) *",
                        placeholder = "۱۴۰۳/۰۵/۱۲",
                        modifier = Modifier.weight(1f)
                    )
                }
                Text("نحوه ثبت", style = MaterialTheme.typography.labelMedium, color = NkColors.TextSecondary)
                ChipRow(
                    options = OdometerSources.let { listOf(it.MANUAL, it.SERVICE, it.REPAIR, it.FUEL, it.PERIODIC) },
                    selected = source,
                    label = OdometerSources::label,
                    onSelect = { source = it }
                )
                NkTextField(value = note, onValueChange = { note = it }, label = "یادداشت (اختیاری)")
                PrimaryButton(
                    text = "ثبت کیلومتر",
                    onClick = { viewModel.add(kmText, dateText, source, note) },
                    enabled = kmText.isNotBlank()
                )

                // Prediction card
                state.prediction?.let { prediction ->
                    NkCard(contentPadding = 12) {
                        Column {
                            Text("تخمین رسیدن به ${PersianUtils.formatKm(prediction.targetKm)}", style = MaterialTheme.typography.titleSmall, color = NkColors.TextPrimary)
                            Spacer(Modifier.height(4.dp))
                            if (prediction.predictedDate != null) {
                                Text(
                                    "تخمینی: ${JalaliDateUtils.formatLong(prediction.predictedDate)} (±${PersianUtils.toPersianDigits(prediction.uncertaintyDays ?: 0)} روز)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = NkColors.Primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(prediction.basis, style = MaterialTheme.typography.bodySmall, color = NkColors.TextSecondary)
                            Text(
                                "این تاریخ تخمینی است و به روند واقعی استفاده شما بستگی دارد.",
                                style = MaterialTheme.typography.labelSmall,
                                color = NkColors.TextHint
                            )
                        }
                    }
                }

                // Stats
                state.stats?.let { stats ->
                    NkCard(contentPadding = 12) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("روند استفاده از خودرو", style = MaterialTheme.typography.titleSmall, color = NkColors.TextPrimary)
                            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                                StatBlock("روزانه", stats.avgDailyKm?.let { "${PersianUtils.toPersianDigits((kotlin.math.round(it * 10) / 10).toString().removeSuffix(".0"))} کیلومتر" } ?: "—")
                                StatBlock("ماهانه", stats.avgMonthlyKm?.let { PersianUtils.formatKm(it.toLong()) } ?: "—")
                                StatBlock("سالانه", stats.avgYearlyKm?.let { PersianUtils.formatKm(it.toLong()) } ?: "—")
                            }
                            if (stats.suspiciousCount > 0) {
                                InfoBanner(
                                    text = "${PersianUtils.toPersianDigits(stats.suspiciousCount)} ثبت کیلومتر غیرمنطقی شناسایی شد. می‌توانید آن را اصلاح یا حذف کنید.",
                                    status = NkStatus.WARNING
                                )
                            }
                        }
                    }
                }

                Text("تاریخچه کیلومتر", style = MaterialTheme.typography.titleMedium, color = NkColors.TextPrimary)
                if (state.records.isEmpty()) {
                    Text("هنوز کیلومتری ثبت نشده است.", style = MaterialTheme.typography.bodyMedium, color = NkColors.TextSecondary)
                } else {
                    state.records.forEach { record ->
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
                                        Text(record.note, style = MaterialTheme.typography.labelSmall, color = NkColors.TextHint)
                                    }
                                }
                                Text(
                                    "اصلاح",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = NkColors.Primary,
                                    modifier = Modifier
                                        .clickable {
                                            editTarget = record
                                            editValue = record.value.toString()
                                        }
                                        .padding(6.dp)
                                )
                                Text(
                                    "حذف",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = NkColors.Danger,
                                    modifier = Modifier
                                        .clickable { viewModel.delete(record) }
                                        .padding(6.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    state.forcePending?.let { pending ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissForce() },
            title = { Text("تأیید ثبت کیلومتر") },
            text = { Text(pending.message) },
            confirmButton = { TextButton(onClick = { viewModel.confirmForce() }) { Text("ثبت با تأیید") } },
            dismissButton = { TextButton(onClick = { viewModel.dismissForce() }) { Text("انصراف") } }
        )
    }

    editTarget?.let { record ->
        AlertDialog(
            onDismissRequest = { editTarget = null },
            title = { Text("اصلاح ثبت کیلومتر") },
            text = {
                NkTextField(
                    value = editValue,
                    onValueChange = { editValue = PersianUtils.toEnglishDigits(it).filter { c -> c.isDigit() }.take(7) },
                    label = "کیلومتر درست",
                    keyboardType = KeyboardType.Number
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.correct(record, editValue)
                    editTarget = null
                }) { Text("ذخیره") }
            },
            dismissButton = { TextButton(onClick = { editTarget = null }) { Text("انصراف") } }
        )
    }
}

@Composable
private fun StatBlock(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = NkColors.TextSecondary)
        Text(value, style = MaterialTheme.typography.titleSmall, color = NkColors.TextPrimary, fontWeight = FontWeight.Bold)
    }
}

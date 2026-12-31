package com.m.netkhodro.feature.maintenance.presentation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m.netkhodro.core.designsystem.components.*
import com.m.netkhodro.core.designsystem.theme.NkColors
import com.m.netkhodro.core.domain.model.MaintenanceCategories
import com.m.netkhodro.core.domain.model.RecordTypes
import com.m.netkhodro.core.utils.PersianUtils
import com.m.netkhodro.feature.vehicles.presentation.ChipRow

@Composable
fun RecordFormScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    viewModel: RecordFormViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.saved) { if (state.saved) onSaved() }
    val invoicePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.update { it.copy(invoiceUri = uri.toString()) }
    }
    val categories = MaintenanceCategories.categoriesFor(state.recordType)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NkColors.Background)
            .statusBarsPadding()
    ) {
        NkTopBar(
            title = (if (state.recordId == null) "ثبت " else "ویرایش ") +
                if (state.recordType == RecordTypes.REPAIR) "تعمیر" else "سرویس",
            onBack = onBack
        )
        if (state.loading) {
            LoadingBox()
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (state.vehicleName.isNotBlank()) {
                    InfoBanner(text = "خودرو: ${state.vehicleName}", status = NkStatus.INFO)
                }
                if (state.recordId == null) {
                    Text("نوع عملیات", style = MaterialTheme.typography.titleSmall, color = NkColors.TextPrimary)
                    ChipRow(
                        options = listOf(RecordTypes.SERVICE, RecordTypes.REPAIR),
                        selected = state.recordType,
                        label = { RecordTypes.label(it) },
                        onSelect = { v -> viewModel.update { it.copy(recordType = v, category = "") } }
                    )
                }
                NkTextField(state.title, { v -> viewModel.update { it.copy(title = v) } }, "عنوان عملیات *", placeholder = "مثلاً تعویض روغن موتور")
                Text("دسته‌بندی *", style = MaterialTheme.typography.titleSmall, color = NkColors.TextPrimary)
                ChipRow(
                    options = categories,
                    selected = state.category,
                    label = { it },
                    onSelect = { v -> viewModel.update { it.copy(category = v) } }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NkTextField(
                        value = state.dateText,
                        onValueChange = { v -> viewModel.update { it.copy(dateText = v) } },
                        label = "تاریخ (شمسی) *",
                        placeholder = "۱۴۰۳/۰۵/۱۲",
                        modifier = Modifier.weight(1f)
                    )
                    NkTextField(
                        value = state.odometer,
                        onValueChange = { v -> viewModel.update { it.copy(odometer = PersianUtils.toEnglishDigits(v).filter { c -> c.isDigit() }.take(7)) } },
                        label = "کیلومتر *",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f)
                    )
                }
                NkTextField(state.description, { v -> viewModel.update { it.copy(description = v) } }, "شرح عملیات", singleLine = false)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NkTextField(
                        value = state.partsCost,
                        onValueChange = { v -> viewModel.update { it.copy(partsCost = PersianUtils.toEnglishDigits(v).filter { c -> c.isDigit() }) } },
                        label = "هزینه قطعات",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f)
                    )
                    NkTextField(
                        value = state.laborCost,
                        onValueChange = { v -> viewModel.update { it.copy(laborCost = PersianUtils.toEnglishDigits(v).filter { c -> c.isDigit() }) } },
                        label = "اجرت",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f)
                    )
                }
                NkTextField(
                    value = state.extraCost,
                    onValueChange = { v -> viewModel.update { it.copy(extraCost = PersianUtils.toEnglishDigits(v).filter { c -> c.isDigit() }) } },
                    label = "هزینه جانبی",
                    keyboardType = KeyboardType.Number
                )
                NkCard(contentPadding = 12) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("مجموع هزینه", style = MaterialTheme.typography.titleMedium, color = NkColors.TextPrimary)
                        Text(PersianUtils.formatToman(state.totalCost), style = MaterialTheme.typography.titleMedium, color = NkColors.Primary, fontWeight = FontWeight.Bold)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NkTextField(
                        value = state.workshop,
                        onValueChange = { v -> viewModel.update { it.copy(workshop = v) } },
                        label = "تعمیرگاه",
                        modifier = Modifier.weight(1f)
                    )
                    NkTextField(
                        value = state.technician,
                        onValueChange = { v -> viewModel.update { it.copy(technician = v) } },
                        label = "تعمیرکار",
                        modifier = Modifier.weight(1f)
                    )
                }
                NkTextField(state.note, { v -> viewModel.update { it.copy(note = v) } }, "یادداشت")

                // Issue flags
                NkCard(contentPadding = 10) {
                    Column {
                        CheckRow("این مورد یک ایراد ثبت‌شده است", state.isIssue) { checked ->
                            viewModel.update { it.copy(isIssue = checked, isSafety = if (checked) it.isSafety else false, isResolved = if (checked) it.isResolved else false) }
                        }
                        if (state.isIssue) {
                            CheckRow("مربوط به ایمنی رانندگی است", state.isSafety) { checked ->
                                viewModel.update { it.copy(isSafety = checked) }
                            }
                            CheckRow("این ایراد حل شده است", state.isResolved) { checked ->
                                viewModel.update { it.copy(isResolved = checked) }
                            }
                        }
                    }
                }

                // Invoice image
                SecondaryButton(
                    text = if (state.invoiceUri == null) "افزودن تصویر فاکتور (اختیاری)" else "تغییر تصویر فاکتور",
                    onClick = { invoicePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                )
                if (state.invoiceUri != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        coil.compose.AsyncImage(
                            model = state.invoiceUri,
                            contentDescription = "تصویر فاکتور",
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "حذف تصویر",
                            style = MaterialTheme.typography.labelMedium,
                            color = NkColors.Danger,
                            modifier = Modifier.clickable { viewModel.update { it.copy(invoiceUri = null) } }
                        )
                    }
                }

                if (state.error != null) {
                    InfoBanner(text = state.error!!, status = NkStatus.DANGER)
                }
                PrimaryButton(text = "ذخیره", onClick = viewModel::save, loading = state.saving)
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun CheckRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { onChange(!checked) }) {
        Checkbox(checked = checked, onCheckedChange = onChange)
        Text(label, style = MaterialTheme.typography.bodyMedium, color = NkColors.TextPrimary)
    }
}

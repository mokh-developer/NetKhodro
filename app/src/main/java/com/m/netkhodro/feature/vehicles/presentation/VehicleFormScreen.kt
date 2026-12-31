package com.m.netkhodro.feature.vehicles.presentation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m.netkhodro.core.designsystem.components.*
import com.m.netkhodro.core.designsystem.theme.NkColors
import com.m.netkhodro.core.domain.model.*
import com.m.netkhodro.core.utils.PersianUtils

@Composable
fun VehicleFormScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    viewModel: VehicleFormViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.saved) {
        if (state.saved) onSaved()
    }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            viewModel.update { it.copy(imageUri = uri.toString()) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NkColors.Background)
            .statusBarsPadding()
    ) {
        NkTopBar(title = if (state.vehicleId == null) "افزودن خودرو" else "ویرایش خودرو", onBack = onBack)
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
                // Image picker
                Row(verticalAlignment = Alignment.CenterVertically) {
                    VehicleImagePreview(uri = state.imageUri, name = state.nickname.ifBlank { "خودرو" }, size = 72)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        SecondaryButton(
                            text = if (state.imageUri == null) "انتخاب تصویر خودرو" else "تغییر تصویر خودرو",
                            onClick = {
                                imagePicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.width(200.dp)
                        )
                        if (state.imageUri != null) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "حذف تصویر",
                                style = MaterialTheme.typography.labelMedium,
                                color = NkColors.Danger,
                                modifier = Modifier.clickable { viewModel.update { it.copy(imageUri = null) } }
                            )
                        }
                    }
                }

                NkTextField(
                    value = state.nickname,
                    onValueChange = { v -> viewModel.update { it.copy(nickname = v) } },
                    label = "نام مستعار",
                    placeholder = "مثلاً ماشین خودم، ماشین بابا"
                )

                Text("نوع خودرو", style = MaterialTheme.typography.titleSmall, color = NkColors.TextPrimary)
                ChipRow(VehicleTypes.all, state.vehicleType, VehicleTypes::label) { v -> viewModel.update { it.copy(vehicleType = v) } }

                NkTextField(state.manufacturer, { v -> viewModel.update { it.copy(manufacturer = v) } }, "سازنده", placeholder = "مثلاً ایران‌خودرو")
                NkTextField(state.brand, { v -> viewModel.update { it.copy(brand = v) } }, "برند *", placeholder = "مثلاً دنا")
                NkTextField(state.model, { v -> viewModel.update { it.copy(model = v) } }, "مدل *", placeholder = "مثلاً پلاس")
                NkTextField(state.trim, { v -> viewModel.update { it.copy(trim = v) } }, "تیپ (اختیاری)")

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NkTextField(
                        value = state.productionYear,
                        onValueChange = { v -> viewModel.update { it.copy(productionYear = PersianUtils.toEnglishDigits(v).filter { c -> c.isDigit() }.take(4)) } },
                        label = "سال تولید",
                        placeholder = "۱۳۹۹",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f)
                    )
                    NkTextField(
                        value = state.engineDisplacement,
                        onValueChange = { v -> viewModel.update { it.copy(engineDisplacement = PersianUtils.toEnglishDigits(v).filter { c -> c.isDigit() }.take(5)) } },
                        label = "حجم موتور (سی‌سی)",
                        placeholder = "۱۵۰۰",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("نوع سوخت", style = MaterialTheme.typography.titleSmall, color = NkColors.TextPrimary)
                ChipRow(FuelTypes.all, state.fuelType, FuelTypes::label) { v -> viewModel.update { it.copy(fuelType = v) } }
                Text("نوع گیربکس", style = MaterialTheme.typography.titleSmall, color = NkColors.TextPrimary)
                ChipRow(TransmissionTypes.all, state.transmissionType, TransmissionTypes::label) { v -> viewModel.update { it.copy(transmissionType = v) } }

                NkTextField(
                    value = state.currentOdometer,
                    onValueChange = { v -> viewModel.update { it.copy(currentOdometer = PersianUtils.toEnglishDigits(v).filter { c -> c.isDigit() }.take(7)) } },
                    label = "کارکرد فعلی (کیلومتر)",
                    keyboardType = KeyboardType.Number
                )
                NkTextField(state.plate, { v -> viewModel.update { it.copy(plate = v) } }, "پلاک (اختیاری)")

                Text("وضعیت مالکیت", style = MaterialTheme.typography.titleSmall, color = NkColors.TextPrimary)
                ChipRow(OwnershipStatuses.all, state.ownershipStatus, OwnershipStatuses::label) { v -> viewModel.update { it.copy(ownershipStatus = v) } }
                Text("وضعیت استفاده", style = MaterialTheme.typography.titleSmall, color = NkColors.TextPrimary)
                ChipRow(UsageLevels.all, state.usageLevel, UsageLevels::label) { v -> viewModel.update { it.copy(usageLevel = v) } }

                Text("اطلاعات مالی و تاریخ‌ها (اختیاری)", style = MaterialTheme.typography.titleSmall, color = NkColors.TextPrimary)
                NkTextField(
                    value = state.purchaseDate,
                    onValueChange = { v -> viewModel.update { it.copy(purchaseDate = v) } },
                    label = "تاریخ خرید (شمسی)",
                    placeholder = "۱۴۰۲/۰۵/۱۲"
                )
                NkTextField(
                    value = state.purchasePrice,
                    onValueChange = { v -> viewModel.update { it.copy(purchasePrice = PersianUtils.toEnglishDigits(v).filter { c -> c.isDigit() }) } },
                    label = "قیمت خرید (تومان)",
                    keyboardType = KeyboardType.Number
                )
                NkTextField(
                    value = state.insuranceExpiry,
                    onValueChange = { v -> viewModel.update { it.copy(insuranceExpiry = v) } },
                    label = "تاریخ پایان بیمه‌نامه (شمسی)",
                    placeholder = "۱۴۰۳/۰۵/۱۲"
                )
                NkTextField(
                    value = state.inspectionExpiry,
                    onValueChange = { v -> viewModel.update { it.copy(inspectionExpiry = v) } },
                    label = "تاریخ پایان معاینه فنی (شمسی)",
                    placeholder = "۱۴۰۳/۰۵/۱۲"
                )

                if (state.error != null) {
                    InfoBanner(text = state.error!!, status = NkStatus.DANGER)
                }
                Spacer(Modifier.height(4.dp))
                PrimaryButton(
                    text = "ذخیره خودرو",
                    onClick = viewModel::save,
                    loading = state.saving
                )
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
fun VehicleImagePreview(uri: String?, name: String, size: Int) {
    if (!uri.isNullOrBlank()) {
        coil.compose.AsyncImage(
            model = uri,
            contentDescription = "تصویر $name",
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            modifier = Modifier
                .size(size.dp)
                .clip(RoundedCornerShape(16.dp))
        )
    } else {
        Box(
            modifier = Modifier
                .size(size.dp)
                .background(NkColors.PrimarySoft, RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text("بدون تصویر", style = MaterialTheme.typography.labelSmall, color = NkColors.Primary)
        }
    }
}

@Composable
fun ChipRow(
    options: List<String>,
    selected: String,
    label: (String) -> String,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            Surface(
                onClick = { onSelect(option) },
                shape = RoundedCornerShape(50),
                color = if (isSelected) NkColors.Primary else NkColors.Surface,
                border = androidx.compose.foundation.BorderStroke(1.dp, if (isSelected) NkColors.Primary else NkColors.Outline)
            ) {
                Text(
                    label(option),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSelected) Color.White else NkColors.TextPrimary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }
    }
}

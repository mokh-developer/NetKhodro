package com.m.netkhodro.feature.components.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m.netkhodro.core.designsystem.components.*
import com.m.netkhodro.core.designsystem.theme.NkColors
import com.m.netkhodro.core.utils.PersianUtils

@Composable
fun PartFormScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    viewModel: PartFormViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.saved) { if (state.saved) onSaved() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NkColors.Background)
            .statusBarsPadding()
    ) {
        NkTopBar(title = "ثبت قطعه مصرفی", onBack = onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            NkTextField(state.name, { v -> viewModel.update { it.copy(name = v) } }, "نام قطعه *", placeholder = "مثلاً باتری، لاستیک جلو، فیلتر روغن")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NkTextField(state.brand, { v -> viewModel.update { it.copy(brand = v) } }, "برند", modifier = Modifier.weight(1f))
                NkTextField(state.model, { v -> viewModel.update { it.copy(model = v) } }, "مدل", modifier = Modifier.weight(1f))
            }
            NkTextField(state.partNumber, { v -> viewModel.update { it.copy(partNumber = v) } }, "شماره فنی")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NkTextField(
                    value = state.installDateText,
                    onValueChange = { v -> viewModel.update { it.copy(installDateText = v) } },
                    label = "تاریخ نصب (شمسی) *",
                    modifier = Modifier.weight(1f)
                )
                NkTextField(
                    value = state.installOdometer,
                    onValueChange = { v -> viewModel.update { it.copy(installOdometer = PersianUtils.toEnglishDigits(v).filter { c -> c.isDigit() }.take(7)) } },
                    label = "کیلومتر نصب *",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(1f)
                )
            }
            Text("عمر مفید تخمینی", style = MaterialTheme.typography.titleSmall, color = NkColors.TextPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NkTextField(
                    value = state.expectedLifeKm,
                    onValueChange = { v -> viewModel.update { it.copy(expectedLifeKm = PersianUtils.toEnglishDigits(v).filter { c -> c.isDigit() }.take(7)) } },
                    label = "کیلومتر",
                    placeholder = "مثلاً ۴۰۰۰۰",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(1f)
                )
                NkTextField(
                    value = state.expectedLifeMonths,
                    onValueChange = { v -> viewModel.update { it.copy(expectedLifeMonths = PersianUtils.toEnglishDigits(v).filter { c -> c.isDigit() }.take(3)) } },
                    label = "ماه",
                    placeholder = "مثلاً ۲۴",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NkTextField(
                    value = state.purchasePrice,
                    onValueChange = { v -> viewModel.update { it.copy(purchasePrice = PersianUtils.toEnglishDigits(v).filter { c -> c.isDigit() }) } },
                    label = "قیمت خرید (تومان)",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(1f)
                )
                NkTextField(
                    value = state.installCost,
                    onValueChange = { v -> viewModel.update { it.copy(installCost = PersianUtils.toEnglishDigits(v).filter { c -> c.isDigit() }) } },
                    label = "هزینه نصب",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(1f)
                )
            }
            NkTextField(state.note, { v -> viewModel.update { it.copy(note = v) } }, "یادداشت")
            if (state.error != null) InfoBanner(text = state.error!!, status = NkStatus.DANGER)
            PrimaryButton(text = "ذخیره قطعه", onClick = viewModel::save, loading = state.saving)
            Spacer(Modifier.height(20.dp))
        }
    }
}

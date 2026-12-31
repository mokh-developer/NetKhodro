package com.m.netkhodro.feature.onboarding.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m.netkhodro.core.designsystem.character.CharacterMood
import com.m.netkhodro.core.designsystem.character.NatiCharacter
import com.m.netkhodro.core.designsystem.components.*
import com.m.netkhodro.core.designsystem.theme.NkColors
import com.m.netkhodro.core.domain.model.*
import com.m.netkhodro.core.utils.PersianUtils

@Composable
fun OnboardingScreen(
    onFinished: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.finished) {
        if (state.finished) onFinished()
    }
    val draft = state.draft

    val characterMood = when (state.step) {
        0 -> CharacterMood.HAPPY
        1, 2 -> CharacterMood.CURIOUS
        3, 4 -> CharacterMood.GUIDE
        5 -> CharacterMood.ANALYST
        6 -> CharacterMood.ENCOURAGING
        else -> CharacterMood.CONGRATULATING
    }
    val characterText = when (state.step) {
        0 -> "سلام! من همراه مراقبت از ماشینتم. قراره با هم کاری کنیم که ماشینت سالم‌تر بمونه و هزینه‌های اضافی نداشته باشی."
        1 -> "ماشینت از چه نوعیه؟"
        2 -> "حالا مشخصات ماشینت رو بگو تا پرونده‌اش رو دقیق بسازیم."
        3 -> when (draft.ownershipStatus) {
            OwnershipStatuses.JUST_BOUGHT -> "پس ماشینت رو تازه خریدی! مبارکه! بیا با هم یه پرونده کامل براش بسازیم."
            OwnershipStatuses.LESS_THAN_YEAR -> "خوبه! کمتر از یک ساله که ماشینت رو داری. بیا از همین اول پرونده‌اش رو مرتب کنیم."
            OwnershipStatuses.MORE_THAN_YEAR -> "چند وقته که باهات هستن! سوابقش رو با هم ثبت کنیم."
            OwnershipStatuses.ORIGINAL_OWNER -> "از روز اول مالکش بودی! پرونده کامل ماشینت خیلی به کارت میاد."
            else -> "از کی ماشینت رو داری؟"
        }
        4 -> "معمولاً چقدر از ماشینت استفاده می‌کنی؟"
        5 -> "آخرین سرویس‌های ماشینت چه زمانی بوده؟ اگر یادت نیست، «نامشخص» رو انتخاب کن."
        6 -> "هدف اصلی‌ت از استفاده از نت خودرو چیه؟ می‌تونی چندتا انتخاب کنی."
        7 -> "همه‌چیز آماده‌ست! یه نگاه به اطلاعات بنداز و تأیید کن."
        else -> ""
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NkColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Progress bar
        Column(Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "قدم ${PersianUtils.toPersianDigits(state.step + 1)} از ${PersianUtils.toPersianDigits(viewModel.totalSteps)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = NkColors.TextSecondary
                )
                Text("نت خودرو", style = MaterialTheme.typography.labelMedium, color = NkColors.Primary, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { (state.step + 1).toFloat() / viewModel.totalSteps },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp),
                color = NkColors.Primary,
                trackColor = NkColors.PrimaryLight,
                strokeCap = androidx.compose.ui.graphics.StrokeCap.Round
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NatiCharacter(mood = characterMood, size = 72)
                Spacer(Modifier.width(10.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = NkColors.Surface,
                    shadowElevation = 1.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        characterText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = NkColors.TextPrimary,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
            Spacer(Modifier.height(18.dp))

            when (state.step) {
                0 -> WelcomeStep()
                1 -> VehicleTypeStep(draft.vehicleType, viewModel::updateDraft)
                2 -> SpecsStep(draft, viewModel::updateDraft)
                3 -> OwnershipStep(draft.ownershipStatus, viewModel::updateDraft)
                4 -> UsageStep(draft.usageLevel, viewModel::updateDraft)
                5 -> HistoryStep(draft, viewModel::updateDraft)
                6 -> GoalsStep(draft.goals, viewModel::toggleGoal)
                7 -> SummaryStep(draft)
            }

            if (state.error != null) {
                Spacer(Modifier.height(10.dp))
                InfoBanner(text = state.error!!, status = NkStatus.DANGER)
            }
            Spacer(Modifier.height(20.dp))
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (state.step > 0) {
                SecondaryButton(
                    text = "بازگشت",
                    onClick = viewModel::back,
                    modifier = Modifier.weight(0.4f)
                )
                Spacer(Modifier.width(10.dp))
            }
            PrimaryButton(
                text = when (state.step) {
                    0 -> "شروع کنیم"
                    7 -> "تأیید و ساخت پرونده"
                    else -> "ادامه"
                },
                onClick = { if (state.step == 7) viewModel.finish() else viewModel.next() },
                loading = state.saving,
                modifier = Modifier.weight(0.6f)
            )
        }
    }
}

@Composable
private fun SelectChips(
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    labels: Map<String, String>? = null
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
                    labels?.get(option) ?: option,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSelected) Color.White else NkColors.TextPrimary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun WelcomeStep() {
    NkCard(contentPadding = 18) {
        Column {
            Text("به نت خودرو خوش آمدی!", style = MaterialTheme.typography.titleLarge, color = NkColors.TextPrimary)
            Spacer(Modifier.height(8.dp))
            listOf(
                "هزینه‌های ماشینت رو دقیق می‌بینی",
                "موعد سرویس‌ها رو یادت میاد",
                "پرونده کامل سلامت ماشینت رو داری",
                "چند ماشین رو یک‌جا مدیریت می‌کنی"
            ).forEach { line ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .background(NkColors.Accent, RoundedCornerShape(50))
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(line, style = MaterialTheme.typography.bodyMedium, color = NkColors.TextPrimary)
                }
            }
        }
    }
}

@Composable
private fun VehicleTypeStep(selected: String, update: ((com.m.netkhodro.core.database.OnboardingDraft) -> com.m.netkhodro.core.database.OnboardingDraft) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        VehicleTypes.all.forEach { type ->
            ChoiceCard(
                text = VehicleTypes.label(type),
                selected = selected == type,
                onClick = { update { it.copy(vehicleType = type) } }
            )
        }
    }
}

@Composable
private fun SpecsStep(
    draft: com.m.netkhodro.core.database.OnboardingDraft,
    update: ((com.m.netkhodro.core.database.OnboardingDraft) -> com.m.netkhodro.core.database.OnboardingDraft) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        NkTextField(
            value = draft.manufacturer,
            onValueChange = { v -> update { it.copy(manufacturer = v) } },
            label = "سازنده",
            placeholder = "مثلاً سایپا یا ایران‌خودرو"
        )
        NkTextField(
            value = draft.brand,
            onValueChange = { v -> update { it.copy(brand = v) } },
            label = "برند",
            placeholder = "مثلاً پراید یا تیبا"
        )
        NkTextField(
            value = draft.model,
            onValueChange = { v -> update { it.copy(model = v) } },
            label = "مدل",
            placeholder = "مثلاً ۱۳۱"
        )
        NkTextField(
            value = draft.trim,
            onValueChange = { v -> update { it.copy(trim = v) } },
            label = "تیپ (اختیاری)",
            placeholder = "مثلاً صندوق‌دار"
        )
        NkTextField(
            value = draft.productionYear,
            onValueChange = { v -> update { it.copy(productionYear = PersianUtils.toEnglishDigits(v).filter { c -> c.isDigit() }.take(4)) } },
            label = "سال تولید (شمسی)",
            placeholder = "مثلاً ۱۳۹۷",
            keyboardType = KeyboardType.Number
        )
        NkTextField(
            value = draft.engineDisplacement,
            onValueChange = { v -> update { it.copy(engineDisplacement = PersianUtils.toEnglishDigits(v).filter { c -> c.isDigit() }.take(5)) } },
            label = "حجم موتور (سی‌سی)",
            placeholder = "مثلاً ۱۵۰۰",
            keyboardType = KeyboardType.Number
        )
        Text("نوع سوخت", style = MaterialTheme.typography.titleSmall, color = NkColors.TextPrimary)
        SelectChips(
            options = FuelTypes.all,
            selected = draft.fuelType,
            onSelect = { v -> update { it.copy(fuelType = v) } },
            labels = FuelTypes.all.associateWith { FuelTypes.label(it) }
        )
        Text("نوع گیربکس", style = MaterialTheme.typography.titleSmall, color = NkColors.TextPrimary)
        SelectChips(
            options = TransmissionTypes.all,
            selected = draft.transmissionType,
            onSelect = { v -> update { it.copy(transmissionType = v) } },
            labels = TransmissionTypes.all.associateWith { TransmissionTypes.label(it) }
        )
        NkTextField(
            value = draft.currentOdometer,
            onValueChange = { v -> update { it.copy(currentOdometer = PersianUtils.toEnglishDigits(v).filter { c -> c.isDigit() }.take(7)) } },
            label = "کارکرد فعلی (کیلومتر)",
            placeholder = "مثلاً ۸۵۰۰۰",
            keyboardType = KeyboardType.Number
        )
        NkTextField(
            value = draft.plate,
            onValueChange = { v -> update { it.copy(plate = v) } },
            label = "پلاک (اختیاری)",
            placeholder = "مثلاً ۱۲ ب ۳۴۵ ایران ۱۱"
        )
        NkTextField(
            value = draft.nickname,
            onValueChange = { v -> update { it.copy(nickname = v) } },
            label = "نام مستعار (اختیاری)",
            placeholder = "مثلاً ماشین خودم"
        )
    }
}

@Composable
private fun OwnershipStep(selected: String, update: ((com.m.netkhodro.core.database.OnboardingDraft) -> com.m.netkhodro.core.database.OnboardingDraft) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OwnershipStatuses.all.forEach { status ->
            ChoiceCard(
                text = OwnershipStatuses.label(status),
                selected = selected == status,
                onClick = { update { it.copy(ownershipStatus = status) } }
            )
        }
    }
}

@Composable
private fun UsageStep(selected: String, update: ((com.m.netkhodro.core.database.OnboardingDraft) -> com.m.netkhodro.core.database.OnboardingDraft) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        UsageLevels.all.forEach { level ->
            ChoiceCard(
                text = UsageLevels.label(level),
                selected = selected == level,
                onClick = { update { it.copy(usageLevel = level) } }
            )
        }
    }
}

@Composable
private fun HistoryStep(
    draft: com.m.netkhodro.core.database.OnboardingDraft,
    update: ((com.m.netkhodro.core.database.OnboardingDraft) -> com.m.netkhodro.core.database.OnboardingDraft) -> Unit
) {
    val whenOptions = listOf("کمتر از ۳ ماه", "۳ تا ۶ ماه", "بیش از ۶ ماه", "نامشخص")
    val genericOptions = listOf("اخیراً", "کمتر از ۶ ماه", "بیش از ۶ ماه", "نامشخص")
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("آخرین تعویض روغن", style = MaterialTheme.typography.titleSmall, color = NkColors.TextPrimary)
        SelectChips(
            options = whenOptions,
            selected = draft.lastOilChangeWhen,
            onSelect = { v -> update { it.copy(lastOilChangeWhen = if (v == "نامشخص") "" else v) } }
        )
        NkTextField(
            value = draft.lastOilChangeKm,
            onValueChange = { v -> update { it.copy(lastOilChangeKm = PersianUtils.toEnglishDigits(v).filter { c -> c.isDigit() }.take(7)) } },
            label = "کیلومتر آخرین تعویض روغن (اختیاری)",
            keyboardType = KeyboardType.Number
        )
        Text("آخرین تعویض فیلتر", style = MaterialTheme.typography.titleSmall, color = NkColors.TextPrimary)
        SelectChips(
            options = genericOptions,
            selected = draft.lastFilterChange,
            onSelect = { v -> update { it.copy(lastFilterChange = if (v == "نامشخص") "" else v) } }
        )
        Text("آخرین سرویس ترمز", style = MaterialTheme.typography.titleSmall, color = NkColors.TextPrimary)
        SelectChips(
            options = genericOptions,
            selected = draft.lastBrakeService,
            onSelect = { v -> update { it.copy(lastBrakeService = if (v == "نامشخص") "" else v) } }
        )
        Text("آخرین سرویس گیربکس", style = MaterialTheme.typography.titleSmall, color = NkColors.TextPrimary)
        SelectChips(
            options = genericOptions,
            selected = draft.lastGearboxService,
            onSelect = { v -> update { it.copy(lastGearboxService = if (v == "نامشخص") "" else v) } }
        )
        Text("آخرین بازدید فنی", style = MaterialTheme.typography.titleSmall, color = NkColors.TextPrimary)
        SelectChips(
            options = genericOptions,
            selected = draft.lastInspection,
            onSelect = { v -> update { it.copy(lastInspection = if (v == "نامشخص") "" else v) } }
        )
    }
}

@Composable
private fun GoalsStep(goals: Set<String>, onToggle: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OnboardingGoals.options.forEach { goal ->
            ChoiceCard(
                text = goal,
                selected = goal in goals,
                onClick = { onToggle(goal) }
            )
        }
    }
}

@Composable
private fun SummaryStep(draft: com.m.netkhodro.core.database.OnboardingDraft) {
    val rows = listOf(
        "نام مستعار" to draft.nickname.ifBlank { "${draft.brand} ${draft.model}".trim() },
        "نوع خودرو" to VehicleTypes.label(draft.vehicleType),
        "سازنده / برند / مدل" to listOf(draft.manufacturer, draft.brand, draft.model).filter { it.isNotBlank() }.joinToString(" / "),
        "تیپ" to draft.trim.ifBlank { "—" },
        "سال تولید" to draft.productionYear.ifBlank { "—" },
        "حجم موتور" to draft.engineDisplacement.ifBlank { "—" },
        "سوخت" to FuelTypes.label(draft.fuelType),
        "گیربکس" to TransmissionTypes.label(draft.transmissionType),
        "کارکرد فعلی" to if (draft.currentOdometer.isBlank()) "—" else PersianUtils.formatKm(PersianUtils.parseNumber(draft.currentOdometer) ?: 0),
        "پلاک" to draft.plate.ifBlank { "—" },
        "وضعیت مالکیت" to OwnershipStatuses.label(draft.ownershipStatus),
        "وضعیت استفاده" to UsageLevels.label(draft.usageLevel),
        "آخرین تعویض روغن" to draft.lastOilChangeWhen.ifBlank { "نامشخص" },
        "اهداف" to draft.goals.joinToString("، ").ifBlank { "—" }
    )
    NkCard(contentPadding = 16) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.forEach { (label, value) ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(label, style = MaterialTheme.typography.bodySmall, color = NkColors.TextSecondary)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        value,
                        style = MaterialTheme.typography.bodyMedium,
                        color = NkColors.TextPrimary,
                        fontWeight = FontWeight.Medium,
                        textAlign = androidx.compose.ui.text.style.TextAlign.End,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

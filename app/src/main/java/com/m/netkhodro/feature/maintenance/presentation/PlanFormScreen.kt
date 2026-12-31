package com.m.netkhodro.feature.maintenance.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.m.netkhodro.core.designsystem.components.*
import com.m.netkhodro.core.designsystem.theme.NkColors
import com.m.netkhodro.core.domain.model.MaintenanceCategories
import com.m.netkhodro.core.domain.model.PlanSources
import com.m.netkhodro.core.utils.JalaliDateUtils
import com.m.netkhodro.core.utils.PersianUtils
import com.m.netkhodro.feature.maintenance.data.MaintenanceRepository
import com.m.netkhodro.feature.maintenance.data.PlanInput
import com.m.netkhodro.feature.vehicles.data.ActiveVehicleProvider
import com.m.netkhodro.feature.vehicles.presentation.ChipRow
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PlanFormState(
    val vehicleId: String = "",
    val title: String = "",
    val category: String = "",
    val intervalKm: String = "",
    val intervalMonths: String = "",
    val lastDoneDateText: String = "",
    val lastDoneOdometer: String = "",
    val source: String = PlanSources.MANUAL,
    val isSafety: Boolean = false,
    val error: String? = null,
    val saving: Boolean = false,
    val saved: Boolean = false
)

@HiltViewModel
class PlanFormViewModel @Inject constructor(
    private val maintenanceRepository: MaintenanceRepository,
    private val activeVehicleProvider: ActiveVehicleProvider
) : ViewModel() {
    private val _state = MutableStateFlow(PlanFormState())
    val state: StateFlow<PlanFormState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val vehicle = activeVehicleProvider.observe().first()?.active
            if (vehicle != null) _state.update { it.copy(vehicleId = vehicle.id) }
        }
    }

    fun update(transform: (PlanFormState) -> PlanFormState) {
        _state.update { transform(it).copy(error = null) }
    }

    fun save() {
        val s = _state.value
        if (s.saving) return
        if (s.vehicleId.isBlank()) {
            _state.update { it.copy(error = "خودروی فعال پیدا نشد.") }
            return
        }
        if (s.title.isBlank() || s.category.isBlank()) {
            _state.update { it.copy(error = "عنوان و دسته‌بندی برنامه را وارد کنید.") }
            return
        }
        val km = PersianUtils.parseNumber(s.intervalKm)
        val months = PersianUtils.parseNumber(s.intervalMonths)?.toInt()
        if ((km == null || km <= 0) && (months == null || months <= 0)) {
            _state.update { it.copy(error = "حداقل یکی از دوره کیلومتری یا دوره زمانی را وارد کنید.") }
            return
        }
        val lastDate = if (s.lastDoneDateText.isBlank()) null else JalaliDateUtils.parseJalali(s.lastDoneDateText)
        if (s.lastDoneDateText.isNotBlank() && lastDate == null) {
            _state.update { it.copy(error = "تاریخ آخرین انجام معتبر نیست. نمونه: ۱۴۰۳/۰۵/۱۲") }
            return
        }
        val lastKm = PersianUtils.parseNumber(s.lastDoneOdometer)
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            try {
                maintenanceRepository.addPlan(
                    PlanInput(
                        vehicleId = s.vehicleId,
                        title = s.title,
                        category = s.category,
                        intervalKm = km?.takeIf { it > 0 },
                        intervalMonths = months?.takeIf { it > 0 },
                        lastDoneDate = lastDate?.let { JalaliDateUtils.toMillis(it) },
                        lastDoneOdometer = lastKm,
                        source = s.source,
                        isSafety = s.isSafety
                    )
                )
                _state.update { it.copy(saving = false, saved = true) }
            } catch (e: Exception) {
                _state.update { it.copy(saving = false, error = e.message ?: "ذخیره برنامه انجام نشد.") }
            }
        }
    }
}

@Composable
fun PlanFormScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    viewModel: PlanFormViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.saved) { if (state.saved) onSaved() }
    val categories = remember { (MaintenanceCategories.serviceCategories + "بازرسی فنی").distinct() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NkColors.Background)
            .statusBarsPadding()
    ) {
        NkTopBar(title = "افزودن برنامه نگهداری", onBack = onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            NkTextField(state.title, { v -> viewModel.update { it.copy(title = v) } }, "عنوان برنامه *", placeholder = "مثلاً تعویض روغن موتور")
            Text("دسته‌بندی *", style = MaterialTheme.typography.titleSmall, color = NkColors.TextPrimary)
            ChipRow(
                options = categories,
                selected = state.category,
                label = { it },
                onSelect = { v -> viewModel.update { it.copy(category = v) } }
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NkTextField(
                    value = state.intervalKm,
                    onValueChange = { v -> viewModel.update { it.copy(intervalKm = PersianUtils.toEnglishDigits(v).filter { c -> c.isDigit() }.take(7)) } },
                    label = "هر چند کیلومتر",
                    placeholder = "۵۰۰۰",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(1f)
                )
                NkTextField(
                    value = state.intervalMonths,
                    onValueChange = { v -> viewModel.update { it.copy(intervalMonths = PersianUtils.toEnglishDigits(v).filter { c -> c.isDigit() }.take(3)) } },
                    label = "هر چند ماه",
                    placeholder = "۶",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(1f)
                )
            }
            Text("آخرین انجام (اختیاری)", style = MaterialTheme.typography.titleSmall, color = NkColors.TextPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NkTextField(
                    value = state.lastDoneDateText,
                    onValueChange = { v -> viewModel.update { it.copy(lastDoneDateText = v) } },
                    label = "تاریخ (شمسی)",
                    placeholder = "۱۴۰۳/۰۵/۱۲",
                    modifier = Modifier.weight(1f)
                )
                NkTextField(
                    value = state.lastDoneOdometer,
                    onValueChange = { v -> viewModel.update { it.copy(lastDoneOdometer = PersianUtils.toEnglishDigits(v).filter { c -> c.isDigit() }.take(7)) } },
                    label = "کیلومتر",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(1f)
                )
            }
            Text("منبع توصیه سرویس", style = MaterialTheme.typography.titleSmall, color = NkColors.TextPrimary)
            ChipRow(
                options = PlanSources.all,
                selected = state.source,
                label = PlanSources::label,
                onSelect = { v -> viewModel.update { it.copy(source = v) } }
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { viewModel.update { it.copy(isSafety = !it.isSafety) } }
            ) {
                Checkbox(checked = state.isSafety, onCheckedChange = { checked -> viewModel.update { it.copy(isSafety = checked) } })
                Text("این سرویس مربوط به ایمنی رانندگی است", style = MaterialTheme.typography.bodyMedium, color = NkColors.TextPrimary)
            }
            InfoBanner(
                text = "اگر هم دوره زمانی و هم دوره کیلومتری تعیین شود، هرکدام زودتر فرا برسد مبنای هشدار خواهد بود.",
                status = NkStatus.INFO
            )
            if (state.error != null) InfoBanner(text = state.error!!, status = NkStatus.DANGER)
            PrimaryButton(text = "ذخیره برنامه", onClick = viewModel::save, loading = state.saving)
            Spacer(Modifier.height(20.dp))
        }
    }
}

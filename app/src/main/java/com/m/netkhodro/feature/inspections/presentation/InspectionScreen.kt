package com.m.netkhodro.feature.inspections.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FactCheck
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
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.m.netkhodro.core.database.InspectionEntity
import com.m.netkhodro.core.database.InspectionItemEntity
import com.m.netkhodro.core.designsystem.components.*
import com.m.netkhodro.core.designsystem.theme.NkColors
import com.m.netkhodro.core.domain.model.InspectionChecklist
import com.m.netkhodro.core.domain.model.InspectionStatuses
import com.m.netkhodro.core.utils.JalaliDateUtils
import com.m.netkhodro.core.utils.PersianUtils
import com.m.netkhodro.feature.inspections.data.InspectionItemInput
import com.m.netkhodro.feature.inspections.data.InspectionRepository
import com.m.netkhodro.feature.reports.data.VehicleAnalyticsRepository
import com.m.netkhodro.feature.vehicles.data.ActiveVehicleProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class InspectionUiState(
    val loading: Boolean = true,
    val vehicleId: String = "",
    val vehicleName: String = "",
    val currentOdometer: Long = 0,
    val history: List<Pair<InspectionEntity, List<InspectionItemEntity>>> = emptyList(),
    val error: String? = null,
    val message: String? = null,
    val saved: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class InspectionViewModel @Inject constructor(
    private val activeVehicleProvider: ActiveVehicleProvider,
    private val analyticsRepository: VehicleAnalyticsRepository,
    private val inspectionRepository: InspectionRepository
) : ViewModel() {
    private val _error = MutableStateFlow<String?>(null)
    private val _message = MutableStateFlow<String?>(null)
    private val _saved = MutableStateFlow(false)

    val uiState: StateFlow<InspectionUiState> = combine(
        activeVehicleProvider.observe(), _error, _message, _saved
    ) { selection, error, message, saved ->
        listOf(selection, error, message, saved)
    }.flatMapLatest { values ->
        val selection = values[0] as com.m.netkhodro.feature.vehicles.data.ActiveSelection?
        val error = values[1] as String?
        val message = values[2] as String?
        val saved = values[3] as Boolean
        val active = selection?.active
        if (active == null) {
            flowOf(InspectionUiState(loading = false, error = error, message = message, saved = saved))
        } else {
            analyticsRepository.observeSnapshot(active.id).map { snapshot ->
                if (snapshot == null) {
                    InspectionUiState(loading = false, error = error, message = message, saved = saved)
                } else {
                    val history = snapshot.inspections.sortedByDescending { it.date }.map { inspection ->
                        inspection to snapshot.inspectionItems.filter { it.inspectionId == inspection.id }
                    }
                    InspectionUiState(
                        loading = false,
                        vehicleId = snapshot.vehicle.id,
                        vehicleName = snapshot.vehicle.nickname,
                        currentOdometer = snapshot.vehicle.currentOdometer,
                        history = history,
                        error = error,
                        message = message,
                        saved = saved
                    )
                }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), InspectionUiState())

    fun save(odometerText: String, dateText: String, note: String, statuses: Map<String, String>) {
        val vehicleId = uiState.value.vehicleId
        if (vehicleId.isBlank()) {
            _error.value = "خودروی فعال پیدا نشد."
            return
        }
        val odometer = PersianUtils.parseNumber(odometerText)
        if (odometer == null || odometer < 0) {
            _error.value = "کیلومتر را به‌صورت عدد وارد کنید."
            return
        }
        val date = JalaliDateUtils.parseJalali(dateText)
        if (date == null) {
            _error.value = "تاریخ معتبر نیست. نمونه درست: ۱۴۰۳/۰۵/۱۲"
            return
        }
        viewModelScope.launch {
            try {
                val items = InspectionChecklist.defaultItems.map { name ->
                    InspectionItemInput(name, statuses[name] ?: InspectionStatuses.OK)
                }
                inspectionRepository.addInspection(vehicleId, JalaliDateUtils.toMillis(date), odometer, note, items)
                _error.value = null
                _message.value = "بازرسی ثبت شد."
                _saved.value = true
            } catch (e: Exception) {
                _error.value = e.message ?: "ثبت بازرسی انجام نشد."
            }
        }
    }

    fun delete(inspection: InspectionEntity) {
        viewModelScope.launch {
            inspectionRepository.deleteInspection(inspection)
            _message.value = "بازرسی حذف شد."
        }
    }

    fun clearError() { _error.value = null }
    fun consumeMessage() { _message.value = null }
}

@Composable
fun InspectionScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    viewModel: InspectionViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var odometer by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf(JalaliDateUtils.format(JalaliDateUtils.startOfTodayMillis())) }
    var note by remember { mutableStateOf("") }
    val statuses = remember { mutableStateMapOf<String, String>() }

    LaunchedEffect(state.currentOdometer) {
        if (odometer.isBlank() && state.currentOdometer > 0) odometer = state.currentOdometer.toString()
    }
    LaunchedEffect(state.message) {
        if (state.message != null) {
            kotlinx.coroutines.delay(2000)
            viewModel.consumeMessage()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NkColors.Background)
            .statusBarsPadding()
    ) {
        NkTopBar(title = "بازرسی فنی خودرو", onBack = onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            state.message?.let { InfoBanner(text = it, status = NkStatus.SUCCESS) }
            state.error?.let { InfoBanner(text = it, status = NkStatus.DANGER) }

            if (state.vehicleId.isBlank()) {
                EmptyState(title = "خودروی فعالی وجود ندارد", message = "ابتدا یک خودرو انتخاب کنید.", icon = androidx.compose.material.icons.Icons.Filled.FactCheck)
                return@Column
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NkTextField(
                    value = dateText,
                    onValueChange = { dateText = it },
                    label = "تاریخ بازرسی (شمسی)",
                    modifier = Modifier.weight(1f)
                )
                NkTextField(
                    value = odometer,
                    onValueChange = { odometer = PersianUtils.toEnglishDigits(it).filter { c -> c.isDigit() }.take(7) },
                    label = "کیلومتر",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(1f)
                )
            }

            Text("چک‌لیست بازرسی", style = MaterialTheme.typography.titleMedium, color = NkColors.TextPrimary)
            NkCard(contentPadding = 8) {
                Column {
                    InspectionChecklist.defaultItems.forEach { item ->
                        val current = statuses[item] ?: InspectionStatuses.OK
                        Column(Modifier.padding(vertical = 6.dp)) {
                            Text(item, style = MaterialTheme.typography.titleSmall, color = NkColors.TextPrimary)
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                InspectionStatuses.all.forEach { code ->
                                    val selected = current == code
                                    Surface(
                                        onClick = { statuses[item] = code },
                                        shape = RoundedCornerShape(50),
                                        color = if (selected) statusColor(code) else NkColors.SurfaceVariant
                                    ) {
                                        Text(
                                            InspectionStatuses.label(code),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (selected) Color.White else NkColors.TextSecondary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            NkTextField(note, { note = it }, "یادداشت بازرسی (اختیاری)")
            PrimaryButton(
                text = "ثبت بازرسی",
                onClick = {
                    viewModel.save(odometer, dateText, note, statuses.toMap())
                    if (state.vehicleId.isNotBlank()) {
                        statuses.clear()
                        note = ""
                    }
                }
            )

            Text("بازرسی‌های قبلی", style = MaterialTheme.typography.titleMedium, color = NkColors.TextPrimary)
            if (state.history.isEmpty()) {
                Text("هنوز بازرسی ثبت نشده است.", style = MaterialTheme.typography.bodyMedium, color = NkColors.TextSecondary)
            } else {
                state.history.forEach { (inspection, items) ->
                    NkCard(modifier = Modifier.padding(bottom = 8.dp), contentPadding = 12) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(JalaliDateUtils.formatLong(inspection.date), style = MaterialTheme.typography.titleSmall, color = NkColors.TextPrimary, fontWeight = FontWeight.Bold)
                                    Text(PersianUtils.formatKm(inspection.odometer), style = MaterialTheme.typography.bodySmall, color = NkColors.TextSecondary)
                                }
                                Text(
                                    "حذف",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NkColors.Danger,
                                    modifier = Modifier.clickable { viewModel.delete(inspection) }
                                )
                            }
                            val problematic = items.filter { it.status != InspectionStatuses.OK }
                            if (problematic.isEmpty()) {
                                Text("همه موارد سالم ثبت شده‌اند.", style = MaterialTheme.typography.bodySmall, color = NkColors.Success)
                            } else {
                                Spacer(Modifier.height(4.dp))
                                problematic.forEach { item ->
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                                        Text("${item.name}: ", style = MaterialTheme.typography.bodySmall, color = NkColors.TextPrimary)
                                        Text(
                                            InspectionStatuses.label(item.status),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = statusColor(item.status)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

private fun statusColor(code: String): Color = when (code) {
    InspectionStatuses.OK -> NkColors.Success
    InspectionStatuses.CHECK -> NkColors.Warning
    InspectionStatuses.REPAIR -> NkColors.Accent
    InspectionStatuses.CRITICAL -> NkColors.Danger
    else -> NkColors.TextSecondary
}

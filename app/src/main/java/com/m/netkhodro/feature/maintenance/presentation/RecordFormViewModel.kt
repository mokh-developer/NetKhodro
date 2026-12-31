package com.m.netkhodro.feature.maintenance.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m.netkhodro.core.domain.model.RecordTypes
import com.m.netkhodro.core.utils.JalaliDateUtils
import com.m.netkhodro.core.utils.PersianUtils
import com.m.netkhodro.feature.maintenance.data.MaintenanceRepository
import com.m.netkhodro.feature.maintenance.data.RecordInput
import com.m.netkhodro.feature.vehicles.data.ActiveVehicleProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RecordFormState(
    val recordId: String? = null,
    val recordType: String = RecordTypes.SERVICE,
    val vehicleId: String = "",
    val vehicleName: String = "",
    val title: String = "",
    val category: String = "",
    val dateText: String = "",
    val odometer: String = "",
    val description: String = "",
    val partsCost: String = "",
    val laborCost: String = "",
    val extraCost: String = "",
    val workshop: String = "",
    val technician: String = "",
    val note: String = "",
    val isIssue: Boolean = false,
    val isSafety: Boolean = false,
    val isResolved: Boolean = false,
    val invoiceUri: String? = null,
    val loading: Boolean = true,
    val saving: Boolean = false,
    val error: String? = null,
    val saved: Boolean = false
) {
    val totalCost: Long
        get() = (PersianUtils.parseNumber(partsCost) ?: 0) +
            (PersianUtils.parseNumber(laborCost) ?: 0) +
            (PersianUtils.parseNumber(extraCost) ?: 0)
}

@HiltViewModel
class RecordFormViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val maintenanceRepository: MaintenanceRepository,
    private val activeVehicleProvider: ActiveVehicleProvider
) : ViewModel() {

    private val recordId: String? = savedStateHandle.get<String>("recordId")?.takeIf { it.isNotBlank() }
    private val typeArg: String = savedStateHandle.get<String>("type")?.takeIf { it.isNotBlank() } ?: RecordTypes.SERVICE

    private val _state = MutableStateFlow(
        RecordFormState(
            recordId = recordId,
            recordType = typeArg,
            dateText = JalaliDateUtils.format(JalaliDateUtils.startOfTodayMillis())
        )
    )
    val state: StateFlow<RecordFormState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val selection = activeVehicleProvider.observe().first()
            val vehicle = selection?.active
            if (vehicle != null) {
                _state.update {
                    it.copy(
                        vehicleId = vehicle.id,
                        vehicleName = vehicle.nickname,
                        odometer = if (recordId == null) vehicle.currentOdometer.toString() else it.odometer
                    )
                }
            }
            if (recordId != null) {
                val record = maintenanceRepository.getRecord(recordId)
                if (record != null) {
                    _state.update {
                        it.copy(
                            recordType = record.recordType,
                            vehicleId = record.vehicleId,
                            title = record.title,
                            category = record.category,
                            dateText = JalaliDateUtils.format(record.date),
                            odometer = record.odometer.toString(),
                            description = record.description,
                            partsCost = record.partsCost.takeIf { c -> c > 0 }?.toString().orEmpty(),
                            laborCost = record.laborCost.takeIf { c -> c > 0 }?.toString().orEmpty(),
                            extraCost = record.extraCost.takeIf { c -> c > 0 }?.toString().orEmpty(),
                            workshop = record.workshop,
                            technician = record.technician,
                            note = record.note,
                            isIssue = record.isIssue,
                            isSafety = record.isSafety,
                            isResolved = record.isResolved,
                            invoiceUri = record.invoiceUri,
                            loading = false
                        )
                    }
                } else {
                    _state.update { it.copy(loading = false, error = "سابقه پیدا نشد.") }
                }
            } else {
                _state.update { it.copy(loading = false) }
            }
        }
    }

    fun update(transform: (RecordFormState) -> RecordFormState) {
        _state.update { transform(it).copy(error = null) }
    }

    fun save() {
        val s = _state.value
        if (s.saving) return
        if (s.vehicleId.isBlank()) {
            _state.update { it.copy(error = "خودروی فعال پیدا نشد.") }
            return
        }
        if (s.title.isBlank()) {
            _state.update { it.copy(error = "عنوان عملیات را وارد کنید.") }
            return
        }
        if (s.category.isBlank()) {
            _state.update { it.copy(error = "دسته‌بندی را انتخاب کنید.") }
            return
        }
        val date = JalaliDateUtils.parseJalali(s.dateText)
        if (date == null) {
            _state.update { it.copy(error = "تاریخ معتبر نیست. نمونه درست: ۱۴۰۳/۰۵/۱۲") }
            return
        }
        val odometer = PersianUtils.parseNumber(s.odometer)
        if (odometer == null || odometer < 0) {
            _state.update { it.copy(error = "کیلومتر را به‌صورت عدد وارد کنید.") }
            return
        }
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            try {
                val input = RecordInput(
                    vehicleId = s.vehicleId,
                    title = s.title,
                    category = s.category,
                    recordType = s.recordType,
                    date = JalaliDateUtils.toMillis(date),
                    odometer = odometer,
                    description = s.description,
                    partsCost = PersianUtils.parseNumber(s.partsCost) ?: 0,
                    laborCost = PersianUtils.parseNumber(s.laborCost) ?: 0,
                    extraCost = PersianUtils.parseNumber(s.extraCost) ?: 0,
                    workshop = s.workshop,
                    technician = s.technician,
                    invoiceUri = s.invoiceUri,
                    note = s.note,
                    isIssue = s.isIssue,
                    isResolved = s.isResolved,
                    isSafety = s.isSafety
                )
                if (recordId != null) {
                    val existing = maintenanceRepository.getRecord(recordId)
                    if (existing == null) throw IllegalStateException("سابقه پیدا نشد.")
                    maintenanceRepository.updateRecord(
                        existing.copy(
                            title = input.title.trim(),
                            category = input.category,
                            recordType = input.recordType,
                            date = input.date,
                            odometer = input.odometer,
                            description = input.description,
                            partsCost = input.partsCost,
                            laborCost = input.laborCost,
                            extraCost = input.extraCost,
                            workshop = input.workshop,
                            technician = input.technician,
                            invoiceUri = input.invoiceUri,
                            note = input.note,
                            isIssue = input.isIssue,
                            isResolved = if (input.isIssue) input.isResolved else true,
                            isSafety = input.isIssue && input.isSafety
                        )
                    )
                } else {
                    maintenanceRepository.addRecord(input)
                }
                _state.update { it.copy(saving = false, saved = true) }
            } catch (e: Exception) {
                _state.update { it.copy(saving = false, error = e.message ?: "ذخیره انجام نشد.") }
            }
        }
    }
}

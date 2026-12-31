package com.m.netkhodro.feature.components.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m.netkhodro.core.utils.JalaliDateUtils
import com.m.netkhodro.core.utils.PersianUtils
import com.m.netkhodro.feature.components.data.PartInput
import com.m.netkhodro.feature.components.data.PartRepository
import com.m.netkhodro.feature.vehicles.data.ActiveVehicleProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PartFormState(
    val vehicleId: String = "",
    val name: String = "",
    val brand: String = "",
    val model: String = "",
    val partNumber: String = "",
    val installDateText: String = "",
    val installOdometer: String = "",
    val expectedLifeKm: String = "",
    val expectedLifeMonths: String = "",
    val purchasePrice: String = "",
    val installCost: String = "",
    val note: String = "",
    val error: String? = null,
    val saving: Boolean = false,
    val saved: Boolean = false
)

@HiltViewModel
class PartFormViewModel @Inject constructor(
    private val partRepository: PartRepository,
    private val activeVehicleProvider: ActiveVehicleProvider
) : ViewModel() {
    private val _state = MutableStateFlow(
        PartFormState(installDateText = JalaliDateUtils.format(JalaliDateUtils.startOfTodayMillis()))
    )
    val state: StateFlow<PartFormState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val vehicle = activeVehicleProvider.observe().first()?.active
            if (vehicle != null) {
                _state.update { it.copy(vehicleId = vehicle.id, installOdometer = vehicle.currentOdometer.toString()) }
            }
        }
    }

    fun update(transform: (PartFormState) -> PartFormState) {
        _state.update { transform(it).copy(error = null) }
    }

    fun save() {
        val s = _state.value
        if (s.saving) return
        if (s.vehicleId.isBlank()) {
            _state.update { it.copy(error = "خودروی فعال پیدا نشد.") }
            return
        }
        if (s.name.isBlank()) {
            _state.update { it.copy(error = "نام قطعه را وارد کنید.") }
            return
        }
        val date = JalaliDateUtils.parseJalali(s.installDateText)
        if (date == null) {
            _state.update { it.copy(error = "تاریخ نصب معتبر نیست. نمونه درست: ۱۴۰۳/۰۵/۱۲") }
            return
        }
        val odometer = PersianUtils.parseNumber(s.installOdometer)
        if (odometer == null || odometer < 0) {
            _state.update { it.copy(error = "کیلومتر نصب را به‌صورت عدد وارد کنید.") }
            return
        }
        val lifeKm = PersianUtils.parseNumber(s.expectedLifeKm)
        val lifeMonths = PersianUtils.parseNumber(s.expectedLifeMonths)?.toInt()
        if (lifeKm == null && lifeMonths == null) {
            _state.update { it.copy(error = "حداقل یکی از موارد عمر مفید کیلومتری یا زمانی را وارد کنید.") }
            return
        }
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            try {
                partRepository.addPart(
                    PartInput(
                        vehicleId = s.vehicleId,
                        name = s.name,
                        brand = s.brand,
                        model = s.model,
                        partNumber = s.partNumber,
                        installDate = JalaliDateUtils.toMillis(date),
                        installOdometer = odometer,
                        expectedLifeKm = lifeKm?.takeIf { it > 0 },
                        expectedLifeMonths = lifeMonths?.takeIf { it > 0 },
                        purchasePrice = PersianUtils.parseNumber(s.purchasePrice) ?: 0,
                        installCost = PersianUtils.parseNumber(s.installCost) ?: 0,
                        note = s.note
                    )
                )
                _state.update { it.copy(saving = false, saved = true) }
            } catch (e: Exception) {
                _state.update { it.copy(saving = false, error = e.message ?: "ذخیره قطعه انجام نشد.") }
            }
        }
    }
}

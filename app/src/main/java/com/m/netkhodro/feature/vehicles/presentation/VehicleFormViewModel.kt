package com.m.netkhodro.feature.vehicles.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m.netkhodro.core.database.VehicleEntity
import com.m.netkhodro.core.datastore.UserPreferences
import com.m.netkhodro.core.utils.JalaliDateUtils
import com.m.netkhodro.core.utils.PersianUtils
import com.m.netkhodro.feature.authentication.data.AuthRepository
import com.m.netkhodro.feature.authentication.data.AuthSession
import com.m.netkhodro.feature.vehicles.data.VehicleInput
import com.m.netkhodro.feature.vehicles.data.VehicleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class VehicleFormState(
    val vehicleId: String? = null,
    val nickname: String = "",
    val vehicleType: String = "SEDAN",
    val manufacturer: String = "",
    val brand: String = "",
    val model: String = "",
    val trim: String = "",
    val productionYear: String = "",
    val engineDisplacement: String = "",
    val fuelType: String = "GASOLINE",
    val transmissionType: String = "MANUAL",
    val currentOdometer: String = "",
    val plate: String = "",
    val ownershipStatus: String = "",
    val usageLevel: String = "",
    val purchaseDate: String = "",
    val purchasePrice: String = "",
    val insuranceExpiry: String = "",
    val inspectionExpiry: String = "",
    val imageUri: String? = null,
    val loading: Boolean = true,
    val saving: Boolean = false,
    val error: String? = null,
    val saved: Boolean = false,
    val deleted: Boolean = false
)

@HiltViewModel
class VehicleFormViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val vehicleRepository: VehicleRepository,
    private val authRepository: AuthRepository,
    private val preferences: UserPreferences
) : ViewModel() {

    private val vehicleIdArg: String? = savedStateHandle.get<String>("vehicleId")?.takeIf { it.isNotBlank() }
    private var existing: VehicleEntity? = null

    private val _state = MutableStateFlow(VehicleFormState(vehicleId = vehicleIdArg, loading = vehicleIdArg != null))
    val state: StateFlow<VehicleFormState> = _state.asStateFlow()

    init {
        if (vehicleIdArg != null) {
            viewModelScope.launch {
                val vehicle = vehicleRepository.getVehicle(vehicleIdArg)
                existing = vehicle
                if (vehicle == null) {
                    _state.update { it.copy(loading = false, error = "خودرو پیدا نشد.") }
                } else {
                    _state.update {
                        VehicleFormState(
                            vehicleId = vehicle.id,
                            nickname = vehicle.nickname,
                            vehicleType = vehicle.vehicleType,
                            manufacturer = vehicle.manufacturer,
                            brand = vehicle.brand,
                            model = vehicle.model,
                            trim = vehicle.trim,
                            productionYear = vehicle.productionYear.takeIf { it > 0 }?.toString().orEmpty(),
                            engineDisplacement = vehicle.engineDisplacement.takeIf { it > 0 }?.toString().orEmpty(),
                            fuelType = vehicle.fuelType,
                            transmissionType = vehicle.transmissionType,
                            currentOdometer = vehicle.currentOdometer.takeIf { it > 0 }?.toString().orEmpty(),
                            plate = vehicle.plate,
                            ownershipStatus = vehicle.ownershipStatus,
                            usageLevel = vehicle.usageLevel,
                            purchaseDate = vehicle.purchaseDate?.let { JalaliDateUtils.format(it) } ?: "",
                            purchasePrice = vehicle.purchasePrice?.toString() ?: "",
                            insuranceExpiry = vehicle.insuranceExpiry?.let { JalaliDateUtils.format(it) } ?: "",
                            inspectionExpiry = vehicle.inspectionExpiry?.let { JalaliDateUtils.format(it) } ?: "",
                            imageUri = vehicle.imageUri,
                            loading = false
                        )
                    }
                }
            }
        }
    }

    fun update(transform: (VehicleFormState) -> VehicleFormState) {
        _state.update { transform(it).copy(error = null) }
    }

    fun save() {
        val s = _state.value
        if (s.saving) return
        if (s.brand.isBlank() || s.model.isBlank()) {
            _state.update { it.copy(error = "نام برند و مدل خودرو را وارد کنید.") }
            return
        }
        val purchaseDate = parseOptionalDate(s.purchaseDate)
        if (purchaseDate == INVALID_DATE) {
            _state.update { it.copy(error = "تاریخ خرید معتبر نیست. نمونه درست: ۱۴۰۲/۰۵/۱۲") }
            return
        }
        val insurance = parseOptionalDate(s.insuranceExpiry)
        if (insurance == INVALID_DATE) {
            _state.update { it.copy(error = "تاریخ بیمه‌نامه معتبر نیست. نمونه درست: ۱۴۰۳/۰۵/۱۲") }
            return
        }
        val inspection = parseOptionalDate(s.inspectionExpiry)
        if (inspection == INVALID_DATE) {
            _state.update { it.copy(error = "تاریخ معاینه فنی معتبر نیست. نمونه درست: ۱۴۰۳/۰۵/۱۲") }
            return
        }
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            try {
                val input = VehicleInput(
                    nickname = s.nickname.trim(),
                    vehicleType = s.vehicleType,
                    manufacturer = s.manufacturer.trim(),
                    brand = s.brand.trim(),
                    model = s.model.trim(),
                    trim = s.trim.trim(),
                    productionYear = (PersianUtils.parseNumber(s.productionYear) ?: 0).toInt(),
                    engineDisplacement = (PersianUtils.parseNumber(s.engineDisplacement) ?: 0).toInt(),
                    fuelType = s.fuelType,
                    transmissionType = s.transmissionType,
                    currentOdometer = PersianUtils.parseNumber(s.currentOdometer) ?: 0,
                    plate = s.plate.trim(),
                    ownershipStatus = s.ownershipStatus,
                    usageLevel = s.usageLevel,
                    purchaseDate = purchaseDate,
                    purchasePrice = PersianUtils.parseNumber(s.purchasePrice),
                    insuranceExpiry = insurance,
                    inspectionExpiry = inspection,
                    imageUri = s.imageUri
                )
                val current = existing
                if (current == null) {
                    val session = authRepository.session().first()
                    val userId = (session as? AuthSession.Authenticated)?.userId
                        ?: throw IllegalStateException("نشست کاربر پیدا نشد.")
                    val id = vehicleRepository.addVehicle(userId, input)
                    preferences.setActiveVehicle(id)
                } else {
                    vehicleRepository.updateVehicle(current, input)
                }
                _state.update { it.copy(saving = false, saved = true) }
            } catch (e: Exception) {
                _state.update { it.copy(saving = false, error = e.message ?: "ذخیره خودرو انجام نشد.") }
            }
        }
    }

    private fun parseOptionalDate(raw: String): Long? {
        if (raw.isBlank()) return null
        val date = JalaliDateUtils.parseJalali(raw) ?: return INVALID_DATE
        return JalaliDateUtils.toMillis(date)
    }

    companion object {
        private const val INVALID_DATE = -1L
    }
}

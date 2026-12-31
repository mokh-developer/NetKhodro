package com.m.netkhodro.feature.onboarding.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m.netkhodro.core.database.OnboardingDraft
import com.m.netkhodro.core.datastore.UserPreferences
import com.m.netkhodro.core.utils.JalaliDateUtils
import com.m.netkhodro.core.utils.PersianUtils
import com.m.netkhodro.feature.authentication.data.AuthRepository
import com.m.netkhodro.feature.vehicles.data.VehicleInput
import com.m.netkhodro.feature.vehicles.data.VehicleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.inject.Inject

data class OnboardingUiState(
    val step: Int = 0,
    val draft: OnboardingDraft = OnboardingDraft(),
    val error: String? = null,
    val saving: Boolean = false,
    val finished: Boolean = false
)

object OnboardingGoals {
    val options = listOf(
        "کنترل هزینه",
        "یادآوری سرویس",
        "جلوگیری از خرابی",
        "ثبت سوابق",
        "مدیریت چند خودرو",
        "بررسی وضعیت سلامت",
        "مدیریت اقتصادی خودرو"
    )
}

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val preferences: UserPreferences,
    private val vehicleRepository: VehicleRepository,
    private val authRepository: AuthRepository,
    private val json: Json
) : ViewModel() {

    private val _state = MutableStateFlow(OnboardingUiState())
    val state: StateFlow<OnboardingUiState> = _state.asStateFlow()

    val totalSteps = 8

    init {
        viewModelScope.launch {
            val saved = preferences.draft.first()
            if (!saved.isNullOrBlank()) {
                runCatching { json.decodeFromString<OnboardingDraft>(saved) }.onSuccess { draft ->
                    _state.update { it.copy(draft = draft) }
                }
            }
        }
    }

    fun updateDraft(transform: (OnboardingDraft) -> OnboardingDraft) {
        val newDraft = transform(_state.value.draft)
        _state.update { it.copy(draft = newDraft, error = null) }
        persistDraft(newDraft)
    }

    private fun persistDraft(draft: OnboardingDraft) {
        // Auto-save after every answer so the user never loses progress.
        viewModelScope.launch {
            runCatching { preferences.saveDraft(json.encodeToString(draft)) }
        }
    }

    fun toggleGoal(goal: String) {
        updateDraft { draft ->
            val goals = if (goal in draft.goals) draft.goals - goal else draft.goals + goal
            draft.copy(goals = goals)
        }
    }

    fun next() {
        val current = _state.value
        val error = validate(current.step, current.draft)
        if (error != null) {
            _state.update { it.copy(error = error) }
            return
        }
        if (current.step < totalSteps - 1) {
            _state.update { it.copy(step = it.step + 1, error = null) }
        }
    }

    fun back() {
        _state.update { it.copy(step = (it.step - 1).coerceAtLeast(0), error = null) }
    }

    private fun validate(step: Int, draft: OnboardingDraft): String? = when (step) {
        1 -> if (draft.vehicleType.isBlank()) "نوع خودرو را انتخاب کنید." else null
        2 -> when {
            draft.manufacturer.isBlank() -> "نام سازنده را وارد کنید."
            draft.brand.isBlank() -> "نام برند را وارد کنید."
            draft.model.isBlank() -> "مدل خودرو را وارد کنید."
            draft.engineDisplacement.isNotBlank() && PersianUtils.parseNumber(draft.engineDisplacement) == null -> "حجم موتور باید عدد باشد."
            draft.currentOdometer.isNotBlank() && PersianUtils.parseNumber(draft.currentOdometer) == null -> "کارکرد فعلی باید عدد باشد."
            draft.productionYear.isNotBlank() && (PersianUtils.parseNumber(draft.productionYear) ?: 0) !in 1300..1500 ->
                "سال تولید را بین ۱۳۰۰ تا ۱۵۰۰ (شمسی) وارد کنید."
            else -> null
        }
        3 -> if (draft.ownershipStatus.isBlank()) "وضعیت مالکیت را انتخاب کنید." else null
        4 -> if (draft.usageLevel.isBlank()) "وضعیت استفاده را انتخاب کنید." else null
        else -> null
    }

    fun finish() {
        if (_state.value.saving) return
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            try {
                val draft = _state.value.draft
                val session = authRepository.session().first()
                val userId = (session as? com.m.netkhodro.feature.authentication.data.AuthSession.Authenticated)?.userId
                    ?: throw IllegalStateException("نشست کاربر پیدا نشد. دوباره وارد شوید.")
                val odometer = PersianUtils.parseNumber(draft.currentOdometer) ?: 0
                val oilKm = PersianUtils.parseNumber(draft.lastOilChangeKm)
                val oilDate: Long? = when (draft.lastOilChangeWhen) {
                    "کمتر از ۳ ماه" -> JalaliDateUtils.toMillis(JalaliDateUtils.plusMonths(JalaliDateUtils.today(), -2))
                    "۳ تا ۶ ماه" -> JalaliDateUtils.toMillis(JalaliDateUtils.plusMonths(JalaliDateUtils.today(), -5))
                    "بیش از ۶ ماه" -> JalaliDateUtils.toMillis(JalaliDateUtils.plusMonths(JalaliDateUtils.today(), -9))
                    else -> null
                }
                val nickname = draft.nickname.ifBlank {
                    if (draft.brand.isNotBlank()) "${draft.brand} ${draft.model}".trim() else "خودروی من"
                }
                val id = vehicleRepository.addVehicle(
                    userId = userId,
                    input = VehicleInput(
                        nickname = nickname,
                        vehicleType = draft.vehicleType,
                        manufacturer = draft.manufacturer.trim(),
                        brand = draft.brand.trim(),
                        model = draft.model.trim(),
                        trim = draft.trim.trim(),
                        productionYear = (PersianUtils.parseNumber(draft.productionYear) ?: 0).toInt(),
                        engineDisplacement = (PersianUtils.parseNumber(draft.engineDisplacement) ?: 0).toInt(),
                        fuelType = draft.fuelType,
                        transmissionType = draft.transmissionType,
                        currentOdometer = odometer,
                        plate = draft.plate.trim(),
                        ownershipStatus = draft.ownershipStatus,
                        usageLevel = draft.usageLevel,
                        lastOilChangeKm = oilKm,
                        lastOilChangeDate = oilDate
                    )
                )
                preferences.setActiveVehicle(id)
                preferences.setOnboardingDone(true)
                preferences.saveDraft(null)
                _state.update { it.copy(saving = false, finished = true) }
            } catch (e: Exception) {
                _state.update { it.copy(saving = false, error = e.message ?: "ثبت خودرو انجام نشد.") }
            }
        }
    }
}

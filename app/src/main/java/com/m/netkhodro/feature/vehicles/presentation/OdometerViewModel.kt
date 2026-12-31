package com.m.netkhodro.feature.vehicles.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m.netkhodro.core.database.OdometerRecordEntity
import com.m.netkhodro.core.database.VehicleEntity
import com.m.netkhodro.core.domain.logic.OdometerAnalytics
import com.m.netkhodro.core.domain.logic.OdometerPrediction
import com.m.netkhodro.core.domain.logic.OdometerStats
import com.m.netkhodro.core.domain.model.OdometerSources
import com.m.netkhodro.core.utils.JalaliDateUtils
import com.m.netkhodro.core.utils.PersianUtils
import com.m.netkhodro.feature.reports.data.VehicleAnalyticsRepository
import com.m.netkhodro.feature.vehicles.data.ActiveVehicleProvider
import com.m.netkhodro.feature.vehicles.data.OdometerRepository
import com.m.netkhodro.feature.vehicles.data.OdometerResult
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

data class OdometerUiState(
    val loading: Boolean = true,
    val vehicle: VehicleEntity? = null,
    val records: List<OdometerRecordEntity> = emptyList(),
    val stats: OdometerStats? = null,
    val prediction: OdometerPrediction? = null,
    val message: String? = null,
    val error: String? = null,
    val forcePending: PendingOdometer? = null
)

data class PendingOdometer(val km: Long, val date: Long, val source: String, val note: String, val message: String)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class OdometerViewModel @Inject constructor(
    private val activeVehicleProvider: ActiveVehicleProvider,
    private val analyticsRepository: VehicleAnalyticsRepository,
    private val odometerRepository: OdometerRepository
) : ViewModel() {

    private val _message = MutableStateFlow<String?>(null)
    private val _error = MutableStateFlow<String?>(null)
    private val _forcePending = MutableStateFlow<PendingOdometer?>(null)

    val uiState: StateFlow<OdometerUiState> = combine(
        activeVehicleProvider.observe(),
        _message,
        _error,
        _forcePending
    ) { selection, message, error, force ->
        Triple(selection, message, error) to force
    }.flatMapLatest { (base, force) ->
        val (selection, message, error) = base
        val active = selection?.active
        if (active == null) {
            flowOf(OdometerUiState(loading = false, message = message, error = error, forcePending = force))
        } else {
            analyticsRepository.observeSnapshot(active.id).map { snapshot ->
                if (snapshot == null) {
                    OdometerUiState(loading = false, message = message, error = error, forcePending = force)
                } else {
                    val stats = OdometerAnalytics.analyze(snapshot.odometerRecords)
                    val target = snapshot.vehicle.currentOdometer + 10000
                    OdometerUiState(
                        loading = false,
                        vehicle = snapshot.vehicle,
                        records = snapshot.odometerRecords,
                        stats = stats,
                        prediction = OdometerAnalytics.predictDate(snapshot.odometerRecords, target),
                        message = message,
                        error = error,
                        forcePending = force
                    )
                }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), OdometerUiState())

    fun add(kmText: String, dateText: String, source: String, note: String) {
        val vehicle = uiState.value.vehicle
        if (vehicle == null) {
            _error.value = "خودروی فعال پیدا نشد."
            return
        }
        val km = PersianUtils.parseNumber(kmText)
        if (km == null || km <= 0) {
            _error.value = "کیلومتر را به‌صورت عدد بزرگ‌تر از صفر وارد کنید."
            return
        }
        val date = JalaliDateUtils.parseJalali(dateText)
        if (date == null) {
            _error.value = "تاریخ معتبر نیست. نمونه درست: ۱۴۰۳/۰۵/۱۲"
            return
        }
        val dateMillis = JalaliDateUtils.toMillis(date)
        viewModelScope.launch {
            when (val result = odometerRepository.addRecord(vehicle.id, km, dateMillis, source, note)) {
                is OdometerResult.Success -> {
                    _error.value = null
                    _message.value = "کیلومتر ${PersianUtils.formatKm(km)} ثبت شد."
                }
                is OdometerResult.Error -> {
                    if (result.canForce) {
                        _forcePending.value = PendingOdometer(km, dateMillis, source, note, result.message)
                    } else {
                        _error.value = result.message
                    }
                }
            }
        }
    }

    fun confirmForce() {
        val pending = _forcePending.value ?: return
        val vehicle = uiState.value.vehicle ?: return
        _forcePending.value = null
        viewModelScope.launch {
            val result = odometerRepository.addRecord(vehicle.id, pending.km, pending.date, pending.source, pending.note, force = true)
            when (result) {
                is OdometerResult.Success -> {
                    _error.value = null
                    _message.value = "کیلومتر ${PersianUtils.formatKm(result.km)} ثبت شد."
                }
                is OdometerResult.Error -> _error.value = result.message
            }
        }
    }

    fun dismissForce() {
        _forcePending.value = null
        _error.value = null
    }

    fun correct(record: OdometerRecordEntity, newKmText: String) {
        val newKm = PersianUtils.parseNumber(newKmText)
        if (newKm == null || newKm <= 0) {
            _error.value = "کیلومتر اصلاح‌شده باید عدد مثبت باشد."
            return
        }
        viewModelScope.launch {
            odometerRepository.correctRecord(record.copy(value = newKm))
            _error.value = null
            _message.value = "ثبت کیلومتر اصلاح شد."
        }
    }

    fun delete(record: OdometerRecordEntity) {
        viewModelScope.launch {
            odometerRepository.deleteRecord(record)
            _message.value = "ثبت کیلومتر حذف شد."
        }
    }

    fun consumeMessage() {
        _message.value = null
    }

    fun clearError() {
        _error.value = null
    }

    fun sourceLabel(code: String): String = OdometerSources.label(code)
}

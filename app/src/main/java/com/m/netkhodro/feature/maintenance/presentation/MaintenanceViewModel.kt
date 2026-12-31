package com.m.netkhodro.feature.maintenance.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m.netkhodro.core.database.MaintenancePlanEntity
import com.m.netkhodro.core.database.MaintenanceRecordEntity
import com.m.netkhodro.core.database.OdometerRecordEntity
import com.m.netkhodro.core.database.PartEntity
import com.m.netkhodro.core.datastore.UserPreferences
import com.m.netkhodro.core.utils.JalaliDateUtils
import com.m.netkhodro.feature.maintenance.data.MaintenanceRepository
import com.m.netkhodro.feature.reports.data.VehicleAnalysis
import com.m.netkhodro.feature.reports.data.VehicleAnalyticsRepository
import com.m.netkhodro.feature.reports.data.VehicleAnalyzer
import com.m.netkhodro.feature.reports.data.VehicleSnapshot
import com.m.netkhodro.feature.vehicles.data.ActiveVehicleProvider
import com.m.netkhodro.feature.vehicles.data.OdometerRepository
import com.m.netkhodro.feature.components.data.PartRepository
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

data class MaintenanceUiState(
    val loading: Boolean = true,
    val snapshot: VehicleSnapshot? = null,
    val analysis: VehicleAnalysis? = null,
    val message: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MaintenanceViewModel @Inject constructor(
    private val activeVehicleProvider: ActiveVehicleProvider,
    private val analyticsRepository: VehicleAnalyticsRepository,
    private val preferences: UserPreferences,
    private val maintenanceRepository: MaintenanceRepository,
    private val partRepository: PartRepository,
    private val odometerRepository: OdometerRepository
) : ViewModel() {

    private val _message = MutableStateFlow<String?>(null)

    val uiState: StateFlow<MaintenanceUiState> = combine(
        activeVehicleProvider.observe(),
        preferences.reminderDaysBefore,
        preferences.reminderKmBefore,
        _message
    ) { selection, days, km, message ->
        Triple(selection, days to km, message)
    }.flatMapLatest { (selection, warn, message) ->
        val active = selection?.active
        if (active == null) {
            flowOf(MaintenanceUiState(loading = false, message = message))
        } else {
            analyticsRepository.observeSnapshot(active.id).map { snapshot ->
                if (snapshot == null) MaintenanceUiState(loading = false, message = message)
                else MaintenanceUiState(
                    loading = false,
                    snapshot = snapshot,
                    analysis = VehicleAnalyzer.analyze(snapshot, warn.first.toInt(), warn.second),
                    message = message
                )
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MaintenanceUiState())

    fun completePlan(planId: String, odometer: Long, cost: Long, workshop: String) {
        val plan = uiState.value.snapshot?.plans?.firstOrNull { it.id == planId } ?: return
        viewModelScope.launch {
            try {
                maintenanceRepository.completePlan(plan, JalaliDateUtils.startOfTodayMillis(), odometer, cost, workshop)
                _message.value = "سرویس «${plan.title}» ثبت شد. آفرین!"
                kotlinx.coroutines.delay(2500)
                _message.value = null
            } catch (e: Exception) {
                _message.value = e.message ?: "ثبت انجام سرویس ناموفق بود."
            }
        }
    }

    fun togglePlan(plan: MaintenancePlanEntity, enabled: Boolean) {
        viewModelScope.launch { maintenanceRepository.updatePlan(plan.copy(isEnabled = enabled)) }
    }

    fun deletePlan(plan: MaintenancePlanEntity) {
        viewModelScope.launch {
            maintenanceRepository.deletePlan(plan)
            _message.value = "برنامه حذف شد."
        }
    }

    fun deleteRecord(record: MaintenanceRecordEntity) {
        viewModelScope.launch {
            maintenanceRepository.deleteRecord(record)
            _message.value = "سابقه حذف شد."
        }
    }

    fun deletePart(part: PartEntity) {
        viewModelScope.launch {
            partRepository.deletePart(part)
            _message.value = "قطعه حذف شد."
        }
    }

    fun deleteOdometer(record: OdometerRecordEntity) {
        viewModelScope.launch {
            odometerRepository.deleteRecord(record)
            _message.value = "ثبت کیلومتر حذف شد."
        }
    }

    fun clearMessage() {
        _message.value = null
    }
}

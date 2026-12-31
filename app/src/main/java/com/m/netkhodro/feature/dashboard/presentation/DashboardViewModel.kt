package com.m.netkhodro.feature.dashboard.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m.netkhodro.core.datastore.UserPreferences
import com.m.netkhodro.core.domain.logic.*
import com.m.netkhodro.feature.authentication.data.AuthRepository
import com.m.netkhodro.feature.authentication.data.AuthSession
import com.m.netkhodro.feature.reports.data.VehicleAnalysis
import com.m.netkhodro.feature.reports.data.VehicleAnalyticsRepository
import com.m.netkhodro.feature.reports.data.VehicleAnalyzer
import com.m.netkhodro.feature.reports.data.VehicleSnapshot
import com.m.netkhodro.feature.vehicles.data.VehicleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class DashboardUiState(
    val loading: Boolean = true,
    val hasVehicles: Boolean = false,
    val greetingName: String = "",
    val snapshot: VehicleSnapshot? = null,
    val analysis: VehicleAnalysis? = null,
    val topInsight: AssistantInsight? = null,
    val gamification: GamificationSummary? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val preferences: UserPreferences,
    private val vehicleRepository: VehicleRepository,
    private val analyticsRepository: VehicleAnalyticsRepository,
    private val assistantUseCase: AssistantUseCase
) : ViewModel() {

    private data class Selection(
        val userId: String,
        val name: String,
        val active: com.m.netkhodro.core.database.VehicleEntity?,
        val vehicles: List<com.m.netkhodro.core.database.VehicleEntity>,
        val warnDays: Int,
        val warnKm: Long
    )

    val uiState: StateFlow<DashboardUiState> = authRepository.session().flatMapLatest { session ->
        val userId = (session as? AuthSession.Authenticated)?.userId.orEmpty()
        val name = (session as? AuthSession.Authenticated)?.name.orEmpty()
        if (userId.isBlank()) {
            flowOf(DashboardUiState(loading = false))
        } else {
            combine(
                preferences.activeVehicleId,
                vehicleRepository.observeActiveVehicles(userId),
                preferences.reminderDaysBefore,
                preferences.reminderKmBefore
            ) { activeId, vehicles, days, km ->
                val active = vehicles.firstOrNull { it.id == activeId } ?: vehicles.firstOrNull()
                Selection(userId, name, active, vehicles, days.toInt(), km)
            }.flatMapLatest { selection ->
                val active = selection.active
                if (active == null) {
                    flowOf(DashboardUiState(loading = false, hasVehicles = false, greetingName = selection.name))
                } else {
                    analyticsRepository.observeSnapshot(active.id).map { snapshot ->
                        if (snapshot == null) {
                            DashboardUiState(loading = false, hasVehicles = true, greetingName = selection.name)
                        } else {
                            val analysis = VehicleAnalyzer.analyze(snapshot, selection.warnDays, selection.warnKm)
                            val suppressed = assistantUseCase.suppressedIds()
                            val insight = assistantUseCase.evaluate(snapshot, analysis, suppressed).firstOrNull()
                            val overdueCount = analysis.serviceDues.count { it.status == DueStatus.OVERDUE }
                            val gamification = GamificationEngine.evaluate(
                                GamificationInput(
                                    vehicles = selection.vehicles,
                                    records = snapshot.records,
                                    expenses = snapshot.expenses,
                                    odometerRecords = snapshot.odometerRecords,
                                    inspections = snapshot.inspections,
                                    overdueServiceCount = overdueCount
                                )
                            )
                            DashboardUiState(
                                loading = false,
                                hasVehicles = true,
                                greetingName = selection.name,
                                snapshot = snapshot,
                                analysis = analysis,
                                topInsight = insight,
                                gamification = gamification
                            )
                        }
                    }
                }
            }
        }
    }.onEach { state ->
        state.topInsight?.let { insight ->
            runCatching { assistantUseCase.markShown(insight.id) }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardUiState())
}

package com.m.netkhodro.feature.vehicles.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m.netkhodro.core.database.VehicleEntity
import com.m.netkhodro.core.datastore.UserPreferences
import com.m.netkhodro.feature.authentication.data.AuthRepository
import com.m.netkhodro.feature.authentication.data.AuthSession
import com.m.netkhodro.feature.vehicles.data.VehicleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MainUiState(
    val userId: String = "",
    val vehicles: List<VehicleEntity> = emptyList(),
    val activeVehicle: VehicleEntity? = null,
    val activeVehicleId: String? = null,
    val loading: Boolean = true
)

/**
 * Shared vehicle selection state: current user, all vehicles and the active vehicle.
 * All screens and calculations are filtered by the active vehicle id.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MainViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val preferences: UserPreferences,
    private val vehicleRepository: VehicleRepository,
    @dagger.hilt.android.qualifiers.ApplicationContext private val context: android.content.Context
) : ViewModel() {

    val uiState: StateFlow<MainUiState> = authRepository.session().flatMapLatest { session ->
        val userId = (session as? AuthSession.Authenticated)?.userId.orEmpty()
        if (userId.isBlank()) {
            flowOf(MainUiState(loading = false))
        } else {
            combine(preferences.activeVehicleId, vehicleRepository.observeActiveVehicles(userId)) { activeId, vehicles ->
                val active = vehicles.firstOrNull { it.id == activeId } ?: vehicles.firstOrNull()
                MainUiState(
                    userId = userId,
                    vehicles = vehicles,
                    activeVehicle = active,
                    activeVehicleId = active?.id,
                    loading = false
                )
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MainUiState())

    fun selectVehicle(vehicleId: String) {
        viewModelScope.launch {
            preferences.setActiveVehicle(vehicleId)
        }
    }

    suspend fun ensureActiveVehicleSelected() {
        val state = uiState.value
        if (state.activeVehicleId != null && state.activeVehicleId != preferences.activeVehicleId.first()) {
            preferences.setActiveVehicle(state.activeVehicleId)
        }
    }
}

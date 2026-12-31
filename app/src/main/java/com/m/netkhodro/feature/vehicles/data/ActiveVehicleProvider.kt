package com.m.netkhodro.feature.vehicles.data

import com.m.netkhodro.core.database.VehicleEntity
import com.m.netkhodro.core.datastore.UserPreferences
import com.m.netkhodro.feature.authentication.data.AuthRepository
import com.m.netkhodro.feature.authentication.data.AuthSession
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject
import javax.inject.Singleton

data class ActiveSelection(
    val userId: String,
    val name: String,
    val active: VehicleEntity?,
    val vehicles: List<VehicleEntity>
)

/** Single source for the currently selected vehicle and the user id. */
@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class ActiveVehicleProvider @Inject constructor(
    private val authRepository: AuthRepository,
    private val preferences: UserPreferences,
    private val vehicleRepository: VehicleRepository
) {
    fun observe(): Flow<ActiveSelection?> = authRepository.session().flatMapLatest { session ->
        val userId = (session as? AuthSession.Authenticated)?.userId.orEmpty()
        if (userId.isBlank()) {
            flowOf(null)
        } else {
            val name = (session as AuthSession.Authenticated).name
            combine(preferences.activeVehicleId, vehicleRepository.observeActiveVehicles(userId)) { activeId, vehicles ->
                val active = vehicles.firstOrNull { it.id == activeId } ?: vehicles.firstOrNull()
                ActiveSelection(userId, name, active, vehicles)
            }
        }
    }
}

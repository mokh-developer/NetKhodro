package com.m.netkhodro.core.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m.netkhodro.core.datastore.UserPreferences
import com.m.netkhodro.feature.authentication.data.AuthRepository
import com.m.netkhodro.feature.authentication.data.AuthSession
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AppStartState(
    val loading: Boolean = true,
    val loggedIn: Boolean = false,
    val onboardingDone: Boolean = false
)

data class SessionInfo(
    val userId: String = "",
    val mobile: String = "",
    val name: String = "",
    val loggedIn: Boolean = false
)

@HiltViewModel
class AppViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    preferences: UserPreferences
) : ViewModel() {

    private val _appState = MutableStateFlow(AppStartState())
    val appState: StateFlow<AppStartState> = _appState.asStateFlow()

    private val _session = MutableStateFlow(SessionInfo())
    val session: StateFlow<SessionInfo> = _session.asStateFlow()

    init {
        viewModelScope.launch {
            combine(authRepository.session(), preferences.onboardingDone, preferences.displayName, preferences.mobile) { session, onboardingDone, name, mobile ->
                Triple(session, onboardingDone, Pair(name, mobile))
            }.collect { (session, onboardingDone, profile) ->
                val loggedIn = session is AuthSession.Authenticated
                _appState.update { AppStartState(loading = false, loggedIn = loggedIn, onboardingDone = onboardingDone) }
                if (session is AuthSession.Authenticated) {
                    _session.update {
                        SessionInfo(
                            userId = session.userId,
                            mobile = profile.second ?: session.mobile,
                            name = profile.first ?: session.name,
                            loggedIn = true
                        )
                    }
                } else {
                    _session.update { SessionInfo(loggedIn = false) }
                }
            }
        }
    }

    fun refresh() {
        // StateFlows from DataStore update automatically; this is a no-op hook for future use.
    }
}

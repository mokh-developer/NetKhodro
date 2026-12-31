package com.m.netkhodro.feature.assistant.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.m.netkhodro.core.datastore.UserPreferences
import com.m.netkhodro.core.designsystem.character.CharacterMood
import com.m.netkhodro.core.designsystem.character.NatiCharacter
import com.m.netkhodro.core.designsystem.components.*
import com.m.netkhodro.core.designsystem.theme.NkColors
import com.m.netkhodro.core.domain.logic.AssistantInsight
import com.m.netkhodro.core.domain.logic.AssistantUseCase
import com.m.netkhodro.core.navigation.Routes
import com.m.netkhodro.feature.reports.data.VehicleAnalyticsRepository
import com.m.netkhodro.feature.reports.data.VehicleAnalyzer
import com.m.netkhodro.feature.vehicles.data.ActiveVehicleProvider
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AssistantUiState(
    val loading: Boolean = true,
    val hasVehicle: Boolean = false,
    val vehicleName: String = "",
    val enabled: Boolean = true,
    val insights: List<AssistantInsight> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AssistantViewModel @Inject constructor(
    provider: ActiveVehicleProvider,
    private val analyticsRepository: VehicleAnalyticsRepository,
    private val assistantUseCase: AssistantUseCase,
    preferences: UserPreferences
) : ViewModel() {

    private val dismissed = MutableStateFlow<Set<String>>(emptySet())

    val uiState: StateFlow<AssistantUiState> = combine(
        provider.observe(),
        dismissed,
        preferences.assistantEnabled
    ) { selection, dismissedIds, enabled ->
        Triple(selection, dismissedIds, enabled)
    }.flatMapLatest { (selection, dismissedIds, enabled) ->
        val active = selection?.active
        if (active == null) {
            flowOf(AssistantUiState(loading = false, enabled = enabled))
        } else {
            analyticsRepository.observeSnapshot(active.id).map { snapshot ->
                if (snapshot == null) {
                    AssistantUiState(loading = false, enabled = enabled, vehicleName = active.nickname)
                } else {
                    val analysis = VehicleAnalyzer.analyze(snapshot)
                    val insights = if (enabled) {
                        assistantUseCase.evaluate(snapshot, analysis, dismissedIds)
                    } else emptyList()
                    AssistantUiState(
                        loading = false,
                        hasVehicle = true,
                        vehicleName = active.nickname,
                        enabled = enabled,
                        insights = insights
                    )
                }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AssistantUiState())

    fun dismiss(insight: AssistantInsight) {
        dismissed.update { it + insight.id }
        viewModelScope.launch {
            assistantUseCase.markShown(insight.id)
        }
    }
}

@Composable
fun AssistantScreen(
    onBack: () -> Unit,
    onNavigate: (String) -> Unit,
    viewModel: AssistantViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NkColors.Background)
            .statusBarsPadding()
    ) {
        NkTopBar(title = "گفتگو با نتی", onBack = onBack)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            NkCard(contentPadding = 14) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NatiCharacter(
                        mood = state.insights.firstOrNull()?.mood ?: CharacterMood.HAPPY,
                        size = 76
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "سلام! من نتی هستم، دستیار مراقبت از خودروی تو.",
                            style = MaterialTheme.typography.titleSmall,
                            color = NkColors.TextPrimary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            if (state.hasVehicle) {
                                "این‌ها نکته‌هایی است که از اطلاعات «${state.vehicleName}» پیدا کرده‌ام."
                            } else {
                                "برای شروع، خودروی خود را ثبت کن تا نکته‌های مفید بگویم."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = NkColors.TextSecondary
                        )
                    }
                }
            }

            if (state.loading) {
                LoadingBox()
            } else if (!state.hasVehicle) {
                EmptyState(
                    title = "خودرویی برای بررسی نیست",
                    message = "بعد از افزودن خودرو، نتی بر اساس سرویس‌ها، هزینه‌ها و بازرسی‌های تو نکته می‌گوید.",
                    icon = Icons.Filled.AutoAwesome,
                    actionText = "افزودن خودرو",
                    onAction = { onNavigate(Routes.vehicleForm()) }
                )
            } else if (!state.enabled) {
                InfoBanner(
                    text = "دستیار در تنظیمات خاموش شده است. برای دیدن نکته‌ها آن را روشن کنید.",
                    status = NkStatus.WARNING
                )
                SecondaryButton(text = "رفتن به تنظیمات", onClick = { onNavigate(Routes.SETTINGS) })
            } else if (state.insights.isEmpty()) {
                NkCard(contentPadding = 14) {
                    Text(
                        "فعلاً نکته جدیدی ندارم. هرچه اطلاعات بیشتری ثبت کنی، راهنمایی‌ام دقیق‌تر می‌شود.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = NkColors.TextSecondary
                    )
                }
            } else {
                state.insights.forEach { insight ->
                    NkCard(contentPadding = 14) {
                        Column {
                            Row(verticalAlignment = Alignment.Top) {
                                NatiCharacter(mood = insight.mood, size = 46)
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    insight.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = NkColors.TextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                if (insight.actionRoute != null) {
                                    SecondaryButton(
                                        text = insight.actionLabel ?: "مشاهده",
                                        onClick = { onNavigate(insight.actionRoute) },
                                        modifier = Modifier.width(130.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                }
                                SecondaryButton(
                                    text = "متوجه شدم",
                                    onClick = { viewModel.dismiss(insight) },
                                    modifier = Modifier.width(110.dp)
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

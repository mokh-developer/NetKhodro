package com.m.netkhodro.feature.achievements.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.m.netkhodro.core.designsystem.components.*
import com.m.netkhodro.core.designsystem.theme.NkColors
import com.m.netkhodro.core.domain.logic.DueStatus
import com.m.netkhodro.core.domain.logic.GamificationEngine
import com.m.netkhodro.core.domain.logic.GamificationInput
import com.m.netkhodro.core.domain.logic.GamificationSummary
import com.m.netkhodro.core.utils.PersianUtils
import com.m.netkhodro.feature.reports.data.VehicleAnalyticsRepository
import com.m.netkhodro.feature.reports.data.VehicleAnalyzer
import com.m.netkhodro.feature.vehicles.data.ActiveVehicleProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class GamificationUiState(
    val loading: Boolean = true,
    val vehicleName: String = "",
    val summary: GamificationSummary? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class GamificationViewModel @Inject constructor(
    provider: ActiveVehicleProvider,
    private val analyticsRepository: VehicleAnalyticsRepository
) : ViewModel() {

    val uiState: StateFlow<GamificationUiState> = provider.observe().flatMapLatest { selection ->
        val active = selection?.active
        if (active == null) {
            flowOf(GamificationUiState(loading = false))
        } else {
            analyticsRepository.observeSnapshot(active.id).map { snapshot ->
                if (snapshot == null) {
                    GamificationUiState(loading = false)
                } else {
                    val analysis = VehicleAnalyzer.analyze(snapshot)
                    val overdue = analysis.serviceDues.count { it.status == DueStatus.OVERDUE }
                    val summary = GamificationEngine.evaluate(
                        GamificationInput(
                            vehicles = selection.vehicles,
                            records = snapshot.records,
                            expenses = snapshot.expenses,
                            odometerRecords = snapshot.odometerRecords,
                            inspections = snapshot.inspections,
                            overdueServiceCount = overdue
                        )
                    )
                    GamificationUiState(loading = false, vehicleName = active.nickname, summary = summary)
                }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), GamificationUiState())
}

@Composable
fun AchievementsScreen(
    onBack: () -> Unit,
    viewModel: GamificationViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NkColors.Background)
            .statusBarsPadding()
    ) {
        NkTopBar(title = "دستاوردها و امتیازها", onBack = onBack)
        val summary = state.summary
        if (state.loading) {
            LoadingBox()
        } else if (summary == null) {
            EmptyState(
                title = "هنوز امتیازی محاسبه نشده",
                message = "بعد از افزودن خودرو، امتیاز مراقبت، نشان‌ها و مأموریت‌های ماهانه این‌جا نمایش داده می‌شود.",
                icon = Icons.Filled.EmojiEvents
            )
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                NkCard(background = NkColors.Secondary, contentPadding = 16) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = NkColors.Accent, modifier = Modifier.size(30.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "امتیاز مراقبت: ${PersianUtils.toPersianDigits(summary.points)}",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "سطح: ${summary.levelTitle} • ${state.vehicleName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NkColors.SecondaryLight
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                            Column {
                                Text("زنجیره ثبت", style = MaterialTheme.typography.labelSmall, color = NkColors.SecondaryLight)
                                Text(
                                    "${PersianUtils.toPersianDigits(summary.streakDays)} روز",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = NkColors.Accent,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column {
                                Text("مجموع ثبت‌ها", style = MaterialTheme.typography.labelSmall, color = NkColors.SecondaryLight)
                                Text(
                                    PersianUtils.toPersianDigits(summary.totalRecords),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = NkColors.Accent,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "امتیازها فقط برای ثبت صادقانه فعالیت‌ها هستند تا پرونده خودرو کامل‌تر شود.",
                            style = MaterialTheme.typography.bodySmall,
                            color = NkColors.SecondaryLight
                        )
                    }
                }

                SectionHeader(title = "نشان‌ها")
                summary.badges.forEach { badge ->
                    NkCard(contentPadding = 14) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    badge.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = NkColors.TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                StatusChip(
                                    text = if (badge.unlocked) "باز شد" else "${PersianUtils.toPersianDigits(badge.progress)} از ${PersianUtils.toPersianDigits(badge.target)}",
                                    status = if (badge.unlocked) NkStatus.SUCCESS else NkStatus.NEUTRAL
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(badge.description, style = MaterialTheme.typography.bodySmall, color = NkColors.TextSecondary)
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { badge.progress.toFloat() / badge.target.coerceAtLeast(1).toFloat() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = if (badge.unlocked) NkColors.Success else NkColors.Primary,
                                trackColor = NkColors.SurfaceVariant
                            )
                        }
                    }
                }

                SectionHeader(title = "مأموریت‌های این ماه")
                summary.missions.forEach { mission ->
                    NkCard(contentPadding = 14) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    mission.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = NkColors.TextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                StatusChip(
                                    text = if (mission.done) "انجام شد" else "${PersianUtils.toPersianDigits(mission.progress)} از ${PersianUtils.toPersianDigits(mission.target)}",
                                    status = if (mission.done) NkStatus.SUCCESS else NkStatus.INFO
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { mission.progress.toFloat() / mission.target.coerceAtLeast(1).toFloat() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = if (mission.done) NkColors.Success else NkColors.Info,
                                trackColor = NkColors.SurfaceVariant
                            )
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

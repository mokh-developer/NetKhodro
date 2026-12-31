package com.m.netkhodro.feature.reminders.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.m.netkhodro.core.datastore.UserPreferences
import com.m.netkhodro.core.designsystem.components.*
import com.m.netkhodro.core.designsystem.theme.NkColors
import com.m.netkhodro.core.domain.logic.DueStatus
import com.m.netkhodro.feature.reports.data.VehicleAnalyticsRepository
import com.m.netkhodro.feature.reports.data.VehicleAnalyzer
import com.m.netkhodro.feature.vehicles.data.ActiveVehicleProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.util.concurrent.TimeUnit
import javax.inject.Inject

data class CalendarItem(
    val key: String,
    val date: Long,
    val title: String,
    val subtitle: String,
    val overdue: Boolean,
    val type: String
)

data class CalendarUiState(
    val loading: Boolean = true,
    val hasVehicle: Boolean = false,
    val items: List<CalendarItem> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CalendarViewModel @Inject constructor(
    private val activeVehicleProvider: ActiveVehicleProvider,
    private val analyticsRepository: VehicleAnalyticsRepository,
    private val preferences: UserPreferences
) : ViewModel() {
    val uiState: StateFlow<CalendarUiState> = combine(
        activeVehicleProvider.observe(),
        preferences.reminderDaysBefore,
        preferences.reminderKmBefore
    ) { selection, days, km -> Triple(selection, days, km) }
        .flatMapLatest { (selection, days, km) ->
            val active = selection?.active
            if (active == null) {
                flowOf(CalendarUiState(loading = false))
            } else {
                analyticsRepository.observeSnapshot(active.id).map { snapshot ->
                    if (snapshot == null) CalendarUiState(loading = false, hasVehicle = true)
                    else {
                        val analysis = VehicleAnalyzer.analyze(snapshot, days.toInt(), km)
                        val items = mutableListOf<CalendarItem>()
                        val today = System.currentTimeMillis()
                        analysis.serviceDues.forEach { due ->
                            due.nextDueDate?.let { date ->
                                items += CalendarItem(
                                    key = "due_${due.planId}",
                                    date = date,
                                    title = due.title,
                                    subtitle = if (due.status == DueStatus.OVERDUE) "سرویس عقب‌افتاده" else "سرویس دوره‌ای",
                                    overdue = date < today,
                                    type = "SERVICE"
                                )
                            }
                        }
                        analysis.partDues.forEach { partDue ->
                            partDue.nextReplaceDate?.let { date ->
                                items += CalendarItem(
                                    key = "part_${partDue.part.id}",
                                    date = date,
                                    title = "تعویض ${partDue.part.name}",
                                    subtitle = "موعد تعویض قطعه",
                                    overdue = date < today,
                                    type = "PART"
                                )
                            }
                        }
                        snapshot.vehicle.insuranceExpiry?.let { date ->
                            items += CalendarItem(
                                key = "insurance_${snapshot.vehicle.id}",
                                date = date,
                                title = "پایان بیمه‌نامه",
                                subtitle = "تمدید بیمه",
                                overdue = date < today,
                                type = "INSURANCE"
                            )
                        }
                        snapshot.vehicle.inspectionExpiry?.let { date ->
                            items += CalendarItem(
                                key = "inspection_${snapshot.vehicle.id}",
                                date = date,
                                title = "پایان معاینه فنی",
                                subtitle = "تمدید معاینه فنی",
                                overdue = date < today,
                                type = "INSPECTION"
                            )
                        }
                        CalendarUiState(
                            loading = false,
                            hasVehicle = true,
                            items = items.sortedBy { it.date }
                        )
                    }
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CalendarUiState())
}

@Composable
fun CalendarScreen(
    onBack: () -> Unit,
    viewModel: CalendarViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val overdue = state.items.filter { it.overdue }
    val upcoming = state.items.filter { !it.overdue }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NkColors.Background)
            .statusBarsPadding()
    ) {
        NkTopBar(title = "تقویم نگهداری", onBack = onBack)
        if (state.loading) {
            LoadingBox()
        } else if (!state.hasVehicle) {
            EmptyState(title = "خودروی فعالی وجود ندارد", message = "ابتدا یک خودرو اضافه کنید.", icon = androidx.compose.material.icons.Icons.Filled.CalendarMonth)
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (state.items.isEmpty()) {
                    NkCard(contentPadding = 14) {
                        Text(
                            "رویداد زمان‌بندی‌شده‌ای وجود ندارد. برای سرویس‌ها دوره تعیین کنید یا تاریخ بیمه و معاینه فنی را در مشخصات خودرو وارد کنید.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = NkColors.TextSecondary
                        )
                    }
                }
                if (overdue.isNotEmpty()) {
                    Text("عقب‌افتاده", style = MaterialTheme.typography.titleMedium, color = NkColors.Danger, fontWeight = FontWeight.Bold)
                    overdue.forEach { CalendarCard(it) }
                }
                if (upcoming.isNotEmpty()) {
                    Text("پیشِ رو", style = MaterialTheme.typography.titleMedium, color = NkColors.Primary, fontWeight = FontWeight.Bold)
                    upcoming.forEach { CalendarCard(it) }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun CalendarCard(item: CalendarItem) {
    NkCard(contentPadding = 12) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(item.title, style = MaterialTheme.typography.titleSmall, color = NkColors.TextPrimary, fontWeight = FontWeight.Bold)
                Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = NkColors.TextSecondary)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    com.m.netkhodro.core.utils.JalaliDateUtils.format(item.date),
                    style = MaterialTheme.typography.titleSmall,
                    color = NkColors.TextPrimary
                )
                StatusChip(
                    if (item.overdue) "عقب‌افتاده" else "پیشِ رو",
                    if (item.overdue) NkStatus.DANGER else NkStatus.INFO
                )
            }
        }
    }
}

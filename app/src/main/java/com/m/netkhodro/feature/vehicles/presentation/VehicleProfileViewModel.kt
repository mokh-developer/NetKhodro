package com.m.netkhodro.feature.vehicles.presentation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m.netkhodro.core.datastore.UserPreferences
import com.m.netkhodro.core.domain.model.OdometerSources
import com.m.netkhodro.core.domain.model.RecordTypes
import com.m.netkhodro.feature.reports.data.VehicleAnalysis
import com.m.netkhodro.feature.reports.data.VehicleAnalyticsRepository
import com.m.netkhodro.feature.reports.data.VehicleAnalyzer
import com.m.netkhodro.feature.reports.data.VehicleSnapshot
import com.m.netkhodro.feature.vehicles.data.VehicleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TimelineEvent(
    val id: String,
    val type: String, // PURCHASE, SERVICE, REPAIR, EXPENSE, PART, INSPECTION, ODOMETER, ISSUE
    val title: String,
    val subtitle: String,
    val date: Long,
    val amount: Long? = null
)

data class VehicleProfileUiState(
    val loading: Boolean = true,
    val snapshot: VehicleSnapshot? = null,
    val analysis: VehicleAnalysis? = null,
    val timelineEvents: List<TimelineEvent> = emptyList(),
    val message: String? = null,
    val deleted: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class VehicleProfileViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val analyticsRepository: VehicleAnalyticsRepository,
    private val vehicleRepository: VehicleRepository,
    private val preferences: UserPreferences
) : ViewModel() {

    val vehicleId: String = savedStateHandle.get<String>("vehicleId").orEmpty()

    private val _message = MutableStateFlow<String?>(null)
    private val _deleted = MutableStateFlow(false)

    val state: StateFlow<VehicleProfileUiState> =
        if (vehicleId.isBlank()) {
            MutableStateFlow(VehicleProfileUiState(loading = false)).asStateFlow()
        } else {
            combine(
                analyticsRepository.observeSnapshot(vehicleId),
                preferences.reminderDaysBefore,
                preferences.reminderKmBefore,
                _message,
                _deleted
            ) { snapshot, days, km, message, deleted ->
                if (snapshot == null) {
                    VehicleProfileUiState(loading = false, message = message, deleted = deleted)
                } else {
                    val analysis = VehicleAnalyzer.analyze(snapshot, days.toInt(), km)
                    VehicleProfileUiState(
                        loading = false,
                        snapshot = snapshot,
                        analysis = analysis,
                        timelineEvents = buildTimeline(snapshot),
                        message = message,
                        deleted = deleted
                    )
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), VehicleProfileUiState(loading = true))
        }

    private fun buildTimeline(snapshot: VehicleSnapshot): List<TimelineEvent> {
        val events = mutableListOf<TimelineEvent>()
        val vehicle = snapshot.vehicle
        vehicle.purchaseDate?.let { date ->
            events += TimelineEvent(
                id = "purchase_${vehicle.id}",
                type = "PURCHASE",
                title = "خرید خودرو",
                subtitle = "شروع مالکیت ${vehicle.nickname}",
                date = date,
                amount = vehicle.purchasePrice
            )
        }
        snapshot.records.forEach { r ->
            events += TimelineEvent(
                id = r.id,
                type = if (r.isIssue) "ISSUE" else if (r.recordType == RecordTypes.REPAIR) "REPAIR" else "SERVICE",
                title = r.title,
                subtitle = buildString {
                    append(r.category)
                    if (r.workshop.isNotBlank()) append(" • ${r.workshop}")
                    if (r.isIssue) append(if (r.isResolved) " • حل‌شده" else " • حل‌نشده")
                },
                date = r.date,
                amount = r.totalCost.takeIf { it > 0 }
            )
        }
        snapshot.expenses.forEach { e ->
            events += TimelineEvent(
                id = e.id,
                type = "EXPENSE",
                title = e.title,
                subtitle = com.m.netkhodro.core.domain.model.ExpenseCategories.label(e.category),
                date = e.date,
                amount = e.amount
            )
        }
        snapshot.parts.forEach { p ->
            events += TimelineEvent(
                id = p.id,
                type = "PART",
                title = "نصب قطعه: ${p.name}",
                subtitle = listOf(p.brand, p.partNumber).filter { it.isNotBlank() }.joinToString(" • "),
                date = p.installDate,
                amount = (p.purchasePrice + p.installCost).takeIf { it > 0 }
            )
        }
        snapshot.inspections.forEach { i ->
            events += TimelineEvent(
                id = i.id,
                type = "INSPECTION",
                title = "بازرسی فنی",
                subtitle = i.note.ifBlank { "چک‌لیست بازرسی" },
                date = i.date
            )
        }
        snapshot.odometerRecords.forEach { o ->
            events += TimelineEvent(
                id = o.id,
                type = "ODOMETER",
                title = "ثبت کیلومتر: ${com.m.netkhodro.core.utils.PersianUtils.formatKm(o.value)}",
                subtitle = OdometerSources.label(o.source),
                date = o.date
            )
        }
        return events.sortedByDescending { it.date }
    }

    fun rename(nickname: String) {
        val vehicle = state.value.snapshot?.vehicle ?: return
        if (nickname.isBlank()) {
            _message.value = "نام مستعار نمی‌تواند خالی باشد."
            return
        }
        viewModelScope.launch {
            vehicleRepository.renameVehicle(vehicle, nickname)
            _message.value = "نام مستعار تغییر کرد."
        }
    }

    fun archive(archived: Boolean) {
        val vehicle = state.value.snapshot?.vehicle ?: return
        viewModelScope.launch {
            vehicleRepository.setArchived(vehicle, archived)
            _message.value = if (archived) "خودرو آرشیو شد." else "خودرو از آرشیو خارج شد."
            if (archived) {
                preferences.setActiveVehicle(null)
                _deleted.value = true
            }
        }
    }

    fun delete() {
        val vehicle = state.value.snapshot?.vehicle ?: return
        viewModelScope.launch {
            vehicleRepository.deleteVehicle(vehicle)
            preferences.setActiveVehicle(null)
            _deleted.value = true
        }
    }

    fun clearMessage() {
        _message.value = null
    }
}

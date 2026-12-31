package com.m.netkhodro.feature.expenses.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.m.netkhodro.core.database.ExpenseEntity
import com.m.netkhodro.core.designsystem.components.*
import com.m.netkhodro.core.designsystem.theme.NkColors
import com.m.netkhodro.core.domain.logic.CostAnalytics
import com.m.netkhodro.core.domain.model.ExpenseCategories
import com.m.netkhodro.core.navigation.Routes
import com.m.netkhodro.core.utils.JalaliDateUtils
import com.m.netkhodro.core.utils.PersianUtils
import com.m.netkhodro.feature.vehicles.data.ActiveVehicleProvider
import com.m.netkhodro.feature.vehicles.presentation.MainViewModel
import com.m.netkhodro.feature.vehicles.presentation.VehicleHeader
import com.m.netkhodro.feature.vehicles.presentation.VehicleSelectorSheet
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

data class ExpenseMonth(
    val key: String,
    val label: String,
    val total: Long,
    val items: List<ExpenseEntity>
)

data class ExpensesUiState(
    val loading: Boolean = true,
    val hasVehicle: Boolean = false,
    val vehicleName: String = "",
    val expenses: List<ExpenseEntity> = emptyList(),
    val months: List<ExpenseMonth> = emptyList(),
    val currentMonthTotal: Long = 0,
    val currentYearTotal: Long = 0,
    val total: Long = 0,
    val message: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ExpensesViewModel @Inject constructor(
    provider: ActiveVehicleProvider,
    private val expenseRepository: com.m.netkhodro.feature.expenses.data.ExpenseRepository
) : ViewModel() {

    private val _message = MutableStateFlow<String?>(null)
    val uiState: StateFlow<ExpensesUiState> = provider.observe().flatMapLatest { selection ->
        val active = selection?.active
        if (active == null) {
            flowOf(ExpensesUiState(loading = false))
        } else {
            expenseRepository.observeExpenses(active.id).map { list ->
                buildState(active.id, active.nickname, list)
            }
        }
    }.combine(_message) { state, message ->
        state.copy(message = message)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ExpensesUiState())

    private fun buildState(vehicleId: String, vehicleName: String, list: List<ExpenseEntity>): ExpensesUiState {
        val items = CostAnalytics.itemsFrom(list, emptyList())
        val summary = CostAnalytics.summarize(items, 0L)
        val months = list
            .sortedByDescending { it.date }
            .groupBy { expense ->
                val d = JalaliDateUtils.fromMillis(expense.date)
                "${d.year}-${d.month}"
            }
            .map { (key, values) ->
                val first = JalaliDateUtils.fromMillis(values.first().date)
                ExpenseMonth(
                    key = key,
                    label = "${JalaliDateUtils.monthName(first.month)} ${PersianUtils.toPersianDigits(first.year)}",
                    total = values.sumOf { it.amount },
                    items = values
                )
            }
        return ExpensesUiState(
            loading = false,
            hasVehicle = true,
            vehicleName = vehicleName,
            expenses = list,
            months = months,
            currentMonthTotal = summary.currentMonth,
            currentYearTotal = summary.currentYear,
            total = summary.total
        )
    }

    fun deleteExpense(expense: ExpenseEntity) {
        viewModelScope.launch {
            expenseRepository.deleteExpense(expense)
            _message.value = "هزینه «${expense.title}» حذف شد."
        }
    }

    fun clearMessage() {
        _message.value = null
    }
}

@Composable
fun ExpensesScreen(
    onNavigate: (String) -> Unit,
    viewModel: ExpensesViewModel = hiltViewModel(),
    mainViewModel: MainViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val mainState by mainViewModel.uiState.collectAsStateWithLifecycle()
    var showSelector by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<ExpenseEntity?>(null) }

    LaunchedEffect(state.message) {
        if (state.message != null) {
            kotlinx.coroutines.delay(2500)
            viewModel.clearMessage()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NkColors.Background)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Text("هزینه‌ها", style = MaterialTheme.typography.headlineSmall, color = NkColors.TextPrimary)
        Spacer(Modifier.height(8.dp))
        VehicleHeader(state = mainState, onClick = { showSelector = true })
        Spacer(Modifier.height(12.dp))

        state.message?.let {
            InfoBanner(text = it, status = NkStatus.SUCCESS)
            Spacer(Modifier.height(8.dp))
        }

        if (state.loading) {
            LoadingBox()
        } else if (!state.hasVehicle) {
            EmptyState(
                title = "هنوز خودرویی ثبت نشده",
                message = "برای ثبت هزینه‌ها اول خودروی خود را اضافه کنید.",
                icon = Icons.Filled.Payments,
                actionText = "افزودن خودرو",
                onAction = { onNavigate(Routes.vehicleForm()) }
            )
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard(
                    title = "هزینه این ماه",
                    value = PersianUtils.formatTomanShort(state.currentMonthTotal),
                    modifier = Modifier.weight(1f)
                )
                MetricCard(
                    title = "هزینه امسال",
                    value = PersianUtils.formatTomanShort(state.currentYearTotal),
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(10.dp))
            PrimaryButton(
                text = "ثبت هزینه جدید",
                onClick = { onNavigate(Routes.expenseForm()) }
            )
            Spacer(Modifier.height(12.dp))

            if (state.expenses.isEmpty()) {
                EmptyState(
                    title = "هنوز هزینه‌ای ثبت نشده",
                    message = "سوخت، بیمه، کارواش و هر هزینه دیگر خودرو را ثبت کنید تا گزارش‌ها کامل شود.",
                    icon = Icons.Filled.Payments,
                    actionText = "ثبت اولین هزینه",
                    onAction = { onNavigate(Routes.expenseForm()) }
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    state.months.forEach { month ->
                        item(key = "header_${month.key}") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(month.label, style = MaterialTheme.typography.titleMedium, color = NkColors.TextPrimary)
                                Text(
                                    PersianUtils.formatTomanShort(month.total),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = NkColors.Primary
                                )
                            }
                        }
                        items(month.items, key = { it.id }) { expense ->
                            NkCard(
                                modifier = Modifier.padding(bottom = 8.dp),
                                contentPadding = 12,
                                onClick = { onNavigate(Routes.expenseForm(expense.id)) }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            expense.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = NkColors.TextPrimary,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            listOfNotNull(
                                                ExpenseCategories.label(expense.category),
                                                JalaliDateUtils.format(expense.date),
                                                expense.odometer?.takeIf { it > 0 }?.let { PersianUtils.formatKm(it) }
                                            ).joinToString(" • "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = NkColors.TextSecondary
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            PersianUtils.formatToman(expense.amount),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = NkColors.Primary
                                        )
                                        IconButton(onClick = { pendingDelete = expense }) {
                                            Icon(
                                                Icons.Filled.Delete,
                                                contentDescription = "حذف هزینه",
                                                tint = NkColors.Danger
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSelector) {
        VehicleSelectorSheet(
            state = mainState,
            onDismiss = { showSelector = false },
            onSelect = { vehicle ->
                mainViewModel.selectVehicle(vehicle.id)
                showSelector = false
            },
            onAddVehicle = {
                showSelector = false
                onNavigate(Routes.vehicleForm())
            },
            onManage = { vehicle ->
                showSelector = false
                onNavigate(Routes.vehicleProfile(vehicle.id))
            }
        )
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("حذف هزینه") },
            text = { Text("آیا هزینه «${target.title}» حذف شود؟ این کار قابل بازگشت نیست.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteExpense(target)
                    pendingDelete = null
                }) { Text("حذف", color = NkColors.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("انصراف") }
            }
        )
    }
}

package com.m.netkhodro.feature.expenses.presentation

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.m.netkhodro.core.database.ExpenseEntity
import com.m.netkhodro.core.designsystem.components.*
import com.m.netkhodro.core.designsystem.theme.NkColors
import com.m.netkhodro.core.domain.model.ExpenseCategories
import com.m.netkhodro.core.domain.model.PaymentMethods
import com.m.netkhodro.core.utils.JalaliDateUtils
import com.m.netkhodro.core.utils.PersianUtils
import com.m.netkhodro.feature.expenses.data.ExpenseInput
import com.m.netkhodro.feature.expenses.data.ExpenseRepository
import com.m.netkhodro.feature.vehicles.data.ActiveVehicleProvider
import com.m.netkhodro.feature.vehicles.presentation.ChipRow
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ExpenseFormState(
    val expenseId: String? = null,
    val title: String = "",
    val amount: String = "",
    val dateText: String = ""
)

@HiltViewModel
class ExpenseFormViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val expenseRepository: ExpenseRepository,
    private val activeVehicleProvider: ActiveVehicleProvider
) : ViewModel() {

    private val expenseIdArg: String? = savedStateHandle.get<String>("expenseId")?.takeIf { it.isNotBlank() }
    private var existing: ExpenseEntity? = null

    private val _state = MutableStateFlow(
        ExpenseFormState(
            expenseId = expenseIdArg,
            dateText = JalaliDateUtils.format(JalaliDateUtils.startOfTodayMillis())
        )
    )
    val state: StateFlow<ExpenseFormState> = _state.asStateFlow()

    private val _form = MutableStateFlow(
        ExpenseInputState(
            category = ExpenseCategories.FUEL,
            paymentMethod = ""
        )
    )
    val form: StateFlow<ExpenseInputState> = _form.asStateFlow()

    private val _saving = MutableStateFlow(false)
    val saving: StateFlow<Boolean> = _saving.asStateFlow()

    private val _loading = MutableStateFlow(expenseIdArg != null)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _saved = MutableStateFlow(false)
    val saved: StateFlow<Boolean> = _saved.asStateFlow()

    init {
        if (expenseIdArg != null) {
            viewModelScope.launch {
                val expense = expenseRepository.observeExpense(expenseIdArg).first()
                existing = expense
                _loading.value = false
                if (expense == null) {
                    _error.value = "هزینه پیدا نشد."
                } else {
                    _state.update {
                        it.copy(
                            title = expense.title,
                            amount = expense.amount.toString(),
                            dateText = JalaliDateUtils.format(expense.date)
                        )
                    }
                    _form.update {
                        ExpenseInputState(
                            category = expense.category,
                            odometer = expense.odometer?.toString().orEmpty(),
                            description = expense.description,
                            seller = expense.seller,
                            workshop = expense.workshop,
                            paymentMethod = expense.paymentMethod,
                            invoiceUri = expense.invoiceUri
                        )
                    }
                }
            }
        }
    }

    fun update(transform: (ExpenseFormState) -> ExpenseFormState) {
        _state.update { transform(it) }
        _error.value = null
    }

    fun updateForm(transform: (ExpenseInputState) -> ExpenseInputState) {
        _form.update { transform(it) }
        _error.value = null
    }

    fun save() {
        if (_saving.value) return
        val s = _state.value
        val f = _form.value
        if (s.title.isBlank()) {
            _error.value = "عنوان هزینه را وارد کنید."
            return
        }
        val amount = PersianUtils.parseNumber(s.amount)
        if (amount == null || amount <= 0) {
            _error.value = "مبلغ هزینه را به تومان و بزرگ‌تر از صفر وارد کنید."
            return
        }
        val date = JalaliDateUtils.parseJalali(s.dateText)
        if (date == null) {
            _error.value = "تاریخ معتبر نیست. نمونه درست: ۱۴۰۵/۰۳/۱۲"
            return
        }
        val odometer = if (f.odometer.isBlank()) null else PersianUtils.parseNumber(f.odometer)
        if (f.odometer.isNotBlank() && odometer == null) {
            _error.value = "کارکرد خودرو باید عدد باشد."
            return
        }
        _saving.value = true
        _error.value = null
        viewModelScope.launch {
            try {
                val dateMillis = JalaliDateUtils.toMillis(date)
                val current = existing
                if (current == null) {
                    val selection = activeVehicleProvider.observe().first()
                    val vehicle = selection?.active
                    if (vehicle == null) {
                        _error.value = "هنوز خودرویی ثبت نشده است. اول خودروی خود را اضافه کنید."
                        _saving.value = false
                        return@launch
                    }
                    expenseRepository.addExpense(
                        ExpenseInput(
                            vehicleId = vehicle.id,
                            title = s.title.trim(),
                            amount = amount,
                            date = dateMillis,
                            category = f.category,
                            odometer = odometer,
                            description = f.description.trim(),
                            seller = f.seller.trim(),
                            workshop = f.workshop.trim(),
                            invoiceUri = f.invoiceUri,
                            paymentMethod = f.paymentMethod
                        )
                    )
                } else {
                    expenseRepository.updateExpense(
                        current.copy(
                            title = s.title.trim(),
                            amount = amount,
                            date = dateMillis,
                            category = f.category,
                            odometer = odometer,
                            description = f.description.trim(),
                            seller = f.seller.trim(),
                            workshop = f.workshop.trim(),
                            invoiceUri = f.invoiceUri,
                            paymentMethod = f.paymentMethod
                        )
                    )
                }
                _saving.value = false
                _saved.value = true
            } catch (e: Exception) {
                _saving.value = false
                _error.value = e.message ?: "ذخیره هزینه انجام نشد."
            }
        }
    }
}

data class ExpenseInputState(
    val category: String,
    val odometer: String = "",
    val description: String = "",
    val seller: String = "",
    val workshop: String = "",
    val paymentMethod: String = "",
    val invoiceUri: String? = null
)

@Composable
fun ExpenseFormScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    viewModel: ExpenseFormViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val form by viewModel.form.collectAsStateWithLifecycle()
    val saving by viewModel.saving.collectAsStateWithLifecycle()
    val loading by viewModel.loading.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val saved by viewModel.saved.collectAsStateWithLifecycle()

    LaunchedEffect(saved) {
        if (saved) onSaved()
    }

    val invoicePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            viewModel.updateForm { it.copy(invoiceUri = uri.toString()) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NkColors.Background)
            .statusBarsPadding()
    ) {
        NkTopBar(
            title = if (state.expenseId == null) "ثبت هزینه" else "ویرایش هزینه",
            onBack = onBack
        )
        if (loading) {
            LoadingBox()
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                NkTextField(
                    value = state.title,
                    onValueChange = { v -> viewModel.update { it.copy(title = v) } },
                    label = "عنوان هزینه *",
                    placeholder = "مثلاً بنزین، بیمه شخص ثالث"
                )
                NkTextField(
                    value = state.amount,
                    onValueChange = { v ->
                        viewModel.update { it.copy(amount = PersianUtils.toEnglishDigits(v).filter { c -> c.isDigit() }) }
                    },
                    label = "مبلغ (تومان) *",
                    keyboardType = KeyboardType.Number,
                    suffix = "تومان"
                )
                NkTextField(
                    value = state.dateText,
                    onValueChange = { v -> viewModel.update { it.copy(dateText = v) } },
                    label = "تاریخ (شمسی) *",
                    placeholder = "۱۴۰۵/۰۳/۱۲"
                )

                Text("دسته‌بندی", style = MaterialTheme.typography.titleSmall, color = NkColors.TextPrimary)
                ChipRow(
                    options = ExpenseCategories.all,
                    selected = form.category,
                    label = ExpenseCategories::label
                ) { v -> viewModel.updateForm { it.copy(category = v) } }

                Text("روش پرداخت (اختیاری)", style = MaterialTheme.typography.titleSmall, color = NkColors.TextPrimary)
                ChipRow(
                    options = PaymentMethods.all,
                    selected = form.paymentMethod,
                    label = PaymentMethods::label
                ) { v ->
                    viewModel.updateForm { it.copy(paymentMethod = if (it.paymentMethod == v) "" else v) }
                }

                NkTextField(
                    value = form.odometer,
                    onValueChange = { v ->
                        viewModel.updateForm { it.copy(odometer = PersianUtils.toEnglishDigits(v).filter { c -> c.isDigit() }.take(7)) }
                    },
                    label = "کارکرد خودرو در این تاریخ (کیلومتر، اختیاری)",
                    keyboardType = KeyboardType.Number
                )
                NkTextField(
                    value = form.seller,
                    onValueChange = { v -> viewModel.updateForm { it.copy(seller = v) } },
                    label = "فروشنده یا ارائه‌دهنده (اختیاری)"
                )
                NkTextField(
                    value = form.workshop,
                    onValueChange = { v -> viewModel.updateForm { it.copy(workshop = v) } },
                    label = "تعمیرگاه یا مرکز (اختیاری)"
                )
                NkTextField(
                    value = form.description,
                    onValueChange = { v -> viewModel.updateForm { it.copy(description = v) } },
                    label = "توضیح (اختیاری)",
                    singleLine = false
                )

                Text("تصویر فاکتور رسید (اختیاری)", style = MaterialTheme.typography.titleSmall, color = NkColors.TextPrimary)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SecondaryButton(
                        text = if (form.invoiceUri == null) "انتخاب تصویر فاکتور" else "تغییر تصویر فاکتور",
                        onClick = {
                            invoicePicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                    if (form.invoiceUri != null) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "حذف",
                            style = MaterialTheme.typography.labelLarge,
                            color = NkColors.Danger,
                            modifier = Modifier
                                .clickable { viewModel.updateForm { it.copy(invoiceUri = null) } }
                                .padding(8.dp)
                        )
                    }
                }
                if (form.odometer.isNotBlank()) {
                    InfoBanner(
                        text = "اگر کارکرد واردشده بیشتر از کارکرد فعلی خودرو باشد، کارکرد خودرو هم به‌روز می‌شود.",
                        status = NkStatus.INFO
                    )
                }

                error?.let { InfoBanner(text = it, status = NkStatus.DANGER) }
                Spacer(Modifier.height(4.dp))
                PrimaryButton(
                    text = "ذخیره هزینه",
                    onClick = viewModel::save,
                    loading = saving
                )
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

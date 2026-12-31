package com.m.netkhodro.feature.settings.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.m.netkhodro.core.database.SyncDao
import com.m.netkhodro.core.datastore.UserPreferences
import com.m.netkhodro.core.designsystem.components.*
import com.m.netkhodro.core.designsystem.theme.NkColors
import com.m.netkhodro.core.sync.SyncManager
import com.m.netkhodro.core.utils.JalaliDateUtils
import com.m.netkhodro.core.utils.PersianUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val loading: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val reminderDays: Long = 7,
    val reminderKm: Long = 500,
    val assistantEnabled: Boolean = true,
    val remoteConfigured: Boolean = false,
    val pendingCount: Int = 0,
    val lastSyncAt: Long = 0,
    val syncing: Boolean = false,
    val message: String? = null
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferences: UserPreferences,
    private val syncManager: SyncManager,
    syncDao: SyncDao
) : ViewModel() {

    private data class PrefPart(
        val notifications: Boolean,
        val days: Long,
        val km: Long,
        val assistant: Boolean,
        val lastSync: Long
    )

    private data class Extra(val syncing: Boolean = false, val message: String? = null)

    private val extra = MutableStateFlow(Extra())

    private val prefsFlow = combine(
        preferences.notificationsEnabled,
        preferences.reminderDaysBefore,
        preferences.reminderKmBefore,
        preferences.assistantEnabled,
        preferences.lastSyncAt
    ) { notifications, days, km, assistant, lastSync ->
        PrefPart(notifications, days, km, assistant, lastSync)
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        prefsFlow,
        syncDao.observePendingCount(),
        extra
    ) { p, pending, e ->
        SettingsUiState(
            loading = false,
            notificationsEnabled = p.notifications,
            reminderDays = p.days,
            reminderKm = p.km,
            assistantEnabled = p.assistant,
            remoteConfigured = syncManager.isRemoteConfigured,
            pendingCount = pending,
            lastSyncAt = p.lastSync,
            syncing = e.syncing,
            message = e.message
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsUiState())

    fun setNotifications(enabled: Boolean) {
        viewModelScope.launch { preferences.setNotificationsEnabled(enabled) }
    }

    fun setAssistantEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setAssistantEnabled(enabled) }
    }

    fun saveReminderPrefs(daysText: String, kmText: String) {
        val days = PersianUtils.parseNumber(daysText)
        val km = PersianUtils.parseNumber(kmText)
        if (days == null || km == null) {
            extra.update { it.copy(message = "روز و کیلومتر یادآوری را به عدد وارد کنید.") }
            return
        }
        if (days !in 0..90) {
            extra.update { it.copy(message = "تعداد روز یادآوری باید بین ۰ تا ۹۰ باشد.") }
            return
        }
        if (km !in 0..100_000) {
            extra.update { it.copy(message = "کیلومتر یادآوری باید بین ۰ تا ۱۰۰٬۰۰۰ باشد.") }
            return
        }
        viewModelScope.launch {
            preferences.setReminderDaysBefore(days)
            preferences.setReminderKmBefore(km)
            extra.update { it.copy(message = "تنظیمات یادآوری ذخیره شد.") }
        }
    }

    fun syncNow() {
        if (extra.value.syncing) return
        extra.update { it.copy(syncing = true, message = null) }
        viewModelScope.launch {
            val result = runCatching { syncManager.pushPending() }
                .getOrElse { com.m.netkhodro.core.sync.SyncResult(configured = syncManager.isRemoteConfigured, message = it.message ?: "همگام‌سازی انجام نشد.") }
            extra.update { it.copy(syncing = false, message = result.message) }
        }
    }

    fun clearMessage() {
        extra.update { it.copy(message = null) }
    }
}

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var daysText by remember(state.reminderDays) { mutableStateOf(PersianUtils.toPersianDigits(state.reminderDays)) }
    var kmText by remember(state.reminderKm) { mutableStateOf(PersianUtils.toPersianDigits(state.reminderKm)) }

    LaunchedEffect(state.message) {
        if (state.message != null) {
            kotlinx.coroutines.delay(3500)
            viewModel.clearMessage()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NkColors.Background)
            .statusBarsPadding()
    ) {
        NkTopBar(title = "تنظیمات", onBack = onBack)
        if (state.loading) {
            LoadingBox()
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                state.message?.let { message ->
                    val status = if (message.contains("ذخیره شد") || message.contains("همگام")) NkStatus.SUCCESS else NkStatus.WARNING
                    InfoBanner(text = message, status = status)
                }

                if (!state.remoteConfigured) {
                    InfoBanner(
                        text = "اتصال آریانت تنظیم نشده است. همه اطلاعات فقط روی همین دستگاه ذخیره می‌شود و همگام‌سازی سروری انجام نمی‌شود.",
                        status = NkStatus.WARNING
                    )
                }

                NkCard(contentPadding = 14) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("یادآوری‌ها و اعلان‌ها", style = MaterialTheme.typography.titleMedium, color = NkColors.TextPrimary)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("اعلان یادآوری‌ها", style = MaterialTheme.typography.bodyMedium, color = NkColors.TextPrimary)
                                Text(
                                    "یادآوری سرویس، بیمه و معاینه فنی",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NkColors.TextSecondary
                                )
                            }
                            Switch(
                                checked = state.notificationsEnabled,
                                onCheckedChange = viewModel::setNotifications
                            )
                        }
                        NkTextField(
                            value = daysText,
                            onValueChange = { v ->
                                daysText = PersianUtils.toEnglishDigits(v).filter { c -> c.isDigit() }.take(2)
                            },
                            label = "روز قبل از موعد",
                            keyboardType = KeyboardType.Number,
                            suffix = "روز"
                        )
                        NkTextField(
                            value = kmText,
                            onValueChange = { v ->
                                kmText = PersianUtils.toEnglishDigits(v).filter { c -> c.isDigit() }.take(6)
                            },
                            label = "کیلومتر قبل از موعد",
                            keyboardType = KeyboardType.Number,
                            suffix = "کیلومتر"
                        )
                        SecondaryButton(
                            text = "ذخیره تنظیمات یادآوری",
                            onClick = { viewModel.saveReminderPrefs(daysText, kmText) }
                        )
                        Text(
                            "این مقادیر تعیین می‌کنند چه‌قدر قبل از رسیدن به موعد سرویس، در داشبورد و تقویم هشدار ببینی.",
                            style = MaterialTheme.typography.bodySmall,
                            color = NkColors.TextSecondary
                        )
                    }
                }

                NkCard(contentPadding = 14) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("دستیار نتی", style = MaterialTheme.typography.titleMedium, color = NkColors.TextPrimary)
                            Text(
                                "نکته‌ها و پیشنهادهای هوشمند بر اساس اطلاعات خودرو",
                                style = MaterialTheme.typography.bodySmall,
                                color = NkColors.TextSecondary
                            )
                        }
                        Switch(
                            checked = state.assistantEnabled,
                            onCheckedChange = viewModel::setAssistantEnabled
                        )
                    }
                }

                NkCard(contentPadding = 14) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("همگام‌سازی (آریانت)", style = MaterialTheme.typography.titleMedium, color = NkColors.TextPrimary)
                        SettingsRow(
                            label = "وضعیت اتصال",
                            value = if (state.remoteConfigured) "تنظیم‌شده" else "تنظیم‌نشده (حالت محلی)"
                        )
                        SettingsRow(
                            label = "عملیات در انتظار ارسال",
                            value = PersianUtils.toPersianDigits(state.pendingCount)
                        )
                        SettingsRow(
                            label = "آخرین همگام‌سازی",
                            value = if (state.lastSyncAt > 0) JalaliDateUtils.formatLong(state.lastSyncAt) else "بدون سابقه"
                        )
                        PrimaryButton(
                            text = "همگام‌سازی دستی",
                            onClick = viewModel::syncNow,
                            loading = state.syncing,
                            enabled = state.remoteConfigured
                        )
                        if (!state.remoteConfigured) {
                            Text(
                                "برای فعال شدن همگام‌سازی واقعی، آدرس سرور آریانت باید هنگام ساخت برنامه در فایل local.properties تنظیم شود.",
                                style = MaterialTheme.typography.bodySmall,
                                color = NkColors.TextSecondary
                            )
                        } else {
                            Text(
                                "تغییرات به‌صورت خودکار هر دو ساعت با اینترنت ارسال می‌شوند. این دکمه ارسال فوری را امتحان می‌کند.",
                                style = MaterialTheme.typography.bodySmall,
                                color = NkColors.TextSecondary
                            )
                        }
                    }
                }

                Text(
                    "نسخه ${PersianUtils.toPersianDigits(com.m.netkhodro.BuildConfig.VERSION_NAME)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = NkColors.TextSecondary,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun SettingsRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = NkColors.TextSecondary, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = NkColors.TextPrimary, fontWeight = FontWeight.Medium)
    }
}

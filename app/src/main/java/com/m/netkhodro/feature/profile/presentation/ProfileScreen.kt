package com.m.netkhodro.feature.profile.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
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
import com.m.netkhodro.core.navigation.Routes
import com.m.netkhodro.core.utils.PersianUtils
import com.m.netkhodro.feature.authentication.data.AuthRepository
import com.m.netkhodro.feature.authentication.data.AuthSession
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileUiState(
    val loading: Boolean = true,
    val name: String = "",
    val mobile: String = "",
    val localMode: Boolean = false,
    val message: String? = null
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    preferences: UserPreferences
) : ViewModel() {

    private val message = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)

    val uiState: StateFlow<ProfileUiState> = combine(
        authRepository.session(),
        preferences.displayName,
        preferences.mobile,
        message
    ) { session, name, mobile, msg ->
        val auth = session as? AuthSession.Authenticated
        ProfileUiState(
            loading = false,
            name = (name ?: auth?.name.orEmpty()).ifBlank { "کاربر نت خودرو" },
            mobile = mobile ?: auth?.mobile.orEmpty(),
            localMode = authRepository.isLocalMode,
            message = msg
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ProfileUiState())

    fun updateName(raw: String) {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) {
            message.value = "نام نمی‌تواند خالی باشد."
            return
        }
        viewModelScope.launch {
            authRepository.updateProfile(trimmed)
            message.value = "نام با موفقیت تغییر کرد."
        }
    }

    fun clearMessage() {
        message.value = null
    }

    fun logout() {
        viewModelScope.launch {
            authRepository.logout()
        }
    }
}

@Composable
fun ProfileScreen(
    onNavigate: (String) -> Unit,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showEdit by remember { mutableStateOf(false) }
    var showLogout by remember { mutableStateOf(false) }
    var nameText by remember { mutableStateOf("") }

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
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Text("پروفایل", style = MaterialTheme.typography.headlineSmall, color = NkColors.TextPrimary)
        Spacer(Modifier.height(12.dp))

        state.message?.let {
            InfoBanner(text = it, status = NkStatus.SUCCESS)
            Spacer(Modifier.height(8.dp))
        }

        NkCard(contentPadding = 16) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NatiCharacter(mood = CharacterMood.HAPPY, size = 72)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        state.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = NkColors.TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    if (state.mobile.isNotBlank()) {
                        Text(
                            PersianUtils.toPersianDigits(state.mobile),
                            style = MaterialTheme.typography.bodyMedium,
                            color = NkColors.TextSecondary
                        )
                    }
                    if (state.localMode) {
                        Spacer(Modifier.height(4.dp))
                        StatusChip("حالت محلی (بدون سرور)", NkStatus.WARNING)
                    }
                }
                IconButton(onClick = {
                    nameText = state.name
                    showEdit = true
                }) {
                    Icon(Icons.Filled.Edit, contentDescription = "ویرایش نام", tint = NkColors.Primary)
                }
            }
        }

        if (state.localMode) {
            Spacer(Modifier.height(10.dp))
            InfoBanner(
                text = "اتصال آریانت تنظیم نشده است. ورود در حالت محلی با کد آزمایشی است و احراز هویت واقعی نیست.",
                status = NkStatus.WARNING
            )
        }

        Spacer(Modifier.height(12.dp))
        SectionHeader(title = "امکانات")
        Spacer(Modifier.height(4.dp))
        ProfileMenuItem(
            title = "دستیار نتی",
            subtitle = "نکته‌ها و پیشنهادهای هوشمند برای خودروی تو",
            icon = Icons.Filled.AutoAwesome,
            onClick = { onNavigate(Routes.ASSISTANT) }
        )
        ProfileMenuItem(
            title = "دستاوردها و امتیازها",
            subtitle = "امتیاز مراقبت، نشان‌ها و مأموریت‌های ماهانه",
            icon = Icons.Filled.EmojiEvents,
            onClick = { onNavigate(Routes.ACHIEVEMENTS) }
        )
        ProfileMenuItem(
            title = "تقویم و یادآوری‌ها",
            subtitle = "موعد سرویس‌ها، بیمه و معاینه فنی",
            icon = Icons.Filled.CalendarMonth,
            onClick = { onNavigate(Routes.CALENDAR) }
        )

        Spacer(Modifier.height(10.dp))
        SectionHeader(title = "تنظیمات و راهنما")
        Spacer(Modifier.height(4.dp))
        ProfileMenuItem(
            title = "تنظیمات",
            subtitle = "یادآوری‌ها، دستیار و همگام‌سازی",
            icon = Icons.Filled.Settings,
            onClick = { onNavigate(Routes.SETTINGS) }
        )
        ProfileMenuItem(
            title = "راهنما",
            subtitle = "پاسخ پرسش‌های رایج",
            icon = Icons.Filled.HelpOutline,
            onClick = { onNavigate(Routes.HELP) }
        )
        ProfileMenuItem(
            title = "درباره نت خودرو",
            subtitle = "معرفی برنامه و توضیح شاخص‌ها",
            icon = Icons.Filled.Info,
            onClick = { onNavigate(Routes.ABOUT) }
        )

        Spacer(Modifier.height(12.dp))
        SecondaryButton(text = "خروج از حساب", onClick = { showLogout = true })
        Spacer(Modifier.height(24.dp))
    }

    if (showEdit) {
        AlertDialog(
            onDismissRequest = { showEdit = false },
            title = { Text("ویرایش نام") },
            text = {
                OutlinedTextField(
                    value = nameText,
                    onValueChange = { nameText = it },
                    label = { Text("نام نمایشی") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (nameText.isNotBlank()) {
                        viewModel.updateName(nameText)
                        showEdit = false
                    }
                }) { Text("ذخیره") }
            },
            dismissButton = {
                TextButton(onClick = { showEdit = false }) { Text("انصراف") }
            }
        )
    }

    if (showLogout) {
        AlertDialog(
            onDismissRequest = { showLogout = false },
            title = { Text("خروج از حساب") },
            text = { Text("آیا می‌خواهید از حساب کاربری خارج شوید؟ اطلاعات خودروها روی دستگاه باقی می‌ماند و بعد از ورود دوباره با همین شماره در دسترس است.") },
            confirmButton = {
                TextButton(onClick = {
                    showLogout = false
                    viewModel.logout()
                }) { Text("خروج", color = NkColors.Danger) }
            },
            dismissButton = {
                TextButton(onClick = { showLogout = false }) { Text("انصراف") }
            }
        )
    }
}

@Composable
private fun ProfileMenuItem(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    NkCard(
        modifier = Modifier.padding(bottom = 8.dp),
        onClick = onClick,
        contentPadding = 12
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = NkColors.Primary)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = NkColors.TextPrimary, fontWeight = FontWeight.Medium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = NkColors.TextSecondary)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null, tint = NkColors.TextHint)
        }
    }
}

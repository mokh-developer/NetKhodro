package com.m.netkhodro.feature.authentication.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m.netkhodro.core.designsystem.character.CharacterMood
import com.m.netkhodro.core.designsystem.character.NatiCharacter
import com.m.netkhodro.core.designsystem.components.*
import com.m.netkhodro.core.designsystem.theme.NkColors
import com.m.netkhodro.core.utils.PersianUtils

@Composable
fun AuthScreen(
    onLoggedIn: () -> Unit,
    viewModel: AuthViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.loggedIn) {
        if (state.loggedIn) onLoggedIn()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NkColors.Background)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(16.dp))
        NatiCharacter(
            mood = if (state.step == AuthStep.OTP) CharacterMood.CURIOUS else CharacterMood.HAPPY,
            size = 110
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "نت خودرو",
            style = MaterialTheme.typography.displaySmall,
            color = NkColors.Primary,
            fontWeight = FontWeight.Bold
        )
        Text(
            "همراه هوشمند مراقبت از خودرو",
            style = MaterialTheme.typography.bodyMedium,
            color = NkColors.TextSecondary
        )
        Spacer(Modifier.height(20.dp))

        NkCard(contentPadding = 18) {
            Column {
                if (state.step == AuthStep.PHONE) {
                    Text(
                        "سلام! شماره موبایلت رو وارد کن تا با کد تأیید وارد بشی.",
                        style = MaterialTheme.typography.titleMedium,
                        color = NkColors.TextPrimary
                    )
                    Spacer(Modifier.height(14.dp))
                    if (state.localMode) {
                        InfoBanner(
                            text = "اتصال به آریانت تنظیم نشده است. برنامه در حالت محلی و آزمایشی کار می‌کند و کد تأیید سروری ارسال نمی‌شود.",
                            status = NkStatus.WARNING
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                    NkTextField(
                        value = state.mobile,
                        onValueChange = viewModel::onMobileChange,
                        label = "شماره موبایل",
                        placeholder = "۰۹۱۲۱۲۳۴۵۶۷",
                        keyboardType = KeyboardType.Phone,
                        error = state.error
                    )
                    Spacer(Modifier.height(14.dp))
                    PrimaryButton(
                        text = "دریافت کد تأیید",
                        onClick = viewModel::requestOtp,
                        loading = state.loading,
                        enabled = state.mobile.isNotEmpty()
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "با ورود، حساب کاربری شما ساخته می‌شود یا وارد حساب قبلی می‌شوید. امکان بازیابی دسترسی با همین شماره وجود دارد.",
                        style = MaterialTheme.typography.bodySmall,
                        color = NkColors.TextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Text(
                        "کد ۶ رقمی پیامک‌شده به ${PersianUtils.toPersianDigits(state.mobile)} را وارد کن.",
                        style = MaterialTheme.typography.titleMedium,
                        color = NkColors.TextPrimary
                    )
                    Spacer(Modifier.height(14.dp))
                    state.info?.let { infoText ->
                        InfoBanner(
                            text = infoText,
                            status = if (state.localMode) NkStatus.WARNING else NkStatus.INFO
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                    NkTextField(
                        value = state.code,
                        onValueChange = viewModel::onCodeChange,
                        label = "کد تأیید",
                        placeholder = "۱۲۳۴۵",
                        keyboardType = KeyboardType.NumberPassword,
                        error = state.error
                    )
                    Spacer(Modifier.height(14.dp))
                    PrimaryButton(
                        text = "تأیید و ورود",
                        onClick = viewModel::verifyOtp,
                        loading = state.loading,
                        enabled = state.code.isNotEmpty()
                    )
                    Spacer(Modifier.height(8.dp))
                    SecondaryButton(text = "تغییر شماره موبایل", onClick = viewModel::backToPhone)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(NkColors.PrimarySoft, RoundedCornerShape(14.dp))
                .padding(12.dp)
        ) {
            Text(
                "اطلاعات شما روی همین دستگاه ذخیره می‌شود و در صورت فعال بودن آریانت، با سرور همگام خواهد شد.",
                style = MaterialTheme.typography.bodySmall,
                color = NkColors.PrimaryDark,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

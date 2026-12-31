package com.m.netkhodro.feature.authentication.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.m.netkhodro.core.utils.PersianUtils
import com.m.netkhodro.feature.authentication.data.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class AuthStep { PHONE, OTP }

data class AuthUiState(
    val step: AuthStep = AuthStep.PHONE,
    val mobile: String = "",
    val code: String = "",
    val loading: Boolean = false,
    val error: String? = null,
    val localMode: Boolean = false,
    val otpSent: Boolean = false,
    val loggedIn: Boolean = false,
    val info: String? = null
)

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _state = MutableStateFlow(AuthUiState(localMode = authRepository.isLocalMode))
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    fun onMobileChange(value: String) {
        _state.update { it.copy(mobile = PersianUtils.toEnglishDigits(value).filter { ch -> ch.isDigit() }.take(11), error = null) }
    }

    fun onCodeChange(value: String) {
        _state.update { it.copy(code = PersianUtils.toEnglishDigits(value).filter { ch -> ch.isDigit() }.take(6), error = null) }
    }

    fun requestOtp() {
        val mobile = _state.value.mobile
        if (!PersianUtils.isValidIranianMobile(mobile)) {
            _state.update { it.copy(error = "شماره موبایل معتبر نیست. شماره باید با ۰۹ شروع شود و ۱۱ رقم باشد.") }
            return
        }
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            val result = authRepository.requestOtp(mobile)
            result.fold(
                onSuccess = { otp ->
                    _state.update {
                        it.copy(
                            loading = false,
                            step = AuthStep.OTP,
                            otpSent = true,
                            localMode = otp.localMode,
                            info = if (otp.localMode) {
                                "حالت محلی فعال است (اتصال به آریانت تنظیم نشده). پیامکی ارسال نمی‌شود؛ کد آزمایشی: ${PersianUtils.toPersianDigits(AuthRepository.LOCAL_TEST_CODE)}"
                            } else {
                                "کد تأیید به شماره شما پیامک شد."
                            }
                        )
                    }
                },
                onFailure = { error ->
                    _state.update { it.copy(loading = false, error = error.message ?: "ارسال کد انجام نشد.") }
                }
            )
        }
    }

    fun verifyOtp() {
        val current = _state.value
        if (current.code.length < 4) {
            _state.update { it.copy(error = "کد تأیید را کامل وارد کنید.") }
            return
        }
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            val result = authRepository.verifyOtp(current.mobile, current.code)
            result.fold(
                onSuccess = { _state.update { it.copy(loading = false, loggedIn = true) } },
                onFailure = { error ->
                    _state.update { it.copy(loading = false, error = error.message ?: "تأیید کد انجام نشد.") }
                }
            )
        }
    }

    fun backToPhone() {
        _state.update { it.copy(step = AuthStep.PHONE, code = "", error = null, info = null) }
    }
}

package com.m.netkhodro.feature.authentication.data

import com.m.netkhodro.core.datastore.UserPreferences
import com.m.netkhodro.core.network.AriaNetApi
import com.m.netkhodro.core.network.AriaNetConfig
import com.m.netkhodro.core.network.OtpRequestBody
import com.m.netkhodro.core.network.OtpVerifyBody
import com.m.netkhodro.core.network.SessionTokenHolder
import com.m.netkhodro.core.utils.PersianUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

sealed class AuthSession {
    data class Authenticated(val userId: String, val mobile: String, val name: String) : AuthSession()
    data object Unauthenticated : AuthSession()
}

data class OtpRequestResult(val localMode: Boolean)

/**
 * Authentication against AriaNet OTP endpoints.
 *
 * When AriaNet base URL is not configured, the app runs in an explicit "local mode":
 * no SMS is sent and verification uses a clearly labeled local test code.
 * Local mode is never presented as real authentication.
 */
@Singleton
class AuthRepository @Inject constructor(
    private val api: AriaNetApi,
    private val prefs: UserPreferences,
    private val tokenHolder: SessionTokenHolder
) {
    val isLocalMode: Boolean get() = !AriaNetConfig.isConfigured

    fun session(): Flow<AuthSession> = combine(
        prefs.token,
        prefs.userId,
        prefs.mobile,
        prefs.displayName
    ) { token, userId, mobile, name ->
        if (!token.isNullOrEmpty() && !userId.isNullOrEmpty()) {
            tokenHolder.token = token
            AuthSession.Authenticated(userId, mobile ?: "", name ?: "کاربر نت خودرو")
        } else {
            AuthSession.Unauthenticated
        }
    }

    suspend fun requestOtp(rawMobile: String): Result<OtpRequestResult> {
        val mobile = PersianUtils.normalizeMobile(rawMobile)
        if (!PersianUtils.isValidIranianMobile(mobile)) {
            return Result.failure(IllegalArgumentException("شماره موبایل معتبر نیست. نمونه درست: ۰۹۱۲۱۲۳۴۵۶۷"))
        }
        if (isLocalMode) {
            return Result.success(OtpRequestResult(localMode = true))
        }
        return runCatching {
            api.requestOtp(OtpRequestBody(mobile))
            OtpRequestResult(localMode = false)
        }.recoverCatching { error ->
            throw IllegalStateException(friendlyNetworkError(error))
        }
    }

    suspend fun verifyOtp(rawMobile: String, rawCode: String): Result<AuthSession.Authenticated> {
        val mobile = PersianUtils.normalizeMobile(rawMobile)
        val code = PersianUtils.toEnglishDigits(rawCode).trim()
        if (isLocalMode) {
            if (code != LOCAL_TEST_CODE) {
                return Result.failure(IllegalArgumentException("کد آزمایشی درست نیست. در حالت محلی کد تست ۱۲۳۴۵ است."))
            }
            val userId = "local-$mobile"
            prefs.saveSession(token = "local-mode", refreshToken = "", userId = userId, mobile = mobile, name = "کاربر محلی")
            tokenHolder.token = "local-mode"
            return Result.success(AuthSession.Authenticated(userId, mobile, "کاربر محلی"))
        }
        if (code.length < 4) {
            return Result.failure(IllegalArgumentException("کد تأیید را کامل وارد کنید."))
        }
        return runCatching {
            val response = api.verifyOtp(OtpVerifyBody(mobile, code))
            if (response.token.isBlank()) throw IllegalStateException("پاسخ سرور توکن معتبر نداشت.")
            val name = response.user.name.ifBlank { "کاربر نت خودرو" }
            prefs.saveSession(response.token, response.refreshToken, response.user.id, mobile, name)
            tokenHolder.token = response.token
            AuthSession.Authenticated(response.user.id, mobile, name)
        }.recoverCatching { error ->
            throw IllegalStateException(friendlyNetworkError(error))
        }
    }

    suspend fun logout() {
        tokenHolder.token = null
        prefs.clearSession()
    }

    suspend fun updateProfile(name: String) {
        val snapshot = prefs.snapshot()
        prefs.saveProfile(snapshot.userId ?: return, prefs.mobile.first() ?: "", name)
    }

    private fun friendlyNetworkError(error: Throwable): String {
        val raw = error.message.orEmpty()
        return when {
            raw.contains("timeout", ignoreCase = true) -> "ارتباط با سرور طول کشید. دوباره تلاش کنید."
            raw.contains("Unable to resolve host", ignoreCase = true) -> "اتصال اینترنت برقرار نیست."
            raw.contains("HTTP 4", ignoreCase = true) -> "اطلاعات واردشده از طرف سرور پذیرفته نشد."
            raw.contains("HTTP 5", ignoreCase = true) -> "خطای سرور رخ داد. کمی بعد دوباره تلاش کنید."
            else -> "ارتباط با سرور برقرار نشد. دوباره تلاش کنید."
        }
    }

    companion object {
        /** Only valid in explicit local mode (no AriaNet base URL configured). */
        const val LOCAL_TEST_CODE = "12345"
    }
}

package com.m.netkhodro.core.network

import com.m.netkhodro.BuildConfig
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * AriaNet backend configuration.
 *
 * IMPORTANT: The endpoints in [AriaNetApi] are a proposal based on the data this app needs.
 * They must be verified against the official AriaNet documentation before use.
 * When [baseUrl] is empty the app runs in explicit local mode and makes no network calls.
 */
object AriaNetConfig {
    val baseUrl: String = normalizeBaseUrl(BuildConfig.ARIANET_BASE_URL)
    val apiKey: String = BuildConfig.ARIANET_API_KEY
    val isConfigured: Boolean get() = baseUrl.isNotBlank()

    private fun normalizeBaseUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        return if (trimmed.endsWith("/")) trimmed else "$trimmed/"
    }
}

/** Mobile number and OTP code are sent as plain JSON fields over HTTPS. */
@Serializable
data class OtpRequestBody(
    @SerialName("mobile") val mobile: String
)

@Serializable
data class OtpRequestResponse(
    @SerialName("message") val message: String = "",
    @SerialName("expires_in") val expiresInSeconds: Int? = null
)

@Serializable
data class OtpVerifyBody(
    @SerialName("mobile") val mobile: String,
    @SerialName("code") val code: String
)

@Serializable
data class AriaUserDto(
    @SerialName("id") val id: String,
    @SerialName("mobile") val mobile: String = "",
    @SerialName("name") val name: String = ""
)

@Serializable
data class OtpVerifyResponse(
    @SerialName("token") val token: String,
    @SerialName("refresh_token") val refreshToken: String = "",
    @SerialName("user") val user: AriaUserDto
)

/** Generic push request. The client generates an idempotency key per local operation. */
@Serializable
data class SyncPushRequest(
    @SerialName("idempotency_key") val idempotencyKey: String,
    @SerialName("entity_type") val entityType: String,
    @SerialName("operation") val operation: String,
    @SerialName("client_id") val clientId: String,
    @SerialName("payload") val payload: JsonElement
)

@Serializable
data class SyncPushResponse(
    @SerialName("status") val status: String = "ok",
    @SerialName("remote_id") val remoteId: String? = null
)

/** Minimal error shape used to read backend error messages. */
@Serializable
data class AriaErrorResponse(
    @SerialName("message") val message: String = ""
)

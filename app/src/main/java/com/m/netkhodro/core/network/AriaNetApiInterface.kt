package com.m.netkhodro.core.network

import kotlinx.serialization.json.JsonElement
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

/**
 * Candidate AriaNet API contract.
 *
 * Each endpoint below must be confirmed against official AriaNet docs
 * (paths, auth scheme, field names, upload endpoints, rate limits).
 * Replace paths or add endpoints here without touching repositories.
 */
interface AriaNetApi {
    @POST("api/v1/auth/otp/request")
    suspend fun requestOtp(@Body body: OtpRequestBody): OtpRequestResponse

    @POST("api/v1/auth/otp/verify")
    suspend fun verifyOtp(@Body body: OtpVerifyBody): OtpVerifyResponse

    /** Pushes one local change. Should be idempotent on idempotency_key. */
    @POST("api/v1/sync/push")
    suspend fun pushChange(@Body body: SyncPushRequest): SyncPushResponse

    /** Pulls all entities of the authenticated user for a full refresh. */
    @GET("api/v1/sync/pull")
    suspend fun pullChanges(): JsonElement

    /** Health check used before showing "connected" state. */
    @GET("api/v1/health")
    suspend fun health(): JsonElement
}

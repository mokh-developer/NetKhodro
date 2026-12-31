package com.m.netkhodro.core.network

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton
import com.m.netkhodro.BuildConfig

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
        explicitNulls = false
    }

    @Provides
    @Singleton
    fun provideSessionTokenHolder(): SessionTokenHolder = SessionTokenHolder()

    @Provides
    @Singleton
    fun provideOkHttp(holder: SessionTokenHolder): OkHttpClient {
        val logging = HttpLoggingInterceptor().apply {
            // Never log request/response bodies: they contain personal data and tokens.
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
            redactHeader("Authorization")
            redactHeader("X-Api-Key")
        }
        return OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val builder = chain.request().newBuilder()
                holder.token?.let { builder.header("Authorization", "Bearer $it") }
                if (AriaNetConfig.apiKey.isNotBlank()) builder.header("X-Api-Key", AriaNetConfig.apiKey)
                chain.proceed(builder.build())
            }
            .addInterceptor(logging)
            .build()
    }

    @Provides
    @Singleton
    fun provideRetrofit(client: OkHttpClient, json: Json): Retrofit {
        val base = AriaNetConfig.baseUrl.ifBlank { "https://localhost/" }
        return Retrofit.Builder()
            .baseUrl(base)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
    }

    @Provides
    @Singleton
    fun provideAriaNetApi(retrofit: Retrofit): AriaNetApi = retrofit.create(AriaNetApi::class.java)
}

/** Holds the auth token in memory for the OkHttp interceptor. */
@Singleton
class SessionTokenHolder {
    @Volatile
    var token: String? = null
}

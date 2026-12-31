package com.m.netkhodro.core.datastore

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore by preferencesDataStore(name = "nk_preferences")

@Singleton
class UserPreferences @Inject constructor(@ApplicationContext private val context: Context) {

    private object Keys {
        val TOKEN = stringPreferencesKey("auth_token")
        val REFRESH_TOKEN = stringPreferencesKey("auth_refresh_token")
        val USER_ID = stringPreferencesKey("user_id")
        val MOBILE = stringPreferencesKey("user_mobile")
        val DISPLAY_NAME = stringPreferencesKey("user_name")
        val ACTIVE_VEHICLE = stringPreferencesKey("active_vehicle_id")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val DRAFT = stringPreferencesKey("onboarding_draft")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val REMINDER_DAYS_BEFORE = longPreferencesKey("reminder_days_before")
        val REMINDER_KM_BEFORE = longPreferencesKey("reminder_km_before")
        val LAST_ASSISTANT_HASH = stringPreferencesKey("last_assistant_hash")
        val SHOWN_ASSISTANT = stringPreferencesKey("shown_assistant_ids")
        val ASSISTANT_ENABLED = booleanPreferencesKey("assistant_enabled")
        val LAST_SYNC_AT = longPreferencesKey("last_sync_at")
        val LAST_RECORD_DATE = longPreferencesKey("last_record_date")
        val USE_LOCAL_ONLY = booleanPreferencesKey("use_local_only")
    }

    val token: Flow<String?> = context.dataStore.data.map { it[Keys.TOKEN] }
    val userId: Flow<String?> = context.dataStore.data.map { it[Keys.USER_ID] }
    val mobile: Flow<String?> = context.dataStore.data.map { it[Keys.MOBILE] }
    val displayName: Flow<String?> = context.dataStore.data.map { it[Keys.DISPLAY_NAME] }
    val activeVehicleId: Flow<String?> = context.dataStore.data.map { it[Keys.ACTIVE_VEHICLE] }
    val onboardingDone: Flow<Boolean> = context.dataStore.data.map { it[Keys.ONBOARDING_DONE] ?: false }
    val draft: Flow<String?> = context.dataStore.data.map { it[Keys.DRAFT] }
    val notificationsEnabled: Flow<Boolean> = context.dataStore.data.map { it[Keys.NOTIFICATIONS_ENABLED] ?: true }
    val reminderDaysBefore: Flow<Long> = context.dataStore.data.map { it[Keys.REMINDER_DAYS_BEFORE] ?: 7L }
    val reminderKmBefore: Flow<Long> = context.dataStore.data.map { it[Keys.REMINDER_KM_BEFORE] ?: 500L }
    val assistantEnabled: Flow<Boolean> = context.dataStore.data.map { it[Keys.ASSISTANT_ENABLED] ?: true }
    val lastSyncAt: Flow<Long> = context.dataStore.data.map { it[Keys.LAST_SYNC_AT] ?: 0L }
    val lastAssistantHash: Flow<String?> = context.dataStore.data.map { it[Keys.LAST_ASSISTANT_HASH] }

    /** Ids of assistant insights already shown, used to prevent repeated messages. */
    val shownAssistantIds: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        prefs[Keys.SHOWN_ASSISTANT]?.split("|")?.filter { it.isNotBlank() }?.toSet() ?: emptySet()
    }

    suspend fun saveSession(token: String, refreshToken: String, userId: String, mobile: String, name: String) {
        context.dataStore.edit {
            it[Keys.TOKEN] = token
            it[Keys.REFRESH_TOKEN] = refreshToken
            it[Keys.USER_ID] = userId
            it[Keys.MOBILE] = mobile
            it[Keys.DISPLAY_NAME] = name
        }
    }

    suspend fun saveProfile(userId: String, mobile: String, name: String) {
        context.dataStore.edit {
            it[Keys.USER_ID] = userId
            it[Keys.MOBILE] = mobile
            it[Keys.DISPLAY_NAME] = name
        }
    }

    suspend fun clearSession() {
        context.dataStore.edit {
            it.remove(Keys.TOKEN)
            it.remove(Keys.REFRESH_TOKEN)
            it.remove(Keys.USER_ID)
            it.remove(Keys.MOBILE)
            it.remove(Keys.DISPLAY_NAME)
            it.remove(Keys.ACTIVE_VEHICLE)
            it.remove(Keys.ONBOARDING_DONE)
        }
    }

    suspend fun setActiveVehicle(id: String?) {
        context.dataStore.edit {
            if (id == null) it.remove(Keys.ACTIVE_VEHICLE) else it[Keys.ACTIVE_VEHICLE] = id
        }
    }

    suspend fun setOnboardingDone(done: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_DONE] = done }
    }

    suspend fun saveDraft(json: String?) {
        context.dataStore.edit {
            if (json == null) it.remove(Keys.DRAFT) else it[Keys.DRAFT] = json
        }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setReminderDaysBefore(days: Long) {
        context.dataStore.edit { it[Keys.REMINDER_DAYS_BEFORE] = days }
    }

    suspend fun setReminderKmBefore(km: Long) {
        context.dataStore.edit { it[Keys.REMINDER_KM_BEFORE] = km }
    }

    suspend fun setAssistantEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ASSISTANT_ENABLED] = enabled }
    }

    suspend fun setLastAssistantHash(hash: String) {
        context.dataStore.edit { it[Keys.LAST_ASSISTANT_HASH] = hash }
    }

    suspend fun markAssistantShown(id: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.SHOWN_ASSISTANT]?.split("|")?.filter { it.isNotBlank() }?.toMutableList()
                ?: mutableListOf()
            current.remove(id)
            current.add(id)
            val trimmed = if (current.size > 40) current.takeLast(40) else current
            prefs[Keys.SHOWN_ASSISTANT] = trimmed.joinToString("|")
            prefs[Keys.LAST_ASSISTANT_HASH] = id
        }
    }

    suspend fun setLastSyncAt(time: Long) {
        context.dataStore.edit { it[Keys.LAST_SYNC_AT] = time }
    }

    suspend fun snapshot(): PreferencesSnapshot {
        val prefs = context.dataStore.data.first()
        return PreferencesSnapshot(
            token = prefs[Keys.TOKEN],
            userId = prefs[Keys.USER_ID],
            onboardingDone = prefs[Keys.ONBOARDING_DONE] ?: false,
            reminderDaysBefore = prefs[Keys.REMINDER_DAYS_BEFORE] ?: 7L,
            reminderKmBefore = prefs[Keys.REMINDER_KM_BEFORE] ?: 500L,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true
        )
    }
}

data class PreferencesSnapshot(
    val token: String?,
    val userId: String?,
    val onboardingDone: Boolean,
    val reminderDaysBefore: Long,
    val reminderKmBefore: Long,
    val notificationsEnabled: Boolean
)

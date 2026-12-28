package com.parth.reverie.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.parth.reverie.domain.models.GoalSelectionCodec
import com.parth.reverie.domain.models.ThemeMode
import com.parth.reverie.domain.models.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PreferencesDataSource @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val ONBOARDING_COMPLETED_UID = stringPreferencesKey("onboarding_completed_uid")
        val NOTIFICATION_PERMISSION_PROMPTED = booleanPreferencesKey("notification_permission_prompted")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val USER_NAME = stringPreferencesKey("user_name")
        val PRIMARY_INTENTION_ID = stringPreferencesKey("primary_intention_id")
        val SELECTED_GOALS_CSV = stringPreferencesKey("selected_goals_csv")
        val CUSTOM_INTENTION = stringPreferencesKey("custom_intention")
        val AVATAR_URL = stringPreferencesKey("avatar_url")
        val AVATAR_LOCAL_PATH = stringPreferencesKey("avatar_local_path")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DAILY_REMINDERS_ENABLED = booleanPreferencesKey("daily_reminders_enabled")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
        val AUDIO_AMBIENT_ENABLED = booleanPreferencesKey("audio_ambient_enabled")
        val AUDIO_VOLUME = floatPreferencesKey("audio_volume")
        val BREATHING_MUSIC_ENABLED = booleanPreferencesKey("breathing_music_enabled")
        val BREATHING_VOICE_ENABLED = booleanPreferencesKey("breathing_voice_enabled")
        val BREATHING_MUSIC_VOLUME = floatPreferencesKey("breathing_music_volume")
        val BREATHING_VOICE_VOLUME = floatPreferencesKey("breathing_voice_volume")
        val LAST_SYNCED_AT_EPOCH_MS = longPreferencesKey("last_synced_at_epoch_ms")
        val LAST_SYNC_ERROR = stringPreferencesKey("last_sync_error")
        val CLOUD_AUTO_SYNC_ENABLED = booleanPreferencesKey("cloud_auto_sync_enabled")
        val LAST_AUTHENTICATED_UID = stringPreferencesKey("last_authenticated_uid")
    }

    val userPreferences: Flow<UserPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val legacyPrimary = prefs[Keys.PRIMARY_INTENTION_ID].orEmpty()
            val selectedGoals = GoalSelectionCodec.decode(
                csv = prefs[Keys.SELECTED_GOALS_CSV],
                legacyPrimaryId = legacyPrimary,
            )
            UserPreferences(
                onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
                onboardingCompletedForUid = prefs[Keys.ONBOARDING_COMPLETED_UID].orEmpty(),
                notificationPermissionPrompted = prefs[Keys.NOTIFICATION_PERMISSION_PROMPTED] ?: false,
                notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
                userName = prefs[Keys.USER_NAME].orEmpty(),
                primaryIntentionId = selectedGoals.firstOrNull() ?: legacyPrimary,
                selectedGoalIds = selectedGoals,
                customIntention = prefs[Keys.CUSTOM_INTENTION].orEmpty(),
                avatarUrl = prefs[Keys.AVATAR_URL].orEmpty(),
                avatarLocalPath = prefs[Keys.AVATAR_LOCAL_PATH].orEmpty(),
                themeMode = ThemeMode.fromStorageValue(prefs[Keys.THEME_MODE]),
                dailyRemindersEnabled = prefs[Keys.DAILY_REMINDERS_ENABLED] ?: false,
                reminderHour = prefs[Keys.REMINDER_HOUR] ?: 8,
                reminderMinute = prefs[Keys.REMINDER_MINUTE] ?: 0,
                audioAmbientEnabled = prefs[Keys.AUDIO_AMBIENT_ENABLED] ?: true,
                audioVolume = (prefs[Keys.AUDIO_VOLUME] ?: 0.7f).coerceIn(0f, 1f),
                breathingMusicEnabled = prefs[Keys.BREATHING_MUSIC_ENABLED] ?: true,
                breathingVoiceEnabled = prefs[Keys.BREATHING_VOICE_ENABLED] ?: true,
                breathingMusicVolume = (prefs[Keys.BREATHING_MUSIC_VOLUME] ?: 0.65f).coerceIn(0f, 1f),
                breathingVoiceVolume = (prefs[Keys.BREATHING_VOICE_VOLUME] ?: 0.85f).coerceIn(0f, 1f),
                lastSyncedAtEpochMs = prefs[Keys.LAST_SYNCED_AT_EPOCH_MS] ?: 0L,
                lastSyncError = prefs[Keys.LAST_SYNC_ERROR].orEmpty(),
                cloudAutoSyncEnabled = prefs[Keys.CLOUD_AUTO_SYNC_ENABLED] ?: true,
                lastAuthenticatedUid = prefs[Keys.LAST_AUTHENTICATED_UID].orEmpty(),
            )
        }

    suspend fun saveOnboardingResult(
        userName: String,
        primaryIntentionId: String,
        customIntention: String,
        selectedGoalIds: List<String> = emptyList(),
        avatarUrl: String? = null,
        avatarLocalPath: String? = null,
        uid: String = "",
    ) {
        val goals = if (selectedGoalIds.isNotEmpty()) {
            selectedGoalIds.distinct()
        } else {
            GoalSelectionCodec.decode(null, primaryIntentionId)
        }
        dataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = true
            if (uid.isNotBlank()) {
                prefs[Keys.ONBOARDING_COMPLETED_UID] = uid
                prefs[Keys.LAST_AUTHENTICATED_UID] = uid
            }
            prefs[Keys.USER_NAME] = userName.trim()
            prefs[Keys.PRIMARY_INTENTION_ID] = goals.firstOrNull().orEmpty()
            prefs[Keys.SELECTED_GOALS_CSV] = GoalSelectionCodec.encode(goals)
            prefs[Keys.CUSTOM_INTENTION] = customIntention.trim()
            if (avatarUrl != null) prefs[Keys.AVATAR_URL] = avatarUrl
            if (avatarLocalPath != null) prefs[Keys.AVATAR_LOCAL_PATH] = avatarLocalPath
        }
    }

    suspend fun updateUserProfileSummary(
        userName: String,
        primaryIntentionId: String,
        customIntention: String,
        selectedGoalIds: List<String> = emptyList(),
        avatarUrl: String? = null,
        avatarLocalPath: String? = null,
    ) {
        val goals = if (selectedGoalIds.isNotEmpty()) {
            selectedGoalIds.distinct()
        } else {
            GoalSelectionCodec.decode(null, primaryIntentionId)
        }
        dataStore.edit { prefs ->
            prefs[Keys.USER_NAME] = userName.trim()
            prefs[Keys.PRIMARY_INTENTION_ID] = goals.firstOrNull().orEmpty()
            prefs[Keys.SELECTED_GOALS_CSV] = GoalSelectionCodec.encode(goals)
            prefs[Keys.CUSTOM_INTENTION] = customIntention.trim()
            if (avatarUrl != null) prefs[Keys.AVATAR_URL] = avatarUrl
            if (avatarLocalPath != null) prefs[Keys.AVATAR_LOCAL_PATH] = avatarLocalPath
        }
    }

    suspend fun updateAvatar(avatarUrl: String, avatarLocalPath: String) {
        dataStore.edit { prefs ->
            prefs[Keys.AVATAR_URL] = avatarUrl
            prefs[Keys.AVATAR_LOCAL_PATH] = avatarLocalPath
        }
    }

    suspend fun setThemeMode(themeMode: ThemeMode) {
        dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = themeMode.storageValue
        }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.NOTIFICATIONS_ENABLED] = enabled
        }
    }

    suspend fun setNotificationPermissionPrompted(prompted: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.NOTIFICATION_PERMISSION_PROMPTED] = prompted
        }
    }

    suspend fun setDailyReminders(enabled: Boolean, hour: Int, minute: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.DAILY_REMINDERS_ENABLED] = enabled
            prefs[Keys.REMINDER_HOUR] = hour.coerceIn(0, 23)
            prefs[Keys.REMINDER_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setAudioPreferences(ambientEnabled: Boolean, volume: Float) {
        dataStore.edit { prefs ->
            prefs[Keys.AUDIO_AMBIENT_ENABLED] = ambientEnabled
            prefs[Keys.AUDIO_VOLUME] = volume.coerceIn(0f, 1f)
        }
    }

    suspend fun setBreathingAudioPreferences(
        musicEnabled: Boolean,
        voiceEnabled: Boolean,
        musicVolume: Float,
        voiceVolume: Float,
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.BREATHING_MUSIC_ENABLED] = musicEnabled
            prefs[Keys.BREATHING_VOICE_ENABLED] = voiceEnabled
            prefs[Keys.BREATHING_MUSIC_VOLUME] = musicVolume.coerceIn(0f, 1f)
            prefs[Keys.BREATHING_VOICE_VOLUME] = voiceVolume.coerceIn(0f, 1f)
        }
    }

    suspend fun setCloudSyncMetadata(lastSyncedAtEpochMs: Long, lastSyncError: String) {
        dataStore.edit { prefs ->
            prefs[Keys.LAST_SYNCED_AT_EPOCH_MS] = lastSyncedAtEpochMs.coerceAtLeast(0L)
            prefs[Keys.LAST_SYNC_ERROR] = lastSyncError.take(300)
        }
    }

    suspend fun setCloudAutoSyncEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.CLOUD_AUTO_SYNC_ENABLED] = enabled
        }
    }

    suspend fun setLastAuthenticatedUid(uid: String) {
        dataStore.edit { prefs ->
            prefs[Keys.LAST_AUTHENTICATED_UID] = uid
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean, uid: String = "") {
        dataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = completed
            if (uid.isNotBlank()) prefs[Keys.ONBOARDING_COMPLETED_UID] = uid
            else if (!completed) prefs[Keys.ONBOARDING_COMPLETED_UID] = ""
        }
    }

    suspend fun clearUserSessionData() {
        dataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = false
            prefs[Keys.ONBOARDING_COMPLETED_UID] = ""
            prefs[Keys.NOTIFICATION_PERMISSION_PROMPTED] = false
            prefs[Keys.USER_NAME] = ""
            prefs[Keys.PRIMARY_INTENTION_ID] = ""
            prefs[Keys.SELECTED_GOALS_CSV] = ""
            prefs[Keys.CUSTOM_INTENTION] = ""
            prefs[Keys.AVATAR_URL] = ""
            prefs[Keys.AVATAR_LOCAL_PATH] = ""
            prefs[Keys.DAILY_REMINDERS_ENABLED] = false
            prefs[Keys.LAST_SYNCED_AT_EPOCH_MS] = 0L
            prefs[Keys.LAST_SYNC_ERROR] = ""
            prefs[Keys.LAST_AUTHENTICATED_UID] = ""
        }
    }
}

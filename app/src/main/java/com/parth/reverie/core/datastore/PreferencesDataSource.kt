package com.parth.reverie.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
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
        val USER_NAME = stringPreferencesKey("user_name")
        val PRIMARY_INTENTION_ID = stringPreferencesKey("primary_intention_id")
        val CUSTOM_INTENTION = stringPreferencesKey("custom_intention")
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
        val LAST_SYNCED_AT_EPOCH_MS = androidx.datastore.preferences.core.longPreferencesKey("last_synced_at_epoch_ms")
        val LAST_SYNC_ERROR = stringPreferencesKey("last_sync_error")
        val CLOUD_AUTO_SYNC_ENABLED = booleanPreferencesKey("cloud_auto_sync_enabled")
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
            UserPreferences(
                onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
                userName = prefs[Keys.USER_NAME].orEmpty(),
                primaryIntentionId = prefs[Keys.PRIMARY_INTENTION_ID].orEmpty(),
                customIntention = prefs[Keys.CUSTOM_INTENTION].orEmpty(),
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
            )
        }

    suspend fun saveOnboardingResult(
        userName: String,
        primaryIntentionId: String,
        customIntention: String,
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = true
            prefs[Keys.USER_NAME] = userName.trim()
            prefs[Keys.PRIMARY_INTENTION_ID] = primaryIntentionId.trim()
            prefs[Keys.CUSTOM_INTENTION] = customIntention.trim()
        }
    }

    suspend fun updateUserProfileSummary(
        userName: String,
        primaryIntentionId: String,
        customIntention: String,
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.USER_NAME] = userName.trim()
            prefs[Keys.PRIMARY_INTENTION_ID] = primaryIntentionId.trim()
            prefs[Keys.CUSTOM_INTENTION] = customIntention.trim()
        }
    }

    suspend fun setThemeMode(themeMode: ThemeMode) {
        dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = themeMode.storageValue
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

    suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = completed
        }
    }
}

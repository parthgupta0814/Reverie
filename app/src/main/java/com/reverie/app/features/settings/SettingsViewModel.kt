package com.reverie.app.features.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reverie.app.domain.models.MainIntention
import com.reverie.app.domain.models.ThemeMode
import com.reverie.app.domain.models.UserPreferences
import com.reverie.app.domain.repositories.PreferencesRepository
import com.reverie.app.domain.usecases.ObservePreferencesUseCase
import com.reverie.app.domain.usecases.SaveUserProfileUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val statusMessage: String? = null,
    val isSavingProfile: Boolean = false,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    observePreferencesUseCase: ObservePreferencesUseCase,
    private val preferencesRepository: PreferencesRepository,
    private val saveUserProfileUseCase: SaveUserProfileUseCase,
) : ViewModel() {

    private val statusMessage = MutableStateFlow<String?>(null)
    private val isSavingProfile = MutableStateFlow(false)

    val uiState: StateFlow<SettingsUiState> = combine(
        observePreferencesUseCase(),
        statusMessage,
        isSavingProfile,
    ) { prefs, message, saving ->
        SettingsUiState(
            preferences = prefs,
            statusMessage = message,
            isSavingProfile = saving,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(),
    )

    fun saveProfile(
        displayName: String,
        intention: MainIntention?,
        customIntention: String,
    ) {
        viewModelScope.launch {
            isSavingProfile.value = true
            try {
                saveUserProfileUseCase(
                    displayName = displayName.trim(),
                    primaryIntentionId = intention?.id.orEmpty(),
                    customIntention = customIntention.trim(),
                )
                statusMessage.value = "Saved locally"
            } finally {
                isSavingProfile.value = false
            }
        }
    }

    fun setThemeMode(themeMode: ThemeMode) {
        viewModelScope.launch {
            preferencesRepository.setThemeMode(themeMode)
        }
    }

    fun setDailyRemindersEnabled(enabled: Boolean) {
        val current = uiState.value.preferences
        viewModelScope.launch {
            preferencesRepository.setDailyReminders(
                enabled = enabled,
                hour = current.reminderHour,
                minute = current.reminderMinute,
            )
        }
    }

    fun setAmbientAudioEnabled(enabled: Boolean) {
        val current = uiState.value.preferences
        viewModelScope.launch {
            preferencesRepository.setAudioPreferences(
                ambientEnabled = enabled,
                volume = current.audioVolume,
            )
        }
    }

    fun setAudioVolume(volume: Float) {
        val current = uiState.value.preferences
        viewModelScope.launch {
            preferencesRepository.setAudioPreferences(
                ambientEnabled = current.audioAmbientEnabled,
                volume = volume,
            )
        }
    }

    fun clearStatusMessage() {
        statusMessage.update { null }
    }
}

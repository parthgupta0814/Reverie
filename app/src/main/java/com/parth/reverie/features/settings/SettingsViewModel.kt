package com.parth.reverie.features.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.parth.reverie.core.firebase.CloudSyncManager
import com.parth.reverie.core.firebase.ReverieAuthService
import com.parth.reverie.domain.models.AuthAccountState
import com.parth.reverie.domain.models.CloudSyncSummary
import com.parth.reverie.domain.models.MainIntention
import com.parth.reverie.domain.models.ProEntitlement
import com.parth.reverie.domain.models.ThemeMode
import com.parth.reverie.domain.models.UserPreferences
import com.parth.reverie.domain.repositories.PreferencesRepository
import com.parth.reverie.domain.usecases.ObservePreferencesUseCase
import com.parth.reverie.domain.usecases.SaveUserProfileUseCase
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
    val accountState: AuthAccountState = AuthAccountState(),
    val syncSummary: CloudSyncSummary = CloudSyncSummary(),
    val pendingSyncCount: Int = 0,
    val proEntitlement: ProEntitlement = ProEntitlement(),
    val isAccountActionRunning: Boolean = false,
    val accountStatusMessage: String? = null,
    val accountErrorMessage: String? = null,
)

private data class AccountFeedbackState(
    val isRunning: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    observePreferencesUseCase: ObservePreferencesUseCase,
    private val preferencesRepository: PreferencesRepository,
    private val saveUserProfileUseCase: SaveUserProfileUseCase,
    private val authService: ReverieAuthService,
    private val cloudSyncManager: CloudSyncManager,
) : ViewModel() {

    private val statusMessage = MutableStateFlow<String?>(null)
    private val isSavingProfile = MutableStateFlow(false)
    private val accountFeedback = MutableStateFlow(AccountFeedbackState())

    val uiState: StateFlow<SettingsUiState> = combine(
        combine(
            observePreferencesUseCase(),
            statusMessage,
            isSavingProfile,
        ) { prefs, message, saving ->
            Triple(prefs, message, saving)
        },
        combine(
            authService.observeAuthState(),
            cloudSyncManager.syncSummary,
            cloudSyncManager.observePendingCount(),
            cloudSyncManager.proEntitlement,
        ) { account, sync, pending, entitlement ->
            CloudSnapshot(account, sync, pending, entitlement)
        },
        accountFeedback,
    ) { (prefs, message, saving), cloud, feedback ->
        val effectiveLastSync = if (cloud.sync.lastSyncedAtEpochMs > 0L) {
            cloud.sync.lastSyncedAtEpochMs
        } else {
            prefs.lastSyncedAtEpochMs
        }
        val effectiveError = cloud.sync.lastError ?: prefs.lastSyncError.takeIf { it.isNotBlank() }
        SettingsUiState(
            preferences = prefs,
            statusMessage = message,
            isSavingProfile = saving,
            accountState = cloud.account,
            syncSummary = cloud.sync.copy(
                pendingCount = cloud.pendingCount,
                lastSyncedAtEpochMs = effectiveLastSync,
                lastError = effectiveError,
            ),
            pendingSyncCount = cloud.pendingCount,
            proEntitlement = cloud.entitlement,
            isAccountActionRunning = feedback.isRunning,
            accountStatusMessage = feedback.statusMessage,
            accountErrorMessage = feedback.errorMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(accountState = authService.currentState),
    )

    private data class CloudSnapshot(
        val account: AuthAccountState,
        val sync: CloudSyncSummary,
        val pendingCount: Int,
        val entitlement: ProEntitlement,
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

    fun setCloudAutoSyncEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setCloudAutoSyncEnabled(enabled)
            if (enabled) {
                cloudSyncManager.scheduleAutoSyncWhenConnected()
            }
        }
    }

    fun backupAndSyncNow() {
        viewModelScope.launch {
            accountFeedback.value = AccountFeedbackState(isRunning = true)
            val result = cloudSyncManager.syncNow()
            accountFeedback.value = result.fold(
                onSuccess = { counts ->
                    AccountFeedbackState(
                        statusMessage = "Backed up ${counts.uploaded} items · restored ${counts.restored}.",
                    )
                },
                onFailure = { error ->
                    AccountFeedbackState(
                        errorMessage = error.message ?: "Cloud sync could not be completed.",
                    )
                },
            )
        }
    }

    fun signOut() {
        viewModelScope.launch {
            accountFeedback.value = AccountFeedbackState(isRunning = true)
            authService.signOut()
            accountFeedback.value = AccountFeedbackState(
                statusMessage = "Signed out. Your local data remains safely on this device.",
            )
        }
    }

    fun deleteAccountAndCloudData() {
        viewModelScope.launch {
            accountFeedback.value = AccountFeedbackState(isRunning = true)
            val cloudDelete = cloudSyncManager.deleteCloudDataForCurrentUser()
            if (cloudDelete.isFailure) {
                accountFeedback.value = AccountFeedbackState(
                    errorMessage = cloudDelete.exceptionOrNull()?.message
                        ?: "Could not remove cloud backup before deleting account.",
                )
                return@launch
            }
            val authDelete = authService.deleteCurrentAccount()
            accountFeedback.value = authDelete.fold(
                onSuccess = {
                    AccountFeedbackState(
                        statusMessage = "Cloud backup and account deleted. Local data remains on this device.",
                    )
                },
                onFailure = { error ->
                    AccountFeedbackState(
                        errorMessage = error.message ?: "Cloud backup removed, but account deletion failed.",
                    )
                },
            )
        }
    }

    fun clearStatusMessage() {
        statusMessage.update { null }
    }

    fun clearAccountMessages() {
        accountFeedback.update { it.copy(statusMessage = null, errorMessage = null) }
    }
}

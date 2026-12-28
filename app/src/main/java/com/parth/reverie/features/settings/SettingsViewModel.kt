package com.parth.reverie.features.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.parth.reverie.core.firebase.AdminAnalyticsRepository
import com.parth.reverie.core.firebase.CloudSyncManager
import com.parth.reverie.core.firebase.ProfileAvatarManager
import com.parth.reverie.core.firebase.RecentLoginRequiredException
import com.parth.reverie.core.firebase.ReverieAuthService
import com.parth.reverie.core.notifications.DailyReminderScheduler
import com.parth.reverie.domain.models.AuthAccountState
import com.parth.reverie.domain.models.GoalSelectionCodec
import com.parth.reverie.domain.models.MainIntention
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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val accountState: AuthAccountState = AuthAccountState(),
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val isSavingProfile: Boolean = false,
    val isAccountActionRunning: Boolean = false,
    val avatarPreviewPath: String? = null,
    val isPreparingAvatar: Boolean = false,
    val hasNotificationPermission: Boolean = true,
    val systemNotificationsEnabled: Boolean = true,
    val isAdmin: Boolean = false,
    val showReauthDialog: Boolean = false,
    val reauthErrorMessage: String? = null,
    val hasPasswordProvider: Boolean = false,
    val hasGoogleProvider: Boolean = false,
)

private data class SettingsFeedback(
    val isSavingProfile: Boolean = false,
    val isAccountActionRunning: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val avatarPreviewPath: String? = null,
    val isPreparingAvatar: Boolean = false,
    val showReauthDialog: Boolean = false,
    val reauthErrorMessage: String? = null,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    observePreferencesUseCase: ObservePreferencesUseCase,
    private val preferencesRepository: PreferencesRepository,
    private val saveUserProfileUseCase: SaveUserProfileUseCase,
    private val authService: ReverieAuthService,
    private val cloudSyncManager: CloudSyncManager,
    private val avatarManager: ProfileAvatarManager,
    private val dailyReminderScheduler: DailyReminderScheduler,
    private val adminAnalyticsRepository: AdminAnalyticsRepository,
) : ViewModel() {

    private val feedback = MutableStateFlow(SettingsFeedback())
    private val permissionTick = MutableStateFlow(0)
    private val isAdminFlow = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            authService.observeAuthState()
                .map { it.uid }
                .distinctUntilChanged()
                .collect { uid ->
                    isAdminFlow.value = if (uid.isNullOrBlank()) {
                        false
                    } else {
                        adminAnalyticsRepository.isCurrentUserVerifiedAdmin(forceRefreshToken = false)
                    }
                }
        }
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        observePreferencesUseCase(),
        authService.observeAuthState(),
        feedback,
        permissionTick,
        isAdminFlow,
    ) { prefs, account, fb, _, isAdmin ->
        SettingsUiState(
            preferences = prefs,
            accountState = account,
            statusMessage = fb.statusMessage,
            errorMessage = fb.errorMessage,
            isSavingProfile = fb.isSavingProfile,
            isAccountActionRunning = fb.isAccountActionRunning,
            avatarPreviewPath = fb.avatarPreviewPath,
            isPreparingAvatar = fb.isPreparingAvatar,
            hasNotificationPermission = dailyReminderScheduler.hasNotificationPermission(),
            systemNotificationsEnabled = dailyReminderScheduler.areSystemNotificationsEnabled(),
            isAdmin = isAdmin,
            showReauthDialog = fb.showReauthDialog,
            reauthErrorMessage = fb.reauthErrorMessage,
            hasPasswordProvider = authService.hasPasswordProvider(),
            hasGoogleProvider = authService.hasGoogleProvider(),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(
            accountState = authService.currentState,
            hasNotificationPermission = dailyReminderScheduler.hasNotificationPermission(),
            systemNotificationsEnabled = dailyReminderScheduler.areSystemNotificationsEnabled(),
            isAdmin = false,
            hasPasswordProvider = authService.hasPasswordProvider(),
            hasGoogleProvider = authService.hasGoogleProvider(),
        ),
    )

    fun refreshNotificationStatus() {
        permissionTick.update { it + 1 }
    }

    fun onAvatarSelected(uri: Uri) {
        val uid = authService.currentState.uid.orEmpty()
        viewModelScope.launch {
            feedback.update { it.copy(isPreparingAvatar = true, errorMessage = null, statusMessage = null) }
            val preview = avatarManager.preparePreviewFile(uri, uid)
            feedback.update {
                it.copy(
                    avatarPreviewPath = preview ?: it.avatarPreviewPath,
                    isPreparingAvatar = false,
                    errorMessage = if (preview == null) "Could not load that image. Please try another photo." else null,
                )
            }
        }
    }

    fun discardAvatarPreview() {
        feedback.update { it.copy(avatarPreviewPath = null) }
    }

    fun saveAvatarPreview(
        zoom: Float = 1f,
        offsetXFrac: Float = 0f,
        offsetYFrac: Float = 0f,
    ) {
        val preview = feedback.value.avatarPreviewPath ?: return
        val uid = authService.currentState.uid ?: return
        val currentPrefs = uiState.value.preferences
        viewModelScope.launch {
            feedback.update { it.copy(isSavingProfile = true, errorMessage = null, statusMessage = null) }
            avatarManager.cropAndSaveAvatar(
                previewPath = preview,
                uid = uid,
                zoom = zoom,
                offsetXFrac = offsetXFrac,
                offsetYFrac = offsetYFrac,
            ).fold(
                onSuccess = { saved ->
                    saveUserProfileUseCase(
                        displayName = currentPrefs.userName,
                        primaryIntentionId = currentPrefs.effectiveGoalIds.firstOrNull().orEmpty(),
                        customIntention = currentPrefs.customIntention,
                        selectedGoalIds = currentPrefs.effectiveGoalIds,
                        avatarUrl = saved.remoteUrl,
                        avatarLocalPath = saved.localPath,
                        email = authService.currentState.email,
                    )
                    feedback.update {
                        it.copy(
                            isSavingProfile = false,
                            avatarPreviewPath = null,
                            statusMessage = "Profile photo updated.",
                        )
                    }
                },
                onFailure = { error ->
                    feedback.update {
                        it.copy(
                            isSavingProfile = false,
                            errorMessage = error.message ?: "Could not save profile photo.",
                        )
                    }
                },
            )
        }
    }

    fun removeAvatar() {
        val uid = authService.currentState.uid.orEmpty()
        val currentPrefs = uiState.value.preferences
        viewModelScope.launch {
            feedback.update { it.copy(isSavingProfile = true, errorMessage = null, statusMessage = null) }
            avatarManager.deleteAvatar(uid, currentPrefs.avatarLocalPath)
            saveUserProfileUseCase(
                displayName = currentPrefs.userName,
                primaryIntentionId = currentPrefs.effectiveGoalIds.firstOrNull().orEmpty(),
                customIntention = currentPrefs.customIntention,
                selectedGoalIds = currentPrefs.effectiveGoalIds,
                clearAvatar = true,
                email = authService.currentState.email,
            )
            feedback.update {
                it.copy(
                    isSavingProfile = false,
                    avatarPreviewPath = null,
                    statusMessage = "Profile photo removed.",
                )
            }
        }
    }

    fun saveProfile(
        displayName: String,
        selectedGoalIds: List<String>,
        customIntention: String,
    ) {
        viewModelScope.launch {
            feedback.update { it.copy(isSavingProfile = true, errorMessage = null, statusMessage = null) }
            try {
                val cleanName = displayName.trim()
                val goals = GoalSelectionCodec.encode(selectedGoalIds).let { GoalSelectionCodec.decode(it) }
                if (cleanName.isNotEmpty()) {
                    authService.updateDisplayName(cleanName)
                }
                saveUserProfileUseCase(
                    displayName = cleanName,
                    primaryIntentionId = goals.firstOrNull().orEmpty(),
                    customIntention = customIntention.trim(),
                    selectedGoalIds = goals,
                    email = authService.currentState.email,
                )
                feedback.update {
                    it.copy(
                        isSavingProfile = false,
                        statusMessage = "Profile updated.",
                    )
                }
            } catch (e: Exception) {
                feedback.update {
                    it.copy(
                        isSavingProfile = false,
                        errorMessage = "Could not save changes. Please try again.",
                    )
                }
            }
        }
    }

    fun toggleGoalHelper(current: List<String>, goal: MainIntention): List<String> =
        GoalSelectionCodec.toggle(current, goal.id)

    fun setThemeMode(themeMode: ThemeMode) {
        viewModelScope.launch {
            preferencesRepository.setThemeMode(themeMode)
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        val current = uiState.value.preferences
        viewModelScope.launch {
            preferencesRepository.setNotificationsEnabled(enabled)
            if (enabled && current.dailyRemindersEnabled && dailyReminderScheduler.hasNotificationPermission()) {
                dailyReminderScheduler.scheduleDaily(current.reminderHour, current.reminderMinute)
            } else if (!enabled) {
                dailyReminderScheduler.cancelDaily()
            }
            refreshNotificationStatus()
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
            if (enabled && current.notificationsEnabled && dailyReminderScheduler.hasNotificationPermission()) {
                dailyReminderScheduler.scheduleDaily(current.reminderHour, current.reminderMinute)
            } else {
                dailyReminderScheduler.cancelDaily()
            }
            refreshNotificationStatus()
        }
    }

    fun setDailyReminderTime(hour: Int, minute: Int) {
        val current = uiState.value.preferences
        viewModelScope.launch {
            preferencesRepository.setDailyReminders(
                enabled = current.dailyRemindersEnabled,
                hour = hour,
                minute = minute,
            )
            if (current.notificationsEnabled && current.dailyRemindersEnabled && dailyReminderScheduler.hasNotificationPermission()) {
                dailyReminderScheduler.scheduleDaily(hour, minute)
            }
            feedback.update {
                it.copy(
                    statusMessage = null,
                    errorMessage = null,
                )
            }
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

    fun signOut() {
        viewModelScope.launch {
            feedback.update { it.copy(isAccountActionRunning = true, errorMessage = null, statusMessage = null) }
            cloudSyncManager.signOutCleanly()
            feedback.update { it.copy(isAccountActionRunning = false) }
        }
    }

    fun deleteAccount() {
        viewModelScope.launch {
            feedback.update {
                it.copy(
                    isAccountActionRunning = true,
                    errorMessage = null,
                    statusMessage = null,
                    reauthErrorMessage = null,
                )
            }
            val result = cloudSyncManager.deleteAccountAndAllData()
            feedback.update {
                result.fold(
                    onSuccess = { SettingsFeedback() },
                    onFailure = { err ->
                        if (err is RecentLoginRequiredException) {
                            it.copy(
                                isAccountActionRunning = false,
                                showReauthDialog = true,
                                reauthErrorMessage = null,
                            )
                        } else {
                            it.copy(
                                isAccountActionRunning = false,
                                errorMessage = err.message ?: "Could not delete your account right now.",
                            )
                        }
                    },
                )
            }
        }
    }

    fun reauthAndDeleteWithEmail(password: String) {
        viewModelScope.launch {
            feedback.update { it.copy(isAccountActionRunning = true, reauthErrorMessage = null, errorMessage = null) }
            val reauth = authService.reauthenticateWithEmail(password)
            if (reauth.isFailure) {
                feedback.update {
                    it.copy(
                        isAccountActionRunning = false,
                        reauthErrorMessage = reauth.exceptionOrNull()?.message
                            ?: "Could not verify your password. Please try again.",
                    )
                }
                return@launch
            }
            val result = cloudSyncManager.deleteAccountAndAllData()
            feedback.update {
                result.fold(
                    onSuccess = { SettingsFeedback() },
                    onFailure = { err ->
                        it.copy(
                            isAccountActionRunning = false,
                            showReauthDialog = err is RecentLoginRequiredException,
                            reauthErrorMessage = if (err is RecentLoginRequiredException) err.message else null,
                            errorMessage = if (err !is RecentLoginRequiredException) {
                                err.message ?: "Could not delete your account right now."
                            } else {
                                null
                            },
                        )
                    },
                )
            }
        }
    }

    fun reauthAndDeleteWithGoogleIdToken(idToken: String) {
        viewModelScope.launch {
            feedback.update { it.copy(isAccountActionRunning = true, reauthErrorMessage = null, errorMessage = null) }
            val reauth = authService.reauthenticateWithGoogleIdToken(idToken)
            if (reauth.isFailure) {
                feedback.update {
                    it.copy(
                        isAccountActionRunning = false,
                        reauthErrorMessage = reauth.exceptionOrNull()?.message
                            ?: "Google verification failed. Please try again.",
                    )
                }
                return@launch
            }
            val result = cloudSyncManager.deleteAccountAndAllData()
            feedback.update {
                result.fold(
                    onSuccess = { SettingsFeedback() },
                    onFailure = { err ->
                        it.copy(
                            isAccountActionRunning = false,
                            showReauthDialog = err is RecentLoginRequiredException,
                            reauthErrorMessage = if (err is RecentLoginRequiredException) err.message else null,
                            errorMessage = if (err !is RecentLoginRequiredException) {
                                err.message ?: "Could not delete your account right now."
                            } else {
                                null
                            },
                        )
                    },
                )
            }
        }
    }

    fun onGoogleReauthError(message: String) {
        feedback.update { it.copy(isAccountActionRunning = false, reauthErrorMessage = message) }
    }

    fun dismissReauthDialog() {
        feedback.update { it.copy(showReauthDialog = false, reauthErrorMessage = null) }
    }

    fun clearStatusMessage() {
        feedback.update { it.copy(statusMessage = null, errorMessage = null) }
    }
}

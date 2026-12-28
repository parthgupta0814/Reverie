package com.parth.reverie

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.parth.reverie.core.firebase.ActivityTracker
import com.parth.reverie.core.firebase.CloudSyncManager
import com.parth.reverie.core.firebase.ReverieAuthService
import com.parth.reverie.domain.models.ThemeMode
import com.parth.reverie.domain.repositories.PreferencesRepository
import com.parth.reverie.domain.usecases.ObservePreferencesUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface MainUiState {
    data object Loading : MainUiState
    data class Ready(
        val isAuthenticated: Boolean,
        val onboardingCompleted: Boolean,
        val notificationPermissionPrompted: Boolean,
        val themeMode: ThemeMode,
        val uid: String? = null,
        val isRestoringAccountData: Boolean = false,
    ) : MainUiState
}

@HiltViewModel
class MainViewModel @Inject constructor(
    observePreferencesUseCase: ObservePreferencesUseCase,
    private val preferencesRepository: PreferencesRepository,
    authService: ReverieAuthService,
    private val cloudSyncManager: CloudSyncManager,
    private val activityTracker: ActivityTracker,
) : ViewModel() {

    private val authFlow = authService.observeAuthState()

    init {
        // Trigger automatic cloud sync on app start / account restoration when signed in
        viewModelScope.launch {
            authFlow
                .map { it.uid.takeIf { _ -> it.isSignedInAccount } }
                .distinctUntilChanged()
                .collect { uid ->
                    if (!uid.isNullOrBlank()) {
                        cloudSyncManager.syncAfterAuthentication()
                        activityTracker.trackAppForegroundAsync()
                    }
                }
        }
    }

    val uiState: StateFlow<MainUiState> = combine(
        authFlow,
        observePreferencesUseCase(),
        cloudSyncManager.isRestoringAccountData,
    ) { account, prefs, isRestoring ->
        val signedIn = account.isSignedInAccount
        val completedForCurrentUser = signedIn && prefs.onboardingCompleted &&
            (prefs.onboardingCompletedForUid.isBlank() || prefs.onboardingCompletedForUid == account.uid)
        MainUiState.Ready(
            isAuthenticated = signedIn,
            onboardingCompleted = completedForCurrentUser,
            notificationPermissionPrompted = prefs.notificationPermissionPrompted,
            themeMode = prefs.themeMode,
            uid = account.uid,
            isRestoringAccountData = signedIn && isRestoring,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState.Loading,
    )

    fun recordForegroundSession() {
        activityTracker.trackAppForegroundAsync()
    }

    fun markNotificationPermissionPrompted() {
        viewModelScope.launch {
            preferencesRepository.setNotificationPermissionPrompted(true)
        }
    }

    fun enableNotificationsIfGranted(granted: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setNotificationPermissionPrompted(true)
            preferencesRepository.setNotificationsEnabled(granted)
        }
    }
}

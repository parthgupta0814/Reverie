package com.parth.reverie.features.auth

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.parth.reverie.core.firebase.ActivityTracker
import com.parth.reverie.core.firebase.CloudSyncManager
import com.parth.reverie.core.firebase.GoogleCredentialHelper
import com.parth.reverie.core.firebase.GoogleSignInCancelledException
import com.parth.reverie.core.firebase.ReverieAuthService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class AuthMode {
    WELCOME,
    REGISTER,
    SIGN_IN,
    RESET_PASSWORD,
}

data class AuthUiState(
    val mode: AuthMode = AuthMode.WELCOME,
    val displayName: String = "",
    val email: String = "",
    val password: String = "",
    val isLoading: Boolean = false,
    val isGoogleLoading: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
)

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authService: ReverieAuthService,
    private val cloudSyncManager: CloudSyncManager,
    private val activityTracker: ActivityTracker,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun selectMode(mode: AuthMode) {
        _uiState.update { it.copy(mode = mode, errorMessage = null, infoMessage = null) }
    }

    fun onDisplayNameChanged(value: String) =
        _uiState.update { it.copy(displayName = value.take(60), errorMessage = null) }

    fun onEmailChanged(value: String) =
        _uiState.update { it.copy(email = value, errorMessage = null) }

    fun onPasswordChanged(value: String) =
        _uiState.update { it.copy(password = value, errorMessage = null) }

    fun continueWithGoogle(activityContext: Context) {
        if (_uiState.value.isLoading || _uiState.value.isGoogleLoading) return
        _uiState.update { it.copy(isGoogleLoading = true, errorMessage = null, infoMessage = null) }
        viewModelScope.launch {
            val tokenResult = GoogleCredentialHelper.requestGoogleIdToken(activityContext)
            tokenResult.fold(
                onSuccess = { idToken ->
                    val authResult = authService.signInWithGoogleIdToken(idToken)
                    authResult.fold(
                        onSuccess = {
                            // Restore existing user profile & data immediately (or initialize new user doc)
                            cloudSyncManager.syncAfterAuthentication()
                            activityTracker.trackLoginAsync()
                            _uiState.update { it.copy(isGoogleLoading = false) }
                        },
                        onFailure = { err ->
                            _uiState.update {
                                it.copy(
                                    isGoogleLoading = false,
                                    errorMessage = err.message ?: "Google Sign-In could not be completed.",
                                )
                            }
                        },
                    )
                },
                onFailure = { err ->
                    if (err is GoogleSignInCancelledException) {
                        _uiState.update { it.copy(isGoogleLoading = false) }
                    } else {
                        _uiState.update {
                            it.copy(
                                isGoogleLoading = false,
                                errorMessage = err.message ?: "Google Sign-In could not be completed.",
                            )
                        }
                    }
                },
            )
        }
    }

    fun submitEmailForm() {
        val current = _uiState.value
        if (current.isLoading || current.isGoogleLoading) return
        when (current.mode) {
            AuthMode.REGISTER -> registerWithEmail(current)
            AuthMode.SIGN_IN -> signInWithEmail(current)
            AuthMode.RESET_PASSWORD -> sendReset(current)
            AuthMode.WELCOME -> selectMode(AuthMode.REGISTER)
        }
    }

    private fun registerWithEmail(state: AuthUiState) {
        _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
        viewModelScope.launch {
            val result = authService.registerWithEmail(
                email = state.email,
                password = state.password,
                displayName = state.displayName,
            )
            result.onSuccess {
                cloudSyncManager.syncAfterAuthentication()
                activityTracker.trackLoginAsync()
                _uiState.update { it.copy(isLoading = false) }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = err.message ?: "Could not create your account.")
                }
            }
        }
    }

    private fun signInWithEmail(state: AuthUiState) {
        _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
        viewModelScope.launch {
            val result = authService.signInWithEmail(state.email, state.password)
            result.onSuccess {
                cloudSyncManager.syncAfterAuthentication()
                activityTracker.trackLoginAsync()
                _uiState.update { it.copy(isLoading = false) }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = err.message ?: "Could not sign in.")
                }
            }
        }
    }

    private fun sendReset(state: AuthUiState) {
        _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
        viewModelScope.launch {
            val result = authService.sendPasswordReset(state.email)
            result.onSuccess {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        infoMessage = "Password reset instructions have been sent to your email.",
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = err.message ?: "Could not send reset email.")
                }
            }
        }
    }
}

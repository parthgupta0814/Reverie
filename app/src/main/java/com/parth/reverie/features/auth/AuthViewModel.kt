package com.parth.reverie.features.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.parth.reverie.core.firebase.CloudSyncManager
import com.parth.reverie.core.firebase.ReverieAuthService
import com.parth.reverie.domain.models.AuthAccountState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class AuthMode {
    REGISTER,
    SIGN_IN,
    RESET_PASSWORD,
}

data class AuthUiState(
    val mode: AuthMode = AuthMode.REGISTER,
    val accountState: AuthAccountState = AuthAccountState(),
    val displayName: String = "",
    val email: String = "",
    val password: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val authCompleted: Boolean = false,
)

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authService: ReverieAuthService,
    private val cloudSyncManager: CloudSyncManager,
) : ViewModel() {

    private val formState = MutableStateFlow(AuthUiState())

    val uiState: StateFlow<AuthUiState> = combine(
        formState,
        authService.observeAuthState(),
    ) { form, account ->
        form.copy(accountState = account)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AuthUiState(accountState = authService.currentState),
    )

    fun selectMode(mode: AuthMode) {
        formState.update { it.copy(mode = mode, errorMessage = null, infoMessage = null) }
    }

    fun onDisplayNameChanged(value: String) = formState.update { it.copy(displayName = value, errorMessage = null) }
    fun onEmailChanged(value: String) = formState.update { it.copy(email = value, errorMessage = null) }
    fun onPasswordChanged(value: String) = formState.update { it.copy(password = value, errorMessage = null) }

    fun submit() {
        val current = formState.value
        when (current.mode) {
            AuthMode.REGISTER -> registerOrLink(current)
            AuthMode.SIGN_IN -> signIn(current)
            AuthMode.RESET_PASSWORD -> sendReset(current)
        }
    }

    private fun registerOrLink(state: AuthUiState) {
        formState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
        viewModelScope.launch {
            val result = authService.registerOrLinkWithEmail(
                email = state.email,
                password = state.password,
                displayName = state.displayName,
            )
            result.onSuccess { outcome ->
                // Kick off initial cloud backup right after authentication / guest migration
                cloudSyncManager.syncNow()
                formState.update {
                    it.copy(
                        isLoading = false,
                        infoMessage = if (outcome.preservedGuestUid) {
                            "Guest account linked — all local data preserved."
                        } else {
                            "Account created and cloud backup started."
                        },
                        authCompleted = true,
                    )
                }
            }.onFailure { err ->
                formState.update {
                    it.copy(isLoading = false, errorMessage = err.message ?: "Could not create account.")
                }
            }
        }
    }

    private fun signIn(state: AuthUiState) {
        formState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
        viewModelScope.launch {
            val result = authService.signInWithEmail(state.email, state.password)
            result.onSuccess {
                cloudSyncManager.syncNow()
                formState.update { it.copy(isLoading = false, authCompleted = true) }
            }.onFailure { err ->
                formState.update {
                    it.copy(isLoading = false, errorMessage = err.message ?: "Sign-in failed.")
                }
            }
        }
    }

    private fun sendReset(state: AuthUiState) {
        formState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
        viewModelScope.launch {
            val result = authService.sendPasswordReset(state.email)
            result.onSuccess {
                formState.update {
                    it.copy(
                        isLoading = false,
                        infoMessage = "Password reset email sent. Check your inbox.",
                    )
                }
            }.onFailure { err ->
                formState.update {
                    it.copy(isLoading = false, errorMessage = err.message ?: "Could not send reset email.")
                }
            }
        }
    }
}

package com.parth.reverie.features.onboarding

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.parth.reverie.core.firebase.ProfileAvatarManager
import com.parth.reverie.core.firebase.ReverieAuthService
import com.parth.reverie.domain.models.GoalSelectionCodec
import com.parth.reverie.domain.models.MainIntention
import com.parth.reverie.domain.usecases.CompleteOnboardingUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class OnboardingStep(val index: Int) {
    WELCOME(0),
    INTENTION(1),
    READY(2),
    ;

    val next: OnboardingStep?
        get() = entries.getOrNull(index + 1)

    val previous: OnboardingStep?
        get() = entries.getOrNull(index - 1)
}

data class OnboardingUiState(
    val currentStep: OnboardingStep = OnboardingStep.WELCOME,
    val nameInput: String = "",
    val selectedGoalIds: List<String> = emptyList(),
    val customIntentionInput: String = "",
    val avatarPreviewPath: String? = null,
    val isPreparingAvatar: Boolean = false,
    val isSaving: Boolean = false,
    val isCompleted: Boolean = false,
    val errorMessage: String? = null,
) {
    // Backward-compatible single selection accessor for existing tests/helpers
    val selectedIntention: MainIntention?
        get() = selectedGoalIds.firstOrNull()?.let { MainIntention.fromId(it) }

    val resolvedIntentionLabel: String
        get() {
            val custom = customIntentionInput.trim()
            val titles = GoalSelectionCodec.resolveTitles(selectedGoalIds)
            return when {
                custom.isNotEmpty() && titles.isNotEmpty() -> "${titles.filterNot { it == MainIntention.OTHER.title }.joinToString(" · ")}${if (titles.any { it != MainIntention.OTHER.title }) " · " else ""}$custom"
                custom.isNotEmpty() -> custom
                else -> titles.joinToString(" · ")
            }
        }

    val totalSteps: Int get() = OnboardingStep.entries.size
}

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val completeOnboardingUseCase: CompleteOnboardingUseCase,
    private val authService: ReverieAuthService? = null,
    private val avatarManager: ProfileAvatarManager? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        OnboardingUiState(
            nameInput = authService?.currentState?.displayName.orEmpty().take(60),
        ),
    )
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    fun onNameChanged(value: String) {
        _uiState.update { it.copy(nameInput = value.take(60), errorMessage = null) }
    }

    fun onAvatarSelected(uri: Uri) {
        val manager = avatarManager ?: return
        val uid = authService?.currentState?.uid.orEmpty()
        viewModelScope.launch {
            _uiState.update { it.copy(isPreparingAvatar = true, errorMessage = null) }
            val preview = manager.preparePreviewFile(uri, uid)
            _uiState.update {
                it.copy(
                    avatarPreviewPath = preview ?: it.avatarPreviewPath,
                    isPreparingAvatar = false,
                    errorMessage = if (preview == null) "Could not load that image. Please try another photo." else null,
                )
            }
        }
    }

    fun onRemoveAvatar() {
        _uiState.update { it.copy(avatarPreviewPath = null) }
    }

    fun onGoalToggled(goal: MainIntention) {
        _uiState.update { state ->
            val updated = GoalSelectionCodec.toggle(state.selectedGoalIds, goal.id)
            state.copy(
                selectedGoalIds = updated,
                errorMessage = null,
            )
        }
    }

    fun onIntentionSelected(intention: MainIntention) {
        onGoalToggled(intention)
    }

    fun onCustomIntentionChanged(value: String) {
        _uiState.update { state ->
            val updatedGoals = if (value.isNotBlank() && MainIntention.OTHER.id !in state.selectedGoalIds) {
                state.selectedGoalIds + MainIntention.OTHER.id
            } else {
                state.selectedGoalIds
            }
            state.copy(
                customIntentionInput = value.take(120),
                selectedGoalIds = updatedGoals,
                errorMessage = null,
            )
        }
    }

    fun onNextStep() {
        _uiState.update { state ->
            val next = state.currentStep.next ?: return@update state
            state.copy(currentStep = next, errorMessage = null)
        }
    }

    fun onSkipCurrentStep() {
        _uiState.update { state ->
            when (state.currentStep) {
                OnboardingStep.WELCOME -> state.copy(
                    nameInput = "",
                    avatarPreviewPath = null,
                    currentStep = OnboardingStep.INTENTION,
                    errorMessage = null,
                )
                OnboardingStep.INTENTION -> state.copy(
                    selectedGoalIds = emptyList(),
                    customIntentionInput = "",
                    currentStep = OnboardingStep.READY,
                    errorMessage = null,
                )
                OnboardingStep.READY -> state
            }
        }
    }

    fun onPreviousStep(): Boolean {
        val current = _uiState.value.currentStep
        val previous = current.previous ?: return false
        _uiState.update { it.copy(currentStep = previous, errorMessage = null) }
        return true
    }

    fun onCompleteOnboarding() {
        val current = _uiState.value
        if (current.isSaving || current.isCompleted) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            try {
                val account = authService?.currentState
                val uid = account?.uid.orEmpty()
                var localAvatar: String? = null
                var remoteAvatar: String? = null

                if (!current.avatarPreviewPath.isNullOrBlank() && avatarManager != null && uid.isNotBlank()) {
                    avatarManager.saveAndUploadAvatar(current.avatarPreviewPath, uid).onSuccess { saved ->
                        localAvatar = saved.localPath
                        remoteAvatar = saved.remoteUrl
                    }
                }

                val cleanName = current.nameInput.trim()
                if (cleanName.isNotEmpty()) {
                    authService?.updateDisplayName(cleanName)
                }

                completeOnboardingUseCase(
                    displayName = cleanName,
                    primaryIntentionId = current.selectedGoalIds.firstOrNull().orEmpty(),
                    customIntention = current.customIntentionInput.trim(),
                    selectedGoalIds = current.selectedGoalIds,
                    avatarUrl = remoteAvatar,
                    avatarLocalPath = localAvatar,
                    email = account?.email,
                    uid = uid,
                )
                _uiState.update { it.copy(isSaving = false, isCompleted = true) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = "Could not save your profile right now. Please try again.",
                    )
                }
            }
        }
    }
}

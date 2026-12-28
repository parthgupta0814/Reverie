package com.parth.reverie.features.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
    val selectedIntention: MainIntention? = null,
    val customIntentionInput: String = "",
    val isSaving: Boolean = false,
    val isCompleted: Boolean = false,
    val errorMessage: String? = null,
) {
    val resolvedIntentionLabel: String
        get() {
            val custom = customIntentionInput.trim()
            if (custom.isNotEmpty()) return custom
            return selectedIntention?.title.orEmpty()
        }

    val totalSteps: Int get() = OnboardingStep.entries.size
}

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val completeOnboardingUseCase: CompleteOnboardingUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    fun onNameChanged(value: String) {
        _uiState.update { it.copy(nameInput = value.take(60), errorMessage = null) }
    }

    fun onIntentionSelected(intention: MainIntention) {
        _uiState.update { state ->
            val nextCustom = if (intention == MainIntention.OTHER) state.customIntentionInput else ""
            state.copy(
                selectedIntention = intention,
                customIntentionInput = nextCustom,
                errorMessage = null,
            )
        }
    }

    fun onCustomIntentionChanged(value: String) {
        _uiState.update { state ->
            state.copy(
                customIntentionInput = value.take(120),
                selectedIntention = if (value.isNotBlank() && state.selectedIntention == null) {
                    MainIntention.OTHER
                } else {
                    state.selectedIntention
                },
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
                    currentStep = OnboardingStep.INTENTION,
                    errorMessage = null,
                )
                OnboardingStep.INTENTION -> state.copy(
                    selectedIntention = null,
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
                completeOnboardingUseCase(
                    displayName = current.nameInput.trim(),
                    primaryIntentionId = current.selectedIntention?.id.orEmpty(),
                    customIntention = current.customIntentionInput.trim(),
                )
                _uiState.update { it.copy(isSaving = false, isCompleted = true) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = "Could not save your preferences locally. Please try again.",
                    )
                }
            }
        }
    }
}

package com.parth.reverie.features.rituals.focus

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.parth.reverie.core.audio.AudioPlaybackState
import com.parth.reverie.core.audio.FrequencyAudioEngine
import com.parth.reverie.core.common.DateUtils
import com.parth.reverie.core.common.TimeProvider
import com.parth.reverie.domain.models.Ritual
import com.parth.reverie.domain.models.RitualEntry
import com.parth.reverie.domain.models.RitualSession
import com.parth.reverie.domain.models.SessionStatus
import com.parth.reverie.domain.models.sessionPlans
import com.parth.reverie.domain.repositories.RitualRepository
import com.parth.reverie.domain.usecases.SubmitRitualRepetitionUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class FocusModeUiState(
    val isLoading: Boolean = true,
    val ritual: Ritual? = null,
    val session: RitualSession? = null,
    val entries: List<RitualEntry> = emptyList(),
    val affirmationText: String = "",
    val sessionName: String = "",
    val draftText: String = "",
    val completedRepetitions: Int = 0,
    val targetRepetitions: Int = 3,
    val isPaused: Boolean = false,
    val isCompleted: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val isAudioPlaying: Boolean = false,
    val validationHint: String? = null,
    val errorMessage: String? = null,
    val lastHapticEventId: Long = 0L,
) {
    val remainingRepetitions: Int
        get() = (targetRepetitions - completedRepetitions).coerceAtLeast(0)

    val progressFraction: Float
        get() = if (targetRepetitions <= 0) 0f else (completedRepetitions.toFloat() / targetRepetitions).coerceIn(0f, 1f)

    val progressPercent: Int
        get() = (progressFraction * 100f).toInt().coerceIn(0, 100)
}

@HiltViewModel
class RitualFocusViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val ritualRepository: RitualRepository,
    private val submitRitualRepetitionUseCase: SubmitRitualRepetitionUseCase,
    private val timeProvider: TimeProvider,
    private val audioEngine: FrequencyAudioEngine,
) : ViewModel() {

    private val ritualId: Long = savedStateHandle.get<Long>("ritualId")
        ?: savedStateHandle.get<String>("ritualId")?.toLongOrNull()
        ?: -1L
    private val sessionIndex: Int = savedStateHandle.get<Int>("sessionIndex")
        ?: savedStateHandle.get<String>("sessionIndex")?.toIntOrNull()
        ?: 0

    private val todayIso = DateUtils.formatIsoDate(timeProvider.today())
    private var draftSaveJob: Job? = null
    private var activeSessionId: Long? = null

    private val _uiState = MutableStateFlow(FocusModeUiState())
    val uiState: StateFlow<FocusModeUiState> = _uiState.asStateFlow()

    init {
        loadSession()
        observeAudio()
    }

    private fun observeAudio() {
        viewModelScope.launch {
            audioEngine.state.collect { audio ->
                _uiState.update { it.copy(isAudioPlaying = audio.playbackState == AudioPlaybackState.PLAYING) }
            }
        }
    }

    private fun loadSession() {
        viewModelScope.launch {
            val ritual = ritualRepository.getRitualById(ritualId)
            if (ritual == null) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "This ritual could not be found.",
                    )
                }
                return@launch
            }

            val session = ritualRepository.getOrCreateSession(
                ritual = ritual,
                dateIso = todayIso,
                sessionIndex = sessionIndex,
            )
            activeSessionId = session.id
            val entries = ritualRepository.observeEntriesForSession(session.id).first()
            val plan = ritual.sessionPlans().firstOrNull { it.index == sessionIndex }

            _uiState.update {
                it.copy(
                    isLoading = false,
                    ritual = ritual,
                    session = session,
                    entries = entries,
                    affirmationText = session.affirmationSnapshot.ifBlank { ritual.affirmationText },
                    sessionName = session.sessionName.ifBlank { plan?.name ?: "Session" },
                    draftText = session.draftText,
                    completedRepetitions = session.completedRepetitions,
                    targetRepetitions = session.targetRepetitions,
                    isPaused = session.status == SessionStatus.PAUSED,
                    isCompleted = session.status == SessionStatus.COMPLETED,
                    errorMessage = null,
                )
            }
        }
    }

    fun onDraftChanged(value: String) {
        _uiState.update { it.copy(draftText = value, validationHint = null) }
        draftSaveJob?.cancel()
        val sessionId = activeSessionId ?: return
        draftSaveJob = viewModelScope.launch {
            delay(350L)
            ritualRepository.saveSessionDraft(sessionId, value)
        }
    }

    fun flushDraftNow() {
        val sessionId = activeSessionId ?: return
        val currentDraft = _uiState.value.draftText
        draftSaveJob?.cancel()
        viewModelScope.launch {
            ritualRepository.saveSessionDraft(sessionId, currentDraft)
        }
    }

    fun onSubmitRepetition() {
        val current = _uiState.value
        val sessionId = activeSessionId ?: return
        if (current.isPaused || current.isCompleted) return

        val cleaned = current.draftText.trim()
        if (cleaned.isEmpty()) {
            _uiState.update { it.copy(validationHint = "Write the repetition before saving.") }
            return
        }

        draftSaveJob?.cancel()
        viewModelScope.launch {
            val prompt = current.ritual?.promptText.orEmpty().ifBlank { current.affirmationText }
            val updated = submitRitualRepetitionUseCase(
                sessionId = sessionId,
                promptText = prompt,
                responseText = cleaned,
            ) ?: return@launch

            val updatedEntries = ritualRepository.observeEntriesForSession(sessionId).first()
            _uiState.update {
                it.copy(
                    session = updated,
                    entries = updatedEntries,
                    draftText = "",
                    completedRepetitions = updated.completedRepetitions,
                    targetRepetitions = updated.targetRepetitions,
                    isCompleted = updated.status == SessionStatus.COMPLETED,
                    isPaused = updated.status == SessionStatus.PAUSED,
                    validationHint = null,
                    lastHapticEventId = it.lastHapticEventId + 1L,
                )
            }
        }
    }

    fun onUpdateAffirmation(newAffirmation: String) {
        val cleaned = newAffirmation.trim()
        if (cleaned.isEmpty()) return
        val sessionId = activeSessionId
        viewModelScope.launch {
            ritualRepository.updateRitualAffirmation(ritualId, cleaned)
            if (sessionId != null) {
                ritualRepository.updateSessionAffirmation(sessionId, cleaned)
            }
            _uiState.update { it.copy(affirmationText = cleaned) }
        }
    }

    fun onTogglePause() {
        val sessionId = activeSessionId ?: return
        val current = _uiState.value
        if (current.isCompleted) return
        val nextPaused = !current.isPaused
        flushDraftNow()
        viewModelScope.launch {
            val status = if (nextPaused) SessionStatus.PAUSED else SessionStatus.IN_PROGRESS
            ritualRepository.updateSessionStatus(sessionId, status)
            _uiState.update { it.copy(isPaused = nextPaused) }
        }
    }

    fun onToggleHaptics() {
        _uiState.update { it.copy(hapticsEnabled = !it.hapticsEnabled) }
    }

    fun onToggleAudio() {
        if (audioEngine.state.value.playbackState == AudioPlaybackState.PLAYING) {
            audioEngine.pause()
        } else {
            audioEngine.play()
        }
    }

    override fun onCleared() {
        super.onCleared()
        flushDraftNow()
    }
}

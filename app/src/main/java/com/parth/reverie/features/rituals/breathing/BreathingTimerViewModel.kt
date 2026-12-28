package com.parth.reverie.features.rituals.breathing

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.parth.reverie.core.audio.BreathingAudioEngine
import com.parth.reverie.core.audio.BreathingVoiceGuide
import com.parth.reverie.domain.repositories.PreferencesRepository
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

enum class BreathingStatus {
    IDLE,
    RUNNING,
    PAUSED,
    COMPLETED,
}

data class BreathingTimerUiState(
    val selectedDurationMinutes: Int = 5,
    val status: BreathingStatus = BreathingStatus.IDLE,
    val remainingSeconds: Long = 5 * 60L,
    val phaseSnapshot: BreathingPhaseSnapshot = BreathingCycleCalculator.snapshotAtElapsedMs(0L),
    val animationsEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val voiceEnabled: Boolean = true,
    val musicVolume: Float = 0.65f,
    val voiceVolume: Float = 0.85f,
    val voiceAvailable: Boolean = true,
    val interruptedByAudioFocus: Boolean = false,
)

@HiltViewModel
class BreathingTimerViewModel @Inject constructor(
    private val audioEngine: BreathingAudioEngine,
    private val voiceGuide: BreathingVoiceGuide,
    private val preferencesRepository: PreferencesRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(BreathingTimerUiState())
    val uiState: StateFlow<BreathingTimerUiState> = _uiState.asStateFlow()

    private val transitionTracker = BreathingPhaseTransitionTracker()
    private var tickerJob: Job? = null
    private var accumulatedElapsedMs: Long = 0L
    private var lastStartedRealtimeMs: Long = 0L

    init {
        audioEngine.setOnFocusLostListener {
            pause(fromAudioFocusLoss = true)
        }
        voiceGuide.setOnSpeakingChangedListener { speaking ->
            audioEngine.setVoiceSpeaking(speaking)
        }
        viewModelScope.launch {
            val prefs = preferencesRepository.preferences.first()
            _uiState.update {
                it.copy(
                    musicEnabled = prefs.breathingMusicEnabled,
                    voiceEnabled = prefs.breathingVoiceEnabled,
                    musicVolume = prefs.breathingMusicVolume,
                    voiceVolume = prefs.breathingVoiceVolume,
                )
            }
            audioEngine.configure(
                enabled = prefs.breathingMusicEnabled,
                volume = prefs.breathingMusicVolume,
            )
            if (prefs.breathingVoiceEnabled) {
                voiceGuide.warmUp()
            }
        }
        viewModelScope.launch {
            voiceGuide.isAvailable.collect { available ->
                _uiState.update { it.copy(voiceAvailable = available) }
            }
        }
    }

    fun selectDuration(minutes: Int) {
        if (_uiState.value.status == BreathingStatus.RUNNING) return
        accumulatedElapsedMs = 0L
        transitionTracker.reset()
        _uiState.update {
            it.copy(
                selectedDurationMinutes = minutes,
                remainingSeconds = minutes * 60L,
                status = BreathingStatus.IDLE,
                phaseSnapshot = BreathingCycleCalculator.snapshotAtElapsedMs(0L),
                interruptedByAudioFocus = false,
            )
        }
    }

    fun toggleAnimations() {
        _uiState.update { it.copy(animationsEnabled = !it.animationsEnabled) }
    }

    fun setMusicEnabled(enabled: Boolean) {
        _uiState.update { it.copy(musicEnabled = enabled) }
        val state = _uiState.value
        audioEngine.configure(enabled = enabled, volume = state.musicVolume)
        if (state.status == BreathingStatus.RUNNING) {
            if (enabled) {
                audioEngine.start()
            } else {
                audioEngine.stop(gentle = false, releaseFocus = !state.voiceEnabled)
            }
        }
        persistAudioPreferences()
    }

    fun setMusicVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        _uiState.update { it.copy(musicVolume = clamped) }
        audioEngine.configure(enabled = _uiState.value.musicEnabled, volume = clamped)
        persistAudioPreferences()
    }

    fun setVoiceEnabled(enabled: Boolean) {
        _uiState.update { it.copy(voiceEnabled = enabled) }
        if (enabled) {
            voiceGuide.warmUp()
        } else {
            voiceGuide.stop()
        }
        persistAudioPreferences()
    }

    fun setVoiceVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        _uiState.update { it.copy(voiceVolume = clamped) }
        persistAudioPreferences()
    }

    fun startOrResume() {
        val current = _uiState.value
        if (current.status == BreathingStatus.RUNNING) return

        val isFreshStart = current.status == BreathingStatus.COMPLETED || current.status == BreathingStatus.IDLE
        if (isFreshStart) {
            accumulatedElapsedMs = 0L
            transitionTracker.reset()
        }

        lastStartedRealtimeMs = SystemClock.elapsedRealtime()
        _uiState.update { it.copy(status = BreathingStatus.RUNNING, interruptedByAudioFocus = false) }

        audioEngine.configure(enabled = current.musicEnabled, volume = current.musicVolume)
        if (current.musicEnabled) {
            audioEngine.start()
        } else if (current.voiceEnabled) {
            audioEngine.requestSessionFocus()
        }

        if (current.voiceEnabled) {
            voiceGuide.warmUp()
        }

        val snapshot = BreathingCycleCalculator.snapshotAtElapsedMs(accumulatedElapsedMs)
        _uiState.update { it.copy(phaseSnapshot = snapshot) }
        if (isFreshStart) {
            val entered = transitionTracker.onSnapshot(snapshot)
            if (entered != null && current.voiceEnabled) {
                voiceGuide.speakCue(entered.spokenInstruction, current.voiceVolume)
            }
        } else {
            // Resuming mid-phase: re-sync silently, then speak immediately when the next phase begins
            transitionTracker.syncSilently(snapshot)
        }

        startTicker()
    }

    fun pause(fromAudioFocusLoss: Boolean = false) {
        if (_uiState.value.status != BreathingStatus.RUNNING) return
        accumulatedElapsedMs += (SystemClock.elapsedRealtime() - lastStartedRealtimeMs).coerceAtLeast(0L)
        val totalMs = _uiState.value.selectedDurationMinutes * 60_000L
        val remainingMs = (totalMs - accumulatedElapsedMs).coerceAtLeast(0L)
        val snapshot = BreathingCycleCalculator.snapshotAtElapsedMs(accumulatedElapsedMs)
        tickerJob?.cancel()
        voiceGuide.stop()
        audioEngine.stop(gentle = false, releaseFocus = true)
        _uiState.update {
            it.copy(
                status = BreathingStatus.PAUSED,
                remainingSeconds = (remainingMs + 999L) / 1000L,
                phaseSnapshot = snapshot,
                interruptedByAudioFocus = fromAudioFocusLoss,
            )
        }
    }

    fun stop(gentleFade: Boolean = false) {
        tickerJob?.cancel()
        accumulatedElapsedMs = 0L
        transitionTracker.reset()
        voiceGuide.stop()
        audioEngine.stop(gentle = gentleFade, releaseFocus = true)
        val resetSec = _uiState.value.selectedDurationMinutes * 60L
        _uiState.update {
            it.copy(
                status = BreathingStatus.IDLE,
                remainingSeconds = resetSec,
                phaseSnapshot = BreathingCycleCalculator.snapshotAtElapsedMs(0L),
                interruptedByAudioFocus = false,
            )
        }
    }

    fun onLifecyclePause() {
        // Pause cleanly when backgrounded or interrupted so audio never plays unexpectedly
        if (_uiState.value.status == BreathingStatus.RUNNING) {
            pause(fromAudioFocusLoss = false)
        } else {
            voiceGuide.stop()
        }
    }

    /**
     * Recalculates exact elapsed time using monotonic clock whenever the UI resumes.
     */
    fun syncFromLifecycle() {
        if (_uiState.value.status == BreathingStatus.RUNNING) {
            val elapsedMs = accumulatedElapsedMs + (SystemClock.elapsedRealtime() - lastStartedRealtimeMs).coerceAtLeast(0L)
            val snapshot = BreathingCycleCalculator.snapshotAtElapsedMs(elapsedMs)
            transitionTracker.syncSilently(snapshot)
            updateTick()
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (_uiState.value.status == BreathingStatus.RUNNING) {
                updateTick()
                delay(50L)
            }
        }
    }

    private fun updateTick() {
        val state = _uiState.value
        val totalMs = state.selectedDurationMinutes * 60_000L
        val elapsedMs = accumulatedElapsedMs + (SystemClock.elapsedRealtime() - lastStartedRealtimeMs).coerceAtLeast(0L)
        val remainingMs = (totalMs - elapsedMs).coerceAtLeast(0L)

        if (remainingMs <= 0L) {
            tickerJob?.cancel()
            accumulatedElapsedMs = 0L
            transitionTracker.reset()
            voiceGuide.stop()
            // Gentle 2.5s fade-out when the breathing session ends naturally!
            audioEngine.stop(gentle = true, releaseFocus = true)
            _uiState.update {
                it.copy(
                    status = BreathingStatus.COMPLETED,
                    remainingSeconds = 0L,
                    phaseSnapshot = BreathingCycleCalculator.snapshotAtElapsedMs(0L),
                    interruptedByAudioFocus = false,
                )
            }
        } else {
            val snapshot = BreathingCycleCalculator.snapshotAtElapsedMs(elapsedMs)
            val enteredPhase = transitionTracker.onSnapshot(snapshot)
            _uiState.update {
                it.copy(
                    remainingSeconds = (remainingMs + 999L) / 1000L,
                    phaseSnapshot = snapshot,
                )
            }
            if (enteredPhase != null && state.voiceEnabled) {
                voiceGuide.speakCue(enteredPhase.spokenInstruction, state.voiceVolume)
            }
        }
    }

    private fun persistAudioPreferences() {
        val state = _uiState.value
        viewModelScope.launch {
            preferencesRepository.setBreathingAudioPreferences(
                musicEnabled = state.musicEnabled,
                voiceEnabled = state.voiceEnabled,
                musicVolume = state.musicVolume,
                voiceVolume = state.voiceVolume,
            )
        }
    }

    fun releaseAudioResources() {
        tickerJob?.cancel()
        audioEngine.release()
        voiceGuide.release()
    }

    override fun onCleared() {
        super.onCleared()
        releaseAudioResources()
    }
}

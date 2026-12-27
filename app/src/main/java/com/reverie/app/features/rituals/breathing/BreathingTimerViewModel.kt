package com.reverie.app.features.rituals.breathing

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
)

@HiltViewModel
class BreathingTimerViewModel @Inject constructor() : ViewModel() {

    private val _uiState = MutableStateFlow(BreathingTimerUiState())
    val uiState: StateFlow<BreathingTimerUiState> = _uiState.asStateFlow()

    private var tickerJob: Job? = null
    private var accumulatedElapsedMs: Long = 0L
    private var lastStartedRealtimeMs: Long = 0L

    fun selectDuration(minutes: Int) {
        if (_uiState.value.status == BreathingStatus.RUNNING) return
        accumulatedElapsedMs = 0L
        _uiState.update {
            it.copy(
                selectedDurationMinutes = minutes,
                remainingSeconds = minutes * 60L,
                status = BreathingStatus.IDLE,
                phaseSnapshot = BreathingCycleCalculator.snapshotAtElapsedMs(0L),
            )
        }
    }

    fun toggleAnimations() {
        _uiState.update { it.copy(animationsEnabled = !it.animationsEnabled) }
    }

    fun startOrResume() {
        val status = _uiState.value.status
        if (status == BreathingStatus.RUNNING) return
        if (status == BreathingStatus.COMPLETED || status == BreathingStatus.IDLE) {
            accumulatedElapsedMs = 0L
        }
        lastStartedRealtimeMs = SystemClock.elapsedRealtime()
        _uiState.update { it.copy(status = BreathingStatus.RUNNING) }
        startTicker()
    }

    fun pause() {
        if (_uiState.value.status != BreathingStatus.RUNNING) return
        accumulatedElapsedMs += (SystemClock.elapsedRealtime() - lastStartedRealtimeMs).coerceAtLeast(0L)
        tickerJob?.cancel()
        _uiState.update { it.copy(status = BreathingStatus.PAUSED) }
    }

    fun stop() {
        tickerJob?.cancel()
        accumulatedElapsedMs = 0L
        val resetSec = _uiState.value.selectedDurationMinutes * 60L
        _uiState.update {
            it.copy(
                status = BreathingStatus.IDLE,
                remainingSeconds = resetSec,
                phaseSnapshot = BreathingCycleCalculator.snapshotAtElapsedMs(0L),
            )
        }
    }

    /**
     * Recalculates exact elapsed time using monotonic clock whenever the UI resumes from background.
     */
    fun syncFromLifecycle() {
        if (_uiState.value.status == BreathingStatus.RUNNING) {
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
        val totalMs = _uiState.value.selectedDurationMinutes * 60_000L
        val elapsedMs = accumulatedElapsedMs + (SystemClock.elapsedRealtime() - lastStartedRealtimeMs).coerceAtLeast(0L)
        val remainingMs = (totalMs - elapsedMs).coerceAtLeast(0L)

        if (remainingMs <= 0L) {
            tickerJob?.cancel()
            accumulatedElapsedMs = 0L
            _uiState.update {
                it.copy(
                    status = BreathingStatus.COMPLETED,
                    remainingSeconds = 0L,
                    phaseSnapshot = BreathingCycleCalculator.snapshotAtElapsedMs(0L),
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    remainingSeconds = (remainingMs + 999L) / 1000L,
                    phaseSnapshot = BreathingCycleCalculator.snapshotAtElapsedMs(elapsedMs),
                )
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        tickerJob?.cancel()
    }
}

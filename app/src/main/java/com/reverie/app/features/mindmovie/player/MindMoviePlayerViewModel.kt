package com.reverie.app.features.mindmovie.player

import android.os.SystemClock
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reverie.app.core.audio.MindMovieAudioMixer
import com.reverie.app.domain.models.MindMovieSlideItem
import com.reverie.app.domain.models.VisionBoard
import com.reverie.app.domain.repositories.VisionBoardRepository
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

data class MindMoviePlayerUiState(
    val isLoading: Boolean = true,
    val board: VisionBoard? = null,
    val slides: List<MindMovieSlideItem> = emptyList(),
    val position: PlaybackPosition = PlaybackPosition(0, 0L, 0L, 0L, 0L, finished = false),
    val isPlaying: Boolean = false,
    val repeatEnabled: Boolean = false,
    val controlsVisible: Boolean = true,
    val musicEnabled: Boolean = false,
) {
    val activeSlide: MindMovieSlideItem? get() = slides.getOrNull(position.slideIndex)
}

@HiltViewModel
class MindMoviePlayerViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val visionBoardRepository: VisionBoardRepository,
    private val audioMixer: MindMovieAudioMixer,
) : ViewModel() {

    private val boardId: Long = savedStateHandle.get<Long>("boardId")
        ?: savedStateHandle.get<String>("boardId")?.toLongOrNull()
        ?: -1L
    private val startIndex: Int = savedStateHandle.get<Int>("startIndex")
        ?: savedStateHandle.get<String>("startIndex")?.toIntOrNull()
        ?: 0

    private val _uiState = MutableStateFlow(MindMoviePlayerUiState())
    val uiState: StateFlow<MindMoviePlayerUiState> = _uiState.asStateFlow()

    private var windows: List<SlideTimingWindow> = emptyList()
    private var accumulatedElapsedMs: Long = 0L
    private var lastStartedRealtimeMs: Long = 0L
    private var lastTriggeredVoiceoverSlide: Int = -1
    private var tickerJob: Job? = null

    init {
        audioMixer.setOnFocusLostListener { pause() }
        loadBoard()
    }

    private fun loadBoard() {
        viewModelScope.launch {
            val detail = visionBoardRepository.observeBoardDetail(boardId).first()
            if (detail == null || detail.slides.isEmpty()) {
                _uiState.update { it.copy(isLoading = false, board = detail?.board, slides = emptyList()) }
                return@launch
            }
            windows = MindMovieTimelineCalculator.buildWindows(detail.slides.map { it.slide.durationSeconds })
            val initialElapsed = MindMovieTimelineCalculator.startMsForSlide(windows, startIndex)
            accumulatedElapsedMs = initialElapsed
            val initialPos = MindMovieTimelineCalculator.resolvePosition(
                windows = windows,
                elapsedMs = initialElapsed,
                repeat = detail.board.repeatEnabled,
            )
            _uiState.update {
                it.copy(
                    isLoading = false,
                    board = detail.board,
                    slides = detail.slides,
                    position = initialPos,
                    repeatEnabled = detail.board.repeatEnabled,
                    musicEnabled = detail.board.backgroundMusicEnabled && !detail.board.backgroundMusicPath.isNullOrBlank(),
                )
            }
            startBackgroundMusicIfEnabled(detail.board)
            startPlayback()
        }
    }

    private fun startBackgroundMusicIfEnabled(board: VisionBoard) {
        audioMixer.prepareAndStartBackgroundMusic(
            filePath = board.backgroundMusicPath,
            volume = board.backgroundMusicVolume,
            enabled = board.backgroundMusicEnabled && !board.backgroundMusicPath.isNullOrBlank(),
        )
    }

    fun startPlayback() {
        if (windows.isEmpty()) return
        if (_uiState.value.position.finished) {
            accumulatedElapsedMs = 0L
            lastTriggeredVoiceoverSlide = -1
        }
        lastStartedRealtimeMs = SystemClock.elapsedRealtime()
        _uiState.update { it.copy(isPlaying = true) }
        audioMixer.resumeMusicIfPrepared()
        audioMixer.resumeVoiceoverIfPrepared()
        triggerVoiceoverForCurrentSlideIfNeeded(_uiState.value.position.slideIndex)
        startTicker()
    }

    fun pause() {
        if (!_uiState.value.isPlaying) return
        accumulatedElapsedMs = currentTotalElapsedMs()
        tickerJob?.cancel()
        audioMixer.pauseAll()
        _uiState.update { it.copy(isPlaying = false) }
    }

    fun togglePlayPause() {
        if (_uiState.value.isPlaying) pause() else startPlayback()
    }

    fun nextSlide() {
        if (windows.isEmpty()) return
        val next = (_uiState.value.position.slideIndex + 1).coerceAtMost(windows.lastIndex)
        jumpToSlide(next)
    }

    fun previousSlide() {
        if (windows.isEmpty()) return
        val prev = (_uiState.value.position.slideIndex - 1).coerceAtLeast(0)
        jumpToSlide(prev)
    }

    fun skipToEndOrNext() {
        if (windows.isEmpty()) return
        val currentIdx = _uiState.value.position.slideIndex
        if (currentIdx < windows.lastIndex) {
            jumpToSlide(currentIdx + 1)
        } else if (_uiState.value.repeatEnabled) {
            jumpToSlide(0)
        } else {
            val endMs = windows.last().endMs
            accumulatedElapsedMs = endMs
            lastTriggeredVoiceoverSlide = -1
            tickerJob?.cancel()
            audioMixer.stopVoiceover()
            audioMixer.pauseAll()
            _uiState.update {
                it.copy(
                    isPlaying = false,
                    position = MindMovieTimelineCalculator.resolvePosition(windows, endMs, repeat = false),
                )
            }
        }
    }

    fun jumpToSlide(targetIndex: Int) {
        if (windows.isEmpty()) return
        val safeIdx = targetIndex.coerceIn(0, windows.lastIndex)
        val startMs = MindMovieTimelineCalculator.startMsForSlide(windows, safeIdx)
        accumulatedElapsedMs = startMs
        lastStartedRealtimeMs = SystemClock.elapsedRealtime()
        lastTriggeredVoiceoverSlide = -1
        audioMixer.stopVoiceover()

        val pos = MindMovieTimelineCalculator.resolvePosition(
            windows = windows,
            elapsedMs = startMs,
            repeat = _uiState.value.repeatEnabled,
        )
        _uiState.update { it.copy(position = pos) }
        if (_uiState.value.isPlaying) {
            triggerVoiceoverForCurrentSlideIfNeeded(safeIdx)
        }
    }

    fun toggleRepeat() {
        val next = !_uiState.value.repeatEnabled
        _uiState.update { it.copy(repeatEnabled = next) }
        val boardIdVal = _uiState.value.board?.id ?: return
        viewModelScope.launch {
            visionBoardRepository.updateBoardRepeat(boardIdVal, next)
        }
    }

    fun toggleControlsVisibility() {
        _uiState.update { it.copy(controlsVisible = !it.controlsVisible) }
    }

    fun onLifecyclePause() {
        pause()
    }

    fun stopAndRelease() {
        tickerJob?.cancel()
        audioMixer.releaseAll()
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (_uiState.value.isPlaying) {
                val elapsed = currentTotalElapsedMs()
                val pos = MindMovieTimelineCalculator.resolvePosition(
                    windows = windows,
                    elapsedMs = elapsed,
                    repeat = _uiState.value.repeatEnabled,
                )
                val previousSlide = _uiState.value.position.slideIndex
                _uiState.update { it.copy(position = pos) }

                if (pos.slideIndex != previousSlide) {
                    // Slide transitioned smoothly — trigger voiceover without restarting music!
                    lastTriggeredVoiceoverSlide = -1
                    audioMixer.stopVoiceover()
                    triggerVoiceoverForCurrentSlideIfNeeded(pos.slideIndex)
                }

                if (pos.finished) {
                    tickerJob?.cancel()
                    audioMixer.stopVoiceover()
                    audioMixer.pauseAll()
                    _uiState.update { it.copy(isPlaying = false) }
                    break
                }
                delay(50L)
            }
        }
    }

    private fun triggerVoiceoverForCurrentSlideIfNeeded(slideIndex: Int) {
        if (lastTriggeredVoiceoverSlide == slideIndex) return
        lastTriggeredVoiceoverSlide = slideIndex
        val voiceoverPath = _uiState.value.slides.getOrNull(slideIndex)?.voiceover?.filePath
        if (!voiceoverPath.isNullOrBlank()) {
            audioMixer.playVoiceover(voiceoverPath)
        }
    }

    private fun currentTotalElapsedMs(): Long =
        accumulatedElapsedMs + (SystemClock.elapsedRealtime() - lastStartedRealtimeMs).coerceAtLeast(0L)

    override fun onCleared() {
        super.onCleared()
        stopAndRelease()
    }
}

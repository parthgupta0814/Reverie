package com.parth.reverie.features.mindmovie.player

import android.os.SystemClock
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.parth.reverie.core.audio.MindMovieAudioMixer
import com.parth.reverie.domain.models.MindMovieOrientation
import com.parth.reverie.domain.models.MindMovieSlideItem
import com.parth.reverie.domain.models.VisionBoard
import com.parth.reverie.domain.repositories.VisionBoardRepository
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
    val orientation: MindMovieOrientation = MindMovieOrientation.LANDSCAPE,
) {
    val activeSlide: MindMovieSlideItem? get() = slides.getOrNull(position.slideIndex)
}

@HiltViewModel
class MindMoviePlayerViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val visionBoardRepository: VisionBoardRepository,
    private val audioMixer: MindMovieAudioMixer,
) : ViewModel() {

    private val boardId: Long = savedStateHandle.get<Long>("boardId")
        ?: savedStateHandle.get<String>("boardId")?.toLongOrNull()
        ?: -1L
    private val startIndex: Int = savedStateHandle.get<Int>("startIndex")
        ?: savedStateHandle.get<String>("startIndex")?.toIntOrNull()
        ?: 0
    private val initialOrientation: MindMovieOrientation = MindMovieOrientation.fromStorage(
        savedStateHandle.get<String>(KEY_SAVED_ORIENTATION)
            ?: savedStateHandle.get<String>("orientation"),
    )

    private val _uiState = MutableStateFlow(
        MindMoviePlayerUiState(orientation = initialOrientation),
    )
    val uiState: StateFlow<MindMoviePlayerUiState> = _uiState.asStateFlow()

    private var windows: List<SlideTimingWindow> = emptyList()
    private var accumulatedElapsedMs: Long = 0L
    private var lastStartedRealtimeMs: Long = 0L
    private var lastTriggeredVoiceoverSlide: Int = -1
    private var tickerJob: Job? = null
    private var autoHideJob: Job? = null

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
            val restoredElapsed = savedStateHandle.get<Long>(KEY_SAVED_ELAPSED_MS)
            val initialElapsed = if (restoredElapsed != null && restoredElapsed >= 0L) {
                restoredElapsed
            } else {
                MindMovieTimelineCalculator.startMsForSlide(windows, startIndex)
            }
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
                    controlsVisible = true,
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
            persistPlaybackProgress(0L)
        }
        lastStartedRealtimeMs = SystemClock.elapsedRealtime()
        _uiState.update { it.copy(isPlaying = true) }
        audioMixer.resumeMusicIfPrepared()
        audioMixer.resumeVoiceoverIfPrepared()
        triggerVoiceoverForCurrentSlideIfNeeded(_uiState.value.position.slideIndex)
        startTicker()
        scheduleAutoHideIfLandscape()
    }

    fun pause() {
        if (!_uiState.value.isPlaying) return
        accumulatedElapsedMs = currentTotalElapsedMs()
        persistPlaybackProgress(accumulatedElapsedMs)
        tickerJob?.cancel()
        autoHideJob?.cancel()
        audioMixer.pauseAll()
        _uiState.update { it.copy(isPlaying = false, controlsVisible = true) }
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
            persistPlaybackProgress(endMs)
            lastTriggeredVoiceoverSlide = -1
            tickerJob?.cancel()
            autoHideJob?.cancel()
            audioMixer.stopVoiceover()
            audioMixer.pauseAll()
            _uiState.update {
                it.copy(
                    isPlaying = false,
                    controlsVisible = true,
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
        persistPlaybackProgress(startMs)
        audioMixer.stopVoiceover()

        val pos = MindMovieTimelineCalculator.resolvePosition(
            windows = windows,
            elapsedMs = startMs,
            repeat = _uiState.value.repeatEnabled,
        )
        _uiState.update { it.copy(position = pos) }
        if (_uiState.value.isPlaying) {
            triggerVoiceoverForCurrentSlideIfNeeded(safeIdx)
            scheduleAutoHideIfLandscape()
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

    fun toggleOrientation() {
        setOrientation(_uiState.value.orientation.toggled)
    }

    fun setOrientation(target: MindMovieOrientation) {
        // Persist live playback position without pausing, resetting, or restarting audio!
        val liveElapsed = if (_uiState.value.isPlaying) currentTotalElapsedMs() else accumulatedElapsedMs
        persistPlaybackProgress(liveElapsed)
        savedStateHandle[KEY_SAVED_ORIENTATION] = target.storageValue
        _uiState.update {
            it.copy(
                orientation = target,
                controlsVisible = true,
            )
        }
        if (target == MindMovieOrientation.LANDSCAPE && _uiState.value.isPlaying) {
            scheduleAutoHideIfLandscape()
        } else {
            autoHideJob?.cancel()
        }
    }

    fun toggleControlsVisibility() {
        val nextVisible = !_uiState.value.controlsVisible
        _uiState.update { it.copy(controlsVisible = nextVisible) }
        if (nextVisible && _uiState.value.orientation == MindMovieOrientation.LANDSCAPE && _uiState.value.isPlaying) {
            scheduleAutoHideIfLandscape()
        } else {
            autoHideJob?.cancel()
        }
    }

    fun onLifecyclePause() {
        pause()
    }

    fun stopAndRelease() {
        tickerJob?.cancel()
        autoHideJob?.cancel()
        audioMixer.releaseAll()
    }

    private fun scheduleAutoHideIfLandscape() {
        autoHideJob?.cancel()
        if (_uiState.value.orientation != MindMovieOrientation.LANDSCAPE || !_uiState.value.isPlaying) return
        autoHideJob = viewModelScope.launch {
            delay(LANDSCAPE_CONTROLS_TIMEOUT_MS)
            if (_uiState.value.isPlaying && _uiState.value.orientation == MindMovieOrientation.LANDSCAPE) {
                _uiState.update { it.copy(controlsVisible = false) }
            }
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (_uiState.value.isPlaying) {
                val elapsed = currentTotalElapsedMs()
                persistPlaybackProgress(elapsed)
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
                    autoHideJob?.cancel()
                    audioMixer.stopVoiceover()
                    audioMixer.pauseAll()
                    _uiState.update { it.copy(isPlaying = false, controlsVisible = true) }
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

    private fun persistPlaybackProgress(elapsedMs: Long) {
        savedStateHandle[KEY_SAVED_ELAPSED_MS] = elapsedMs.coerceAtLeast(0L)
    }

    private fun currentTotalElapsedMs(): Long =
        accumulatedElapsedMs + (SystemClock.elapsedRealtime() - lastStartedRealtimeMs).coerceAtLeast(0L)

    override fun onCleared() {
        super.onCleared()
        stopAndRelease()
    }

    companion object {
        const val KEY_SAVED_ELAPSED_MS = "saved_elapsed_ms"
        const val KEY_SAVED_ORIENTATION = "saved_orientation"
        private const val LANDSCAPE_CONTROLS_TIMEOUT_MS = 3_500L
    }
}

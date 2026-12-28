package com.parth.reverie.features.mindmovie.editor

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.parth.reverie.core.audio.MindMovieAudioMixer
import com.parth.reverie.core.audio.VoiceoverRecorder
import com.parth.reverie.core.media.LocalMediaManager
import com.parth.reverie.domain.models.AudioRecording
import com.parth.reverie.domain.models.MindMovieSlideItem
import com.parth.reverie.domain.repositories.VisionBoardRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SlideEditorUiState(
    val boardId: Long = -1L,
    val slideId: Long = -1L,
    val slides: List<MindMovieSlideItem> = emptyList(),
    val imagePath: String? = null,
    val thumbnailPath: String? = null,
    val affirmationText: String = "",
    val caption: String = "",
    val durationSeconds: Int = 8,
    val voiceover: AudioRecording? = null,
    val isRecording: Boolean = false,
    val recordingElapsedMs: Long = 0L,
    val isPreviewingVoiceover: Boolean = false,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
    val isDeleted: Boolean = false,
    val statusMessage: String? = null,
) {
    val activeSlideIndex: Int get() = slides.indexOfFirst { it.slide.id == slideId }.coerceAtLeast(0)
}

@HiltViewModel
class SlideEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val visionBoardRepository: VisionBoardRepository,
    private val localMediaManager: LocalMediaManager,
    private val voiceoverRecorder: VoiceoverRecorder,
    private val audioMixer: MindMovieAudioMixer,
) : ViewModel() {

    private val boardId: Long = savedStateHandle.get<Long>("boardId")
        ?: savedStateHandle.get<String>("boardId")?.toLongOrNull()
        ?: -1L
    private val initialSlideId: Long = savedStateHandle.get<Long>("slideId")
        ?: savedStateHandle.get<String>("slideId")?.toLongOrNull()
        ?: -1L

    private val _uiState = MutableStateFlow(SlideEditorUiState(boardId = boardId, slideId = initialSlideId))
    val uiState: StateFlow<SlideEditorUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null
    private var loadedSlideId: Long = -1L

    init {
        viewModelScope.launch {
            visionBoardRepository.observeBoardDetail(boardId).collect { detail ->
                if (detail == null) {
                    _uiState.update { it.copy(isLoading = false) }
                    return@collect
                }
                val currentId = if (_uiState.value.slideId > 0L && detail.slides.any { it.slide.id == _uiState.value.slideId }) {
                    _uiState.value.slideId
                } else {
                    detail.slides.firstOrNull()?.slide?.id ?: -1L
                }
                val activeItem = detail.slides.firstOrNull { it.slide.id == currentId }

                if (activeItem != null && activeItem.slide.id != loadedSlideId) {
                    loadedSlideId = activeItem.slide.id
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            slides = detail.slides,
                            slideId = activeItem.slide.id,
                            imagePath = activeItem.slide.imagePath,
                            thumbnailPath = activeItem.slide.thumbnailPath,
                            affirmationText = activeItem.slide.affirmationText,
                            caption = activeItem.slide.caption,
                            durationSeconds = activeItem.slide.durationSeconds,
                            voiceover = activeItem.voiceover,
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            slides = detail.slides,
                            voiceover = activeItem?.voiceover ?: it.voiceover,
                        )
                    }
                }
            }
        }
    }

    fun selectSlide(targetSlideId: Long) {
        if (targetSlideId == _uiState.value.slideId) return
        stopVoiceoverPreview()
        if (_uiState.value.isRecording) cancelRecording()
        // Auto-save current edits before switching slides in the filmstrip
        saveCurrentDraftSilently()
        val item = _uiState.value.slides.firstOrNull { it.slide.id == targetSlideId } ?: return
        loadedSlideId = item.slide.id
        _uiState.update {
            it.copy(
                slideId = item.slide.id,
                imagePath = item.slide.imagePath,
                thumbnailPath = item.slide.thumbnailPath,
                affirmationText = item.slide.affirmationText,
                caption = item.slide.caption,
                durationSeconds = item.slide.durationSeconds,
                voiceover = item.voiceover,
                statusMessage = null,
            )
        }
    }

    fun onAffirmationChanged(value: String) {
        _uiState.update { it.copy(affirmationText = value.take(220), statusMessage = null) }
    }

    fun onDurationSelected(seconds: Int) {
        _uiState.update { it.copy(durationSeconds = seconds, statusMessage = null) }
    }

    fun replaceImage(uri: Uri) {
        viewModelScope.launch {
            val imported = localMediaManager.importVisionImage(uri)
            if (imported != null) {
                _uiState.update {
                    it.copy(
                        imagePath = imported.imagePath,
                        thumbnailPath = imported.thumbnailPath,
                        statusMessage = "Image updated",
                    )
                }
                saveCurrentDraftSilently()
            } else {
                _uiState.update { it.copy(statusMessage = "Could not load selected image") }
            }
        }
    }

    fun addSlidesFromPicker(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            var lastAdded = -1L
            uris.forEach { uri ->
                val imported = localMediaManager.importVisionImage(uri)
                if (imported != null) {
                    lastAdded = visionBoardRepository.addSlide(
                        boardId = boardId,
                        imagePath = imported.imagePath,
                        thumbnailPath = imported.thumbnailPath,
                    )
                }
            }
            if (lastAdded > 0L) {
                selectSlide(lastAdded)
            }
        }
    }

    fun saveAndClose() {
        val state = _uiState.value
        if (state.slideId <= 0L) return
        stopVoiceoverPreview()
        if (state.isRecording) stopRecordingAndAttach()
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            visionBoardRepository.updateSlide(
                slideId = state.slideId,
                imagePath = state.imagePath,
                thumbnailPath = state.thumbnailPath,
                affirmationText = state.affirmationText,
                caption = state.caption,
                durationSeconds = state.durationSeconds,
            )
            _uiState.update { it.copy(isSaving = false, isSaved = true) }
        }
    }

    fun deleteCurrentSlide() {
        val id = _uiState.value.slideId
        if (id <= 0L) return
        stopVoiceoverPreview()
        if (_uiState.value.isRecording) cancelRecording()
        viewModelScope.launch {
            visionBoardRepository.deleteSlide(id)
            _uiState.update { it.copy(isDeleted = true) }
        }
    }

    fun startRecording() {
        stopVoiceoverPreview()
        if (_uiState.value.isRecording) return
        voiceoverRecorder.startRecording()
            .onSuccess {
                _uiState.update { it.copy(isRecording = true, recordingElapsedMs = 0L, statusMessage = null) }
                timerJob?.cancel()
                timerJob = viewModelScope.launch {
                    while (_uiState.value.isRecording) {
                        _uiState.update { it.copy(recordingElapsedMs = voiceoverRecorder.currentDurationMs()) }
                        delay(100L)
                    }
                }
            }
            .onFailure {
                _uiState.update { it.copy(statusMessage = "Could not start microphone recording.") }
            }
    }

    fun stopRecordingAndAttach() {
        if (!_uiState.value.isRecording) return
        timerJob?.cancel()
        val slideId = _uiState.value.slideId
        voiceoverRecorder.stopRecording()
            .onSuccess { recorded ->
                _uiState.update { it.copy(isRecording = false, recordingElapsedMs = 0L) }
                viewModelScope.launch {
                    val saved = visionBoardRepository.attachVoiceover(
                        slideId = slideId,
                        filePath = recorded.filePath,
                        durationMs = recorded.durationMs,
                        title = "Slide Voiceover",
                    )
                    _uiState.update { it.copy(voiceover = saved, statusMessage = "Voiceover saved") }
                }
            }
            .onFailure {
                _uiState.update {
                    it.copy(
                        isRecording = false,
                        recordingElapsedMs = 0L,
                        statusMessage = "Recording was too short or interrupted.",
                    )
                }
            }
    }

    fun cancelRecording() {
        timerJob?.cancel()
        voiceoverRecorder.cancelRecording()
        _uiState.update { it.copy(isRecording = false, recordingElapsedMs = 0L) }
    }

    fun toggleVoiceoverPreview() {
        val voiceover = _uiState.value.voiceover ?: return
        if (_uiState.value.isPreviewingVoiceover) {
            stopVoiceoverPreview()
        } else {
            _uiState.update { it.copy(isPreviewingVoiceover = true) }
            audioMixer.playVoiceover(voiceover.filePath) {
                _uiState.update { it.copy(isPreviewingVoiceover = false) }
            }
        }
    }

    fun stopVoiceoverPreview() {
        if (_uiState.value.isPreviewingVoiceover) {
            audioMixer.stopVoiceover()
            _uiState.update { it.copy(isPreviewingVoiceover = false) }
        }
    }

    fun deleteVoiceover() {
        stopVoiceoverPreview()
        val slideId = _uiState.value.slideId
        if (slideId <= 0L) return
        viewModelScope.launch {
            visionBoardRepository.deleteVoiceover(slideId)
            _uiState.update { it.copy(voiceover = null, statusMessage = "Voiceover removed") }
        }
    }

    fun onPermissionDenied() {
        _uiState.update { it.copy(statusMessage = "Microphone permission is needed to record a voiceover.") }
    }

    fun onLifecyclePause() {
        stopVoiceoverPreview()
        if (_uiState.value.isRecording) {
            cancelRecording()
            _uiState.update { it.copy(statusMessage = "Recording stopped because the app moved to the background.") }
        }
    }

    private fun saveCurrentDraftSilently() {
        val state = _uiState.value
        if (state.slideId <= 0L) return
        viewModelScope.launch {
            visionBoardRepository.updateSlide(
                slideId = state.slideId,
                imagePath = state.imagePath,
                thumbnailPath = state.thumbnailPath,
                affirmationText = state.affirmationText,
                caption = state.caption,
                durationSeconds = state.durationSeconds,
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
        if (voiceoverRecorder.isRecording) voiceoverRecorder.cancelRecording()
        audioMixer.stopVoiceover()
    }
}

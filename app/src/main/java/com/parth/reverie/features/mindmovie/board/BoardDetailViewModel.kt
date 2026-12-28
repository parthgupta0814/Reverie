package com.parth.reverie.features.mindmovie.board

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.parth.reverie.core.audio.MindMovieAudioMixer
import com.parth.reverie.core.media.LocalMediaManager
import com.parth.reverie.domain.models.MindMovieOrientation
import com.parth.reverie.domain.models.VisionBoardDetail
import com.parth.reverie.domain.repositories.VisionBoardRepository
import com.parth.reverie.features.mindmovie.export.MindMovieExportState
import com.parth.reverie.features.mindmovie.export.MindMovieMp4Exporter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BoardDetailUiState(
    val detail: VisionBoardDetail? = null,
    val isLoading: Boolean = true,
    val isImportingMedia: Boolean = false,
    val isPreviewingMusic: Boolean = false,
    val isDeleted: Boolean = false,
    val statusMessage: String? = null,
    val exportState: MindMovieExportState = MindMovieExportState.Idle,
)

@HiltViewModel
class BoardDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val visionBoardRepository: VisionBoardRepository,
    private val localMediaManager: LocalMediaManager,
    private val audioMixer: MindMovieAudioMixer,
    private val mp4Exporter: MindMovieMp4Exporter,
) : ViewModel() {

    private val boardId: Long = savedStateHandle.get<Long>("boardId")
        ?: savedStateHandle.get<String>("boardId")?.toLongOrNull()
        ?: -1L

    private val isImporting = MutableStateFlow(false)
    private val isPreviewingMusic = MutableStateFlow(false)
    private val isDeleted = MutableStateFlow(false)
    private val statusMessage = MutableStateFlow<String?>(null)
    private val exportState = MutableStateFlow<MindMovieExportState>(MindMovieExportState.Idle)
    private var exportJob: Job? = null

    private val baseState = combine(
        visionBoardRepository.observeBoardDetail(boardId),
        isImporting,
        isPreviewingMusic,
        isDeleted,
        statusMessage,
    ) { detail, importing, previewing, deleted, msg ->
        BoardDetailUiState(
            detail = detail,
            isLoading = false,
            isImportingMedia = importing,
            isPreviewingMusic = previewing,
            isDeleted = deleted,
            statusMessage = msg,
        )
    }

    val uiState: StateFlow<BoardDetailUiState> = combine(
        baseState,
        exportState,
    ) { base, exp ->
        base.copy(exportState = exp)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BoardDetailUiState(isLoading = true),
    )

    fun importImages(uris: List<Uri>) {
        if (uris.isEmpty() || boardId <= 0L) return
        viewModelScope.launch {
            isImporting.value = true
            var added = 0
            try {
                uris.forEach { uri ->
                    val imported = localMediaManager.importVisionImage(uri)
                    if (imported != null) {
                        visionBoardRepository.addSlide(
                            boardId = boardId,
                            imagePath = imported.imagePath,
                            thumbnailPath = imported.thumbnailPath,
                        )
                        added++
                    }
                }
                statusMessage.value = if (added > 0) "Added $added slide(s)" else "Could not import selected image(s)"
            } finally {
                isImporting.value = false
            }
        }
    }

    fun addBlankSlide() {
        if (boardId <= 0L) return
        viewModelScope.launch {
            visionBoardRepository.addSlide(boardId = boardId, imagePath = null, thumbnailPath = null)
        }
    }

    fun moveSlide(fromIndex: Int, toIndex: Int) {
        val slides = uiState.value.detail?.slides ?: return
        if (fromIndex !in slides.indices || toIndex !in slides.indices || fromIndex == toIndex) return
        val mutable = slides.map { it.slide.id }.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        viewModelScope.launch {
            visionBoardRepository.reorderSlides(boardId, mutable)
        }
    }

    fun reorderSlidesByIds(orderedIds: List<Long>) {
        if (boardId <= 0L || orderedIds.isEmpty()) return
        viewModelScope.launch {
            visionBoardRepository.reorderSlides(boardId, orderedIds)
        }
    }

    fun deleteSlide(slideId: Long) {
        viewModelScope.launch {
            visionBoardRepository.deleteSlide(slideId)
        }
    }

    fun renameBoard(title: String, description: String) {
        val board = uiState.value.detail?.board ?: return
        if (title.isBlank()) return
        viewModelScope.launch {
            visionBoardRepository.updateBoard(board.copy(title = title.trim(), description = description.trim()))
        }
    }

    fun duplicateBoard() {
        if (boardId <= 0L) return
        viewModelScope.launch {
            visionBoardRepository.duplicateBoard(boardId)
            statusMessage.value = "Board duplicated"
        }
    }

    fun deleteBoard() {
        if (boardId <= 0L) return
        stopMusicPreview()
        viewModelScope.launch {
            visionBoardRepository.deleteBoard(boardId)
            isDeleted.value = true
        }
    }

    fun importBackgroundMusic(uri: Uri) {
        val board = uiState.value.detail?.board ?: return
        viewModelScope.launch {
            isImporting.value = true
            try {
                val imported = localMediaManager.importBackgroundMusic(uri)
                if (imported != null) {
                    visionBoardRepository.updateBoardMusic(
                        boardId = board.id,
                        musicPath = imported.filePath,
                        musicTitle = imported.displayTitle,
                        enabled = true,
                        volume = board.backgroundMusicVolume,
                    )
                    statusMessage.value = "Added \"${imported.displayTitle}\""
                } else {
                    statusMessage.value = "Could not load selected audio file"
                }
            } finally {
                isImporting.value = false
            }
        }
    }

    fun toggleMusicEnabled(enabled: Boolean) {
        val board = uiState.value.detail?.board ?: return
        if (!enabled) stopMusicPreview()
        viewModelScope.launch {
            visionBoardRepository.updateBoardMusic(
                boardId = board.id,
                musicPath = board.backgroundMusicPath,
                musicTitle = board.backgroundMusicTitle,
                enabled = enabled,
                volume = board.backgroundMusicVolume,
            )
        }
    }

    fun setMusicVolume(volume: Float) {
        val board = uiState.value.detail?.board ?: return
        audioMixer.setBackgroundMusicVolume(volume)
        viewModelScope.launch {
            visionBoardRepository.updateBoardMusic(
                boardId = board.id,
                musicPath = board.backgroundMusicPath,
                musicTitle = board.backgroundMusicTitle,
                enabled = board.backgroundMusicEnabled,
                volume = volume,
            )
        }
    }

    fun removeBackgroundMusic() {
        val board = uiState.value.detail?.board ?: return
        stopMusicPreview()
        viewModelScope.launch {
            visionBoardRepository.updateBoardMusic(
                boardId = board.id,
                musicPath = null,
                musicTitle = "",
                enabled = false,
                volume = board.backgroundMusicVolume,
            )
        }
    }

    fun toggleMusicPreview() {
        val board = uiState.value.detail?.board ?: return
        if (isPreviewingMusic.value) {
            stopMusicPreview()
        } else if (!board.backgroundMusicPath.isNullOrBlank()) {
            audioMixer.prepareAndStartBackgroundMusic(
                filePath = board.backgroundMusicPath,
                volume = board.backgroundMusicVolume,
                enabled = true,
            )
            isPreviewingMusic.value = true
        }
    }

    fun stopMusicPreview() {
        if (isPreviewingMusic.value) {
            audioMixer.stopBackgroundMusic()
            isPreviewingMusic.value = false
        }
    }

    fun toggleRepeat(enabled: Boolean) {
        if (boardId <= 0L) return
        viewModelScope.launch {
            visionBoardRepository.updateBoardRepeat(boardId, enabled)
        }
    }

    fun startExport(orientation: MindMovieOrientation) {
        val detail = uiState.value.detail ?: return
        if (detail.slides.isEmpty()) {
            exportState.value = MindMovieExportState.Error("Add at least one slide before exporting.")
            return
        }
        // Duplicate export guard
        if (exportJob?.isActive == true || exportState.value is MindMovieExportState.Exporting) {
            return
        }
        stopMusicPreview()
        exportState.value = MindMovieExportState.Exporting(
            progressPercent = 1,
            phaseLabel = "Preparing export...",
        )
        exportJob = viewModelScope.launch {
            val result = mp4Exporter.export(
                detail = detail,
                orientation = orientation,
                onProgress = { progress ->
                    exportState.value = progress
                },
            )
            exportState.value = result
        }
    }

    fun cancelExport() {
        mp4Exporter.requestCancel()
        exportJob?.cancel()
        exportJob = null
        exportState.value = MindMovieExportState.Cancelled
    }

    fun clearExportState() {
        if (exportState.value !is MindMovieExportState.Exporting) {
            exportState.value = MindMovieExportState.Idle
        }
    }

    fun clearStatus() {
        statusMessage.value = null
    }

    override fun onCleared() {
        super.onCleared()
        stopMusicPreview()
        mp4Exporter.requestCancel()
        exportJob?.cancel()
    }
}

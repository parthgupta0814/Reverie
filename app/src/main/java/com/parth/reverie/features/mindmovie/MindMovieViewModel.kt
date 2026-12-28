package com.parth.reverie.features.mindmovie

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.parth.reverie.domain.models.VisionBoard
import com.parth.reverie.domain.repositories.VisionBoardRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MindMovieUiState(
    val boards: List<VisionBoard> = emptyList(),
    val isLoading: Boolean = true,
    val lastCreatedBoardId: Long? = null,
    val statusMessage: String? = null,
)

@HiltViewModel
class MindMovieViewModel @Inject constructor(
    private val visionBoardRepository: VisionBoardRepository,
) : ViewModel() {

    private val lastCreatedBoardId = MutableStateFlow<Long?>(null)
    private val statusMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<MindMovieUiState> = combine(
        visionBoardRepository.observeBoards(),
        lastCreatedBoardId,
        statusMessage,
    ) { boards, createdId, msg ->
        MindMovieUiState(
            boards = boards,
            isLoading = false,
            lastCreatedBoardId = createdId,
            statusMessage = msg,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MindMovieUiState(isLoading = true),
    )

    fun createBoard(title: String, description: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val id = visionBoardRepository.createBoard(clean, description)
            lastCreatedBoardId.value = id
        }
    }

    fun renameBoard(board: VisionBoard, title: String, description: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            visionBoardRepository.updateBoard(board.copy(title = clean, description = description.trim()))
        }
    }

    fun duplicateBoard(boardId: Long) {
        viewModelScope.launch {
            visionBoardRepository.duplicateBoard(boardId)
            statusMessage.value = "Board duplicated"
        }
    }

    fun deleteBoard(boardId: Long) {
        viewModelScope.launch {
            visionBoardRepository.deleteBoard(boardId)
        }
    }

    fun consumeCreatedBoardId() {
        lastCreatedBoardId.value = null
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }
}

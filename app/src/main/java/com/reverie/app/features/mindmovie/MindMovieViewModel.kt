package com.reverie.app.features.mindmovie

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reverie.app.domain.models.VisionBoard
import com.reverie.app.domain.repositories.VisionBoardRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class MindMovieUiState(
    val boards: List<VisionBoard> = emptyList(),
    val isLoading: Boolean = true,
)

@HiltViewModel
class MindMovieViewModel @Inject constructor(
    visionBoardRepository: VisionBoardRepository,
) : ViewModel() {

    val uiState: StateFlow<MindMovieUiState> = visionBoardRepository.observeBoards()
        .map { boards -> MindMovieUiState(boards = boards, isLoading = false) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = MindMovieUiState(isLoading = true),
        )
}

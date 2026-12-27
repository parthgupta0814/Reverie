package com.reverie.app.features.journal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reverie.app.domain.models.JournalCategory
import com.reverie.app.domain.repositories.JournalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class JournalUiState(
    val categories: List<JournalCategory> = JournalCategory.entries,
    val entryCountByCategory: Map<String, Int> = emptyMap(),
    val isLoading: Boolean = true,
)

@HiltViewModel
class JournalViewModel @Inject constructor(
    journalRepository: JournalRepository,
) : ViewModel() {

    val uiState: StateFlow<JournalUiState> = journalRepository.observeEntries()
        .map { entries ->
            JournalUiState(
                categories = JournalCategory.entries,
                entryCountByCategory = entries.groupingBy { it.category }.eachCount(),
                isLoading = false,
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = JournalUiState(isLoading = true),
        )
}

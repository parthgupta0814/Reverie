package com.parth.reverie.features.journal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.parth.reverie.domain.models.JournalCategory
import com.parth.reverie.domain.models.JournalEntry
import com.parth.reverie.domain.repositories.JournalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class JournalUiState(
    val categories: List<JournalCategory> = JournalCategory.entries,
    val entryCountByCategory: Map<String, Int> = emptyMap(),
    val recentEntries: List<JournalEntry> = emptyList(),
    val drafts: List<JournalEntry> = emptyList(),
    val totalEntries: Int = 0,
    val isLoading: Boolean = true,
)

@HiltViewModel
class JournalViewModel @Inject constructor(
    journalRepository: JournalRepository,
) : ViewModel() {

    val uiState: StateFlow<JournalUiState> = combine(
        journalRepository.observeEntries(),
        journalRepository.observeDrafts(),
    ) { entries, drafts ->
        val countMap = entries
            .groupingBy { JournalCategory.fromId(it.category).id }
            .eachCount()
        JournalUiState(
            categories = JournalCategory.entries,
            entryCountByCategory = countMap,
            recentEntries = entries.take(6),
            drafts = drafts.take(3),
            totalEntries = entries.size,
            isLoading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = JournalUiState(isLoading = true),
    )
}

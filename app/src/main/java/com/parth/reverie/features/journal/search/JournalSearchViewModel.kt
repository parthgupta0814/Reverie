package com.parth.reverie.features.journal.search

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.parth.reverie.domain.models.JournalEntry
import com.parth.reverie.domain.models.JournalFilter
import com.parth.reverie.domain.models.JournalSortOrder
import com.parth.reverie.domain.repositories.JournalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import javax.inject.Inject

data class JournalSearchUiState(
    val filter: JournalFilter = JournalFilter(),
    val results: List<JournalEntry> = emptyList(),
    val isLoading: Boolean = true,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class JournalSearchViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val journalRepository: JournalRepository,
) : ViewModel() {

    private val initialCategory = savedStateHandle.get<String>("category")?.takeIf { it.isNotBlank() }
    private val initialDate = savedStateHandle.get<String>("dateIso")?.takeIf { it.isNotBlank() }

    private val filterFlow = MutableStateFlow(
        JournalFilter(
            categoryId = initialCategory,
            dateIso = initialDate,
        ),
    )

    val uiState: StateFlow<JournalSearchUiState> = filterFlow
        .flatMapLatest { filter ->
            journalRepository.searchEntries(
                query = filter.query,
                categoryId = filter.categoryId,
                emotionId = filter.emotionId,
                dateIso = filter.dateIso,
                sortOrder = filter.sortOrder,
            ).combine(MutableStateFlow(filter)) { entries, activeFilter ->
                JournalSearchUiState(
                    filter = activeFilter,
                    results = entries,
                    isLoading = false,
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = JournalSearchUiState(filter = filterFlow.value, isLoading = true),
        )

    fun onQueryChanged(query: String) {
        filterFlow.update { it.copy(query = query) }
    }

    fun toggleCategory(categoryId: String?) {
        filterFlow.update { current ->
            current.copy(categoryId = if (current.categoryId == categoryId) null else categoryId)
        }
    }

    fun toggleEmotion(emotionId: String?) {
        filterFlow.update { current ->
            current.copy(emotionId = if (current.emotionId == emotionId) null else emotionId)
        }
    }

    fun selectDate(date: LocalDate?) {
        filterFlow.update { it.copy(dateIso = date?.toString()) }
    }

    fun toggleSortOrder() {
        filterFlow.update { current ->
            val next = if (current.sortOrder == JournalSortOrder.NEWEST) {
                JournalSortOrder.OLDEST
            } else {
                JournalSortOrder.NEWEST
            }
            current.copy(sortOrder = next)
        }
    }

    fun clearFilters() {
        filterFlow.value = JournalFilter(sortOrder = filterFlow.value.sortOrder)
    }
}

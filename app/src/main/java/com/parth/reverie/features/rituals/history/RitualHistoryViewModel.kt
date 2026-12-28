package com.parth.reverie.features.rituals.history

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.parth.reverie.domain.models.Ritual
import com.parth.reverie.domain.models.RitualEntry
import com.parth.reverie.domain.models.RitualSession
import com.parth.reverie.domain.repositories.RitualRepository
import com.parth.reverie.domain.usecases.DeleteRitualUseCase
import com.parth.reverie.domain.usecases.SaveAndScheduleRitualUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RitualHistoryUiState(
    val allRituals: List<Ritual> = emptyList(),
    val selectedRitual: Ritual? = null,
    val sessions: List<RitualSession> = emptyList(),
    val entries: List<RitualEntry> = emptyList(),
    val isLoading: Boolean = true,
)

@HiltViewModel
class RitualHistoryViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val ritualRepository: RitualRepository,
    private val saveAndScheduleRitualUseCase: SaveAndScheduleRitualUseCase,
    private val deleteRitualUseCase: DeleteRitualUseCase,
) : ViewModel() {

    private val initialId: Long = savedStateHandle.get<Long>("ritualId")
        ?: savedStateHandle.get<String>("ritualId")?.toLongOrNull()
        ?: -1L

    private val selectedId = MutableStateFlow(initialId)

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<RitualHistoryUiState> = combine(
        ritualRepository.observeAllRituals(),
        selectedId,
    ) { rituals, currentId ->
        val resolvedId = if (currentId > 0L && rituals.any { it.id == currentId }) {
            currentId
        } else {
            rituals.firstOrNull()?.id ?: -1L
        }
        rituals to resolvedId
    }.flatMapLatest { (rituals, resolvedId) ->
        val selected = rituals.firstOrNull { it.id == resolvedId }
        if (resolvedId <= 0L || selected == null) {
            flowOf(
                RitualHistoryUiState(
                    allRituals = rituals,
                    selectedRitual = null,
                    isLoading = false,
                ),
            )
        } else {
            combine(
                ritualRepository.observeSessionsForRitual(resolvedId),
                ritualRepository.observeEntriesForRitual(resolvedId),
            ) { sessions, entries ->
                RitualHistoryUiState(
                    allRituals = rituals,
                    selectedRitual = selected,
                    sessions = sessions,
                    entries = entries,
                    isLoading = false,
                )
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RitualHistoryUiState(isLoading = true),
    )

    fun selectRitual(ritualId: Long) {
        selectedId.value = ritualId
    }

    fun toggleEnabled(ritual: Ritual) {
        viewModelScope.launch {
            saveAndScheduleRitualUseCase(ritual.copy(isEnabled = !ritual.isEnabled))
        }
    }

    fun deleteRitual(ritualId: Long) {
        viewModelScope.launch {
            deleteRitualUseCase(ritualId)
        }
    }
}

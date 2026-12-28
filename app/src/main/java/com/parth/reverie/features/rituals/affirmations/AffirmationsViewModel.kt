package com.parth.reverie.features.rituals.affirmations

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.parth.reverie.core.common.TimeProvider
import com.parth.reverie.domain.models.Affirmation
import com.parth.reverie.domain.repositories.AffirmationRepository
import com.parth.reverie.domain.usecases.EnsureDefaultRitualDataUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.abs

enum class AffirmationFilter(val label: String) {
    ALL("All"),
    FAVORITES("Favorites"),
    CUSTOM("Custom"),
}

data class AffirmationsUiState(
    val allAffirmations: List<Affirmation> = emptyList(),
    val filteredAffirmations: List<Affirmation> = emptyList(),
    val dailyAffirmation: Affirmation? = null,
    val selectedFilter: AffirmationFilter = AffirmationFilter.ALL,
    val isLoading: Boolean = true,
)

@HiltViewModel
class AffirmationsViewModel @Inject constructor(
    private val affirmationRepository: AffirmationRepository,
    private val ensureDefaultRitualDataUseCase: EnsureDefaultRitualDataUseCase,
    private val timeProvider: TimeProvider,
) : ViewModel() {

    private val filterFlow = MutableStateFlow(AffirmationFilter.ALL)

    init {
        viewModelScope.launch {
            ensureDefaultRitualDataUseCase()
        }
    }

    val uiState: StateFlow<AffirmationsUiState> = combine(
        affirmationRepository.observeAll(),
        filterFlow,
    ) { all, filter ->
        val filtered = when (filter) {
            AffirmationFilter.ALL -> all
            AffirmationFilter.FAVORITES -> all.filter { it.isFavorite }
            AffirmationFilter.CUSTOM -> all.filter { it.isCustom }
        }
        val daily = if (all.isNotEmpty()) {
            val daySeed = timeProvider.today().toEpochDay()
            all[abs(daySeed % all.size).toInt()]
        } else {
            null
        }
        AffirmationsUiState(
            allAffirmations = all,
            filteredAffirmations = filtered,
            dailyAffirmation = daily,
            selectedFilter = filter,
            isLoading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AffirmationsUiState(isLoading = true),
    )

    fun setFilter(filter: AffirmationFilter) {
        filterFlow.value = filter
    }

    fun toggleFavorite(affirmation: Affirmation) {
        viewModelScope.launch {
            affirmationRepository.setFavorite(affirmation.id, !affirmation.isFavorite)
        }
    }

    fun addCustom(text: String, category: String) {
        if (text.trim().isEmpty()) return
        viewModelScope.launch {
            affirmationRepository.addCustom(text, category)
        }
    }

    fun updateCustom(id: Long, text: String, category: String) {
        if (text.trim().isEmpty()) return
        viewModelScope.launch {
            affirmationRepository.updateCustom(id, text, category)
        }
    }

    fun deleteCustom(id: Long) {
        viewModelScope.launch {
            affirmationRepository.deleteCustom(id)
        }
    }
}

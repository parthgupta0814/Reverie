package com.parth.reverie.features.journal.insights

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.parth.reverie.core.common.DateUtils
import com.parth.reverie.core.common.TimeProvider
import com.parth.reverie.domain.models.JournalAnalyticsCalculator
import com.parth.reverie.domain.models.JournalMonthlyInsights
import com.parth.reverie.domain.repositories.JournalRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.YearMonth
import javax.inject.Inject

data class JournalInsightsUiState(
    val visibleMonth: YearMonth = YearMonth.now(),
    val insights: JournalMonthlyInsights? = null,
    val isLoading: Boolean = true,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class JournalInsightsViewModel @Inject constructor(
    private val journalRepository: JournalRepository,
    timeProvider: TimeProvider,
) : ViewModel() {

    private val visibleMonth = MutableStateFlow(YearMonth.from(timeProvider.today()))

    val uiState: StateFlow<JournalInsightsUiState> = visibleMonth
        .flatMapLatest { month ->
            val startIso = DateUtils.formatIsoDate(month.atDay(1))
            val endIso = DateUtils.formatIsoDate(month.atEndOfMonth())
            journalRepository.observeEntriesInRange(startIso, endIso)
                .map { entries ->
                    JournalInsightsUiState(
                        visibleMonth = month,
                        insights = JournalAnalyticsCalculator.computeMonthlyInsights(month, entries),
                        isLoading = false,
                    )
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = JournalInsightsUiState(visibleMonth = visibleMonth.value, isLoading = true),
        )

    fun previousMonth() {
        visibleMonth.update { it.minusMonths(1) }
    }

    fun nextMonth() {
        visibleMonth.update { it.plusMonths(1) }
    }
}

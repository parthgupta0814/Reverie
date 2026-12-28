package com.parth.reverie.features.journal.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.parth.reverie.core.common.DateUtils
import com.parth.reverie.core.common.TimeProvider
import com.parth.reverie.domain.models.JournalCalendarCalculator
import com.parth.reverie.domain.models.JournalCalendarCell
import com.parth.reverie.domain.models.JournalEntry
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
import java.time.YearMonth
import javax.inject.Inject

data class JournalCalendarUiState(
    val visibleMonth: YearMonth = YearMonth.now(),
    val selectedDate: LocalDate = LocalDate.now(),
    val cells: List<JournalCalendarCell> = emptyList(),
    val entriesForSelectedDate: List<JournalEntry> = emptyList(),
    val totalMonthEntries: Int = 0,
    val isLoading: Boolean = true,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class JournalCalendarViewModel @Inject constructor(
    private val journalRepository: JournalRepository,
    private val timeProvider: TimeProvider,
) : ViewModel() {

    private val today: LocalDate = timeProvider.today()
    private val visibleMonth = MutableStateFlow(YearMonth.from(today))
    private val selectedDate = MutableStateFlow(today)

    val uiState: StateFlow<JournalCalendarUiState> = visibleMonth
        .flatMapLatest { month ->
            val startIso = DateUtils.formatIsoDate(month.atDay(1))
            val endIso = DateUtils.formatIsoDate(month.atEndOfMonth())
            combine(
                journalRepository.observeEntriesInRange(startIso, endIso),
                selectedDate,
            ) { monthEntries, selected ->
                val dailyCounts = monthEntries
                    .mapNotNull { it.parsedDate() }
                    .groupingBy { it }
                    .eachCount()
                val dayEntries = monthEntries.filter { it.parsedDate() == selected }
                JournalCalendarUiState(
                    visibleMonth = month,
                    selectedDate = selected,
                    cells = JournalCalendarCalculator.buildMonthCells(
                        month = month,
                        dailyCounts = dailyCounts,
                        today = today,
                        selectedDate = selected,
                    ),
                    entriesForSelectedDate = dayEntries,
                    totalMonthEntries = monthEntries.size,
                    isLoading = false,
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = JournalCalendarUiState(
                visibleMonth = visibleMonth.value,
                selectedDate = selectedDate.value,
                isLoading = true,
            ),
        )

    fun previousMonth() {
        visibleMonth.update { current ->
            val prev = current.minusMonths(1)
            selectedDate.value = prev.atDay(selectedDate.value.dayOfMonth.coerceAtMost(prev.lengthOfMonth()))
            prev
        }
    }

    fun nextMonth() {
        visibleMonth.update { current ->
            val next = current.plusMonths(1)
            selectedDate.value = next.atDay(selectedDate.value.dayOfMonth.coerceAtMost(next.lengthOfMonth()))
            next
        }
    }

    fun jumpToToday() {
        visibleMonth.value = YearMonth.from(today)
        selectedDate.value = today
    }

    fun selectDate(date: LocalDate) {
        selectedDate.value = date
        if (YearMonth.from(date) != visibleMonth.value) {
            visibleMonth.value = YearMonth.from(date)
        }
    }
}

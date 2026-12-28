package com.parth.reverie.features.admin

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.parth.reverie.core.firebase.AdminAnalyticsRepository
import com.parth.reverie.domain.models.ActivityCalendarCell
import com.parth.reverie.domain.models.AdminAnalyticsCalculator
import com.parth.reverie.domain.models.AdminUserSummary
import com.parth.reverie.domain.models.IndividualActivitySummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.YearMonth
import javax.inject.Inject

data class AdminUserDetailUiState(
    val isCheckingAuth: Boolean = true,
    val isAuthorized: Boolean = false,
    val isLoading: Boolean = false,
    val user: AdminUserSummary? = null,
    val summary: IndividualActivitySummary = IndividualActivitySummary(),
    val visibleMonth: YearMonth = YearMonth.now(),
    val calendarCells: List<ActivityCalendarCell> = emptyList(),
    val selectedDateIso: String? = null,
    val errorMessage: String? = null,
)

@HiltViewModel
class AdminUserDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: AdminAnalyticsRepository,
) : ViewModel() {

    private val targetUid: String = savedStateHandle.get<String>("uid").orEmpty()

    private val _uiState = MutableStateFlow(AdminUserDetailUiState())
    val uiState: StateFlow<AdminUserDetailUiState> = _uiState.asStateFlow()

    init {
        loadUser()
    }

    fun loadUser() {
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingAuth = true, errorMessage = null) }
            val allowed = repository.isCurrentUserVerifiedAdmin(forceRefreshToken = true)
            if (!allowed) {
                _uiState.update {
                    it.copy(
                        isCheckingAuth = false,
                        isAuthorized = false,
                        errorMessage = "Administrator authorization required.",
                    )
                }
                return@launch
            }
            _uiState.update { it.copy(isCheckingAuth = false, isAuthorized = true, isLoading = true) }

            val userRes = repository.getUserSummary(targetUid)
            val historyRes = repository.getUserActivityHistory(targetUid)

            val user = userRes.getOrNull()
            val history = historyRes.getOrDefault(emptyList())
            val summary = AdminAnalyticsCalculator.computeIndividualSummary(history)
            val month = _uiState.value.visibleMonth
            val cells = AdminAnalyticsCalculator.buildMonthCalendar(month, summary.activeDatesMap)
            val error = userRes.exceptionOrNull()?.message ?: historyRes.exceptionOrNull()?.message

            _uiState.update {
                it.copy(
                    isLoading = false,
                    user = user,
                    summary = summary,
                    calendarCells = cells,
                    selectedDateIso = summary.lastActiveDateIso,
                    errorMessage = error,
                )
            }
        }
    }

    fun previousMonth() {
        val next = _uiState.value.visibleMonth.minusMonths(1)
        val cells = AdminAnalyticsCalculator.buildMonthCalendar(next, _uiState.value.summary.activeDatesMap)
        _uiState.update { it.copy(visibleMonth = next, calendarCells = cells) }
    }

    fun nextMonth() {
        val next = _uiState.value.visibleMonth.plusMonths(1)
        val cells = AdminAnalyticsCalculator.buildMonthCalendar(next, _uiState.value.summary.activeDatesMap)
        _uiState.update { it.copy(visibleMonth = next, calendarCells = cells) }
    }

    fun selectDate(dateIso: String) {
        _uiState.update { it.copy(selectedDateIso = dateIso) }
    }
}

package com.parth.reverie.features.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.parth.reverie.core.firebase.AdminAnalyticsRepository
import com.parth.reverie.domain.models.AdminDashboardMetrics
import com.parth.reverie.domain.models.AdminUserSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class AdminTrendTab(val label: String) {
    DAU("Daily (DAU)"),
    WAU("Weekly (WAU)"),
    MAU("Monthly (MAU)"),
    REGISTRATIONS("New Users"),
}

data class AdminDashboardUiState(
    val isCheckingAuth: Boolean = true,
    val isAuthorized: Boolean = false,
    val isLoading: Boolean = false,
    val metrics: AdminDashboardMetrics = AdminDashboardMetrics(),
    val selectedTrendTab: AdminTrendTab = AdminTrendTab.DAU,
    val searchQuery: String = "",
    val isSearching: Boolean = false,
    val hasSearched: Boolean = false,
    val searchResults: List<AdminUserSummary> = emptyList(),
    val searchError: String? = null,
    val errorMessage: String? = null,
)

@HiltViewModel
class AdminDashboardViewModel @Inject constructor(
    private val repository: AdminAnalyticsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AdminDashboardUiState())
    val uiState: StateFlow<AdminDashboardUiState> = _uiState.asStateFlow()

    init {
        verifyAndLoad()
    }

    fun verifyAndLoad() {
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingAuth = true, errorMessage = null) }
            val allowed = repository.isCurrentUserVerifiedAdmin(forceRefreshToken = true)
            if (!allowed) {
                _uiState.update {
                    it.copy(
                        isCheckingAuth = false,
                        isAuthorized = false,
                        isLoading = false,
                        errorMessage = "Administrator authorization required.",
                    )
                }
                return@launch
            }
            _uiState.update { it.copy(isCheckingAuth = false, isAuthorized = true) }
            refreshMetrics()
        }
    }

    fun refreshMetrics() {
        if (!_uiState.value.isAuthorized) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.loadDashboardMetrics(trendWindowDays = 14).fold(
                onSuccess = { metrics ->
                    _uiState.update { it.copy(isLoading = false, metrics = metrics) }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.message ?: "Could not load analytics data.",
                        )
                    }
                },
            )
        }
    }

    fun selectTrendTab(tab: AdminTrendTab) {
        _uiState.update { it.copy(selectedTrendTab = tab) }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query.take(120), searchError = null) }
    }

    fun searchUsers() {
        if (!_uiState.value.isAuthorized) return
        val q = _uiState.value.searchQuery.trim()
        if (q.isEmpty()) {
            _uiState.update {
                it.copy(
                    searchError = "Enter an email address or prefix to search.",
                    hasSearched = false,
                    searchResults = emptyList(),
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSearching = true, searchError = null, hasSearched = true) }
            repository.searchUsersByEmail(q).fold(
                onSuccess = { results ->
                    _uiState.update { it.copy(isSearching = false, searchResults = results) }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isSearching = false,
                            searchResults = emptyList(),
                            searchError = err.message ?: "Search failed. Please try again.",
                        )
                    }
                },
            )
        }
    }
}

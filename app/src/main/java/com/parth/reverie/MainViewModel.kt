package com.parth.reverie

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.parth.reverie.domain.models.ThemeMode
import com.parth.reverie.domain.usecases.ObservePreferencesUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

sealed interface MainUiState {
    data object Loading : MainUiState
    data class Ready(
        val onboardingCompleted: Boolean,
        val themeMode: ThemeMode,
    ) : MainUiState
}

@HiltViewModel
class MainViewModel @Inject constructor(
    observePreferencesUseCase: ObservePreferencesUseCase,
) : ViewModel() {

    val uiState: StateFlow<MainUiState> = observePreferencesUseCase()
        .map { prefs ->
            MainUiState.Ready(
                onboardingCompleted = prefs.onboardingCompleted,
                themeMode = prefs.themeMode,
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = MainUiState.Loading,
        )
}

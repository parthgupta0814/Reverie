package com.reverie.app.features.timecapsule

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reverie.app.domain.models.FutureCapsule
import com.reverie.app.domain.repositories.TimeCapsuleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class TimeCapsuleUiState(
    val capsules: List<FutureCapsule> = emptyList(),
    val isLoading: Boolean = true,
)

@HiltViewModel
class TimeCapsuleViewModel @Inject constructor(
    timeCapsuleRepository: TimeCapsuleRepository,
) : ViewModel() {

    val uiState: StateFlow<TimeCapsuleUiState> = timeCapsuleRepository.observeCapsules()
        .map { capsules -> TimeCapsuleUiState(capsules = capsules, isLoading = false) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = TimeCapsuleUiState(isLoading = true),
        )
}

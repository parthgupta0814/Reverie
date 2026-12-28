package com.parth.reverie.features.timecapsule

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.parth.reverie.core.common.TimeProvider
import com.parth.reverie.domain.models.CapsuleStatus
import com.parth.reverie.domain.models.FutureCapsule
import com.parth.reverie.domain.repositories.TimeCapsuleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TimeCapsuleUiState(
    val capsules: List<FutureCapsule> = emptyList(),
    val featuredCapsule: FutureCapsule? = null,
    val nowEpochMs: Long = 0L,
    val isLoading: Boolean = true,
)

@HiltViewModel
class TimeCapsuleViewModel @Inject constructor(
    private val timeCapsuleRepository: TimeCapsuleRepository,
    private val timeProvider: TimeProvider,
) : ViewModel() {

    private val currentEpochMs = MutableStateFlow(timeProvider.nowEpochMs())

    init {
        viewModelScope.launch {
            timeCapsuleRepository.reconcileReadyCapsules(timeProvider.nowEpochMs())
        }
        // Lightweight wall-clock refresh so countdown labels stay live without using an in-memory counter
        viewModelScope.launch {
            while (true) {
                delay(30_000L)
                val now = timeProvider.nowEpochMs()
                currentEpochMs.value = now
                timeCapsuleRepository.reconcileReadyCapsules(now)
            }
        }
    }

    val uiState: StateFlow<TimeCapsuleUiState> = combine(
        timeCapsuleRepository.observeCapsules(),
        currentEpochMs,
    ) { capsules, now ->
        val featured = capsules.firstOrNull { it.effectiveStatus(now) == CapsuleStatus.READY_TO_OPEN }
            ?: capsules.firstOrNull { it.effectiveStatus(now) == CapsuleStatus.SEALED }
            ?: capsules.firstOrNull()
        TimeCapsuleUiState(
            capsules = capsules,
            featuredCapsule = featured,
            nowEpochMs = now,
            isLoading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TimeCapsuleUiState(nowEpochMs = currentEpochMs.value, isLoading = true),
    )

    fun refreshNow() {
        val now = timeProvider.nowEpochMs()
        currentEpochMs.value = now
        viewModelScope.launch {
            timeCapsuleRepository.reconcileReadyCapsules(now)
        }
    }
}

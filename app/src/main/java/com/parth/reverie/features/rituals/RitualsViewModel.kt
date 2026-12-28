package com.parth.reverie.features.rituals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.parth.reverie.core.common.DateUtils
import com.parth.reverie.core.common.TimeProvider
import com.parth.reverie.domain.models.DailyProgress
import com.parth.reverie.domain.models.Ritual
import com.parth.reverie.domain.models.TodayRitualItem
import com.parth.reverie.domain.models.UserProfile
import com.parth.reverie.domain.repositories.RitualRepository
import com.parth.reverie.domain.usecases.EnsureDefaultRitualDataUseCase
import com.parth.reverie.domain.usecases.ObservePreferencesUseCase
import com.parth.reverie.domain.usecases.ObserveUserProfileUseCase
import com.parth.reverie.domain.usecases.RitualProgressCalculator
import com.parth.reverie.domain.usecases.SyncDailyProgressUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RitualsUiState(
    val greeting: String = "Good evening.",
    val subtitle: String = "A little progress, every day.",
    val formattedDate: String = "",
    val intentionText: String = "",
    val completedRitualsCount: Int = 0,
    val totalRitualsCount: Int = 0,
    val streakDays: Int = 0,
    val longestStreakDays: Int = 0,
    val todayItems: List<TodayRitualItem> = emptyList(),
    val allRituals: List<Ritual> = emptyList(),
    val isLoading: Boolean = true,
) {
    val progressFraction: Float
        get() = if (totalRitualsCount <= 0) 0f else (completedRitualsCount.toFloat() / totalRitualsCount).coerceIn(0f, 1f)
}

@HiltViewModel
class RitualsViewModel @Inject constructor(
    observeUserProfileUseCase: ObserveUserProfileUseCase,
    observePreferencesUseCase: ObservePreferencesUseCase,
    private val ritualRepository: RitualRepository,
    private val timeProvider: TimeProvider,
    private val ensureDefaultRitualDataUseCase: EnsureDefaultRitualDataUseCase? = null,
    private val syncDailyProgressUseCase: SyncDailyProgressUseCase? = null,
) : ViewModel() {

    private val today = timeProvider.today()
    private val todayIso = DateUtils.formatIsoDate(today)

    init {
        viewModelScope.launch {
            ensureDefaultRitualDataUseCase?.invoke()
            syncDailyProgressUseCase?.invoke(today)
        }
    }

    val uiState: StateFlow<RitualsUiState> = combine(
        observeUserProfileUseCase(),
        observePreferencesUseCase(),
        ritualRepository.observeRituals(),
        ritualRepository.observeSessionsForDate(todayIso),
        ritualRepository.observeAllDailyProgress(),
    ) { profile: UserProfile?, prefs, rituals, sessions, allProgress: List<DailyProgress> ->
        val displayName = profile?.displayName?.ifBlank { prefs.userName } ?: prefs.userName
        val intention = profile?.resolvedIntentionLabel?.ifBlank {
            prefs.customIntention.ifBlank { prefs.primaryIntentionId }
        }.orEmpty()

        val items = RitualProgressCalculator.buildTodayItems(
            rituals = rituals,
            sessions = sessions,
            today = today,
        )
        val completedCount = items.count { it.isCompleted }
        val streak = RitualProgressCalculator.calculateStreakDays(
            progressRecords = allProgress,
            today = today,
        )
        val longestStreak = RitualProgressCalculator.calculateLongestStreakDays(
            progressRecords = allProgress,
        )

        RitualsUiState(
            greeting = DateUtils.greetingForTime(timeProvider.currentTime(), displayName),
            subtitle = "A little progress, every day.",
            formattedDate = DateUtils.formatDisplayDate(today),
            intentionText = intention,
            completedRitualsCount = completedCount,
            totalRitualsCount = items.size,
            streakDays = streak,
            longestStreakDays = longestStreak,
            todayItems = items,
            allRituals = rituals,
            isLoading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RitualsUiState(
            greeting = DateUtils.greetingForTime(timeProvider.currentTime(), null),
            formattedDate = DateUtils.formatDisplayDate(today),
            isLoading = true,
        ),
    )

    fun refreshProgress() {
        viewModelScope.launch {
            syncDailyProgressUseCase?.invoke(today)
        }
    }
}

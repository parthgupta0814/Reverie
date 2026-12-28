package com.parth.reverie.features.rituals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.parth.reverie.core.common.DateUtils
import com.parth.reverie.core.common.TimeProvider
import com.parth.reverie.domain.models.DailyProgress
import com.parth.reverie.domain.models.GoalSelectionCodec
import com.parth.reverie.domain.models.Ritual
import com.parth.reverie.domain.models.TodayRitualItem
import com.parth.reverie.domain.models.UserProfile
import com.parth.reverie.domain.repositories.RitualRepository
import com.parth.reverie.domain.usecases.EnsureDefaultRitualDataUseCase
import com.parth.reverie.domain.usecases.ObservePreferencesUseCase
import com.parth.reverie.domain.usecases.ObserveUserProfileUseCase
import com.parth.reverie.domain.usecases.RitualProgressCalculator
import com.parth.reverie.domain.usecases.SaveUserProfileUseCase
import com.parth.reverie.domain.usecases.SyncDailyProgressUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

private data class IntentionEditorFeedback(
    val isSaving: Boolean = false,
    val savedTick: Int = 0,
    val errorMessage: String? = null,
)

data class RitualsUiState(
    val greeting: String = "Good evening.",
    val subtitle: String = "A little progress, every day.",
    val formattedDate: String = "",
    val displayName: String = "",
    val email: String = "",
    val avatarLocalPath: String = "",
    val avatarUrl: String = "",
    val selectedGoalIds: List<String> = emptyList(),
    val customIntention: String = "",
    val intentionText: String = "",
    val isSavingIntention: Boolean = false,
    val intentionSavedTick: Int = 0,
    val intentionErrorMessage: String? = null,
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
    private val saveUserProfileUseCase: SaveUserProfileUseCase? = null,
) : ViewModel() {

    private val today = timeProvider.today()
    private val todayIso = DateUtils.formatIsoDate(today)
    private val intentionFeedback = MutableStateFlow(IntentionEditorFeedback())

    init {
        viewModelScope.launch {
            ensureDefaultRitualDataUseCase?.invoke()
            syncDailyProgressUseCase?.invoke(today)
        }
    }

    private val profileAndPrefsFlow = combine(
        observeUserProfileUseCase(),
        observePreferencesUseCase(),
    ) { profile, prefs -> profile to prefs }

    private val ritualDataFlow = combine(
        ritualRepository.observeRituals(),
        ritualRepository.observeSessionsForDate(todayIso),
        ritualRepository.observeAllDailyProgress(),
    ) { rituals, sessions, allProgress -> Triple(rituals, sessions, allProgress) }

    val uiState: StateFlow<RitualsUiState> = combine(
        profileAndPrefsFlow,
        ritualDataFlow,
        intentionFeedback,
    ) { (profile, prefs), (rituals, sessions, allProgress), fb ->
        val displayName = profile?.displayName?.ifBlank { prefs.userName } ?: prefs.userName
        val effectiveGoals = profile?.effectiveGoalIds?.takeIf { it.isNotEmpty() } ?: prefs.effectiveGoalIds
        val rawCustomIntention = profile?.customIntention?.takeIf { it.isNotBlank() } ?: prefs.customIntention
        val intention = profile?.resolvedIntentionLabel?.ifBlank {
            rawCustomIntention.ifBlank { prefs.primaryIntentionId }
        } ?: rawCustomIntention.ifBlank { prefs.primaryIntentionId }

        val avatarLocalPath = profile?.avatarLocalPath?.takeIf { it.isNotBlank() } ?: prefs.avatarLocalPath
        val avatarUrl = profile?.avatarUrl?.takeIf { it.isNotBlank() } ?: prefs.avatarUrl
        val email = profile?.email?.takeIf { it.isNotBlank() }.orEmpty()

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
            displayName = displayName,
            email = email,
            avatarLocalPath = avatarLocalPath,
            avatarUrl = avatarUrl,
            selectedGoalIds = effectiveGoals,
            customIntention = rawCustomIntention,
            intentionText = intention,
            isSavingIntention = fb.isSaving,
            intentionSavedTick = fb.savedTick,
            intentionErrorMessage = fb.errorMessage,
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

    fun saveDailyIntention(
        selectedGoalIds: List<String>,
        customIntention: String,
    ) {
        val saver = saveUserProfileUseCase ?: return
        val current = uiState.value
        if (intentionFeedback.value.isSaving) return
        viewModelScope.launch {
            intentionFeedback.update { it.copy(isSaving = true, errorMessage = null) }
            try {
                val cleanGoals = GoalSelectionCodec.encode(selectedGoalIds).let { GoalSelectionCodec.decode(it) }
                saver(
                    displayName = current.displayName,
                    primaryIntentionId = cleanGoals.firstOrNull().orEmpty(),
                    customIntention = customIntention.trim(),
                    selectedGoalIds = cleanGoals,
                    avatarUrl = current.avatarUrl.takeIf { it.isNotBlank() },
                    avatarLocalPath = current.avatarLocalPath.takeIf { it.isNotBlank() },
                    email = current.email.takeIf { it.isNotBlank() },
                )
                intentionFeedback.update {
                    it.copy(
                        isSaving = false,
                        savedTick = it.savedTick + 1,
                        errorMessage = null,
                    )
                }
            } catch (e: Exception) {
                intentionFeedback.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = e.message?.takeIf { msg -> msg.isNotBlank() }
                            ?: "Could not save your daily intention. Please try again.",
                    )
                }
            }
        }
    }

    fun clearIntentionError() {
        intentionFeedback.update { it.copy(errorMessage = null) }
    }
}

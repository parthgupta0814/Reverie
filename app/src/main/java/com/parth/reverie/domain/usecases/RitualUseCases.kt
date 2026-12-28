package com.parth.reverie.domain.usecases

import com.parth.reverie.core.common.DateUtils
import com.parth.reverie.core.common.TimeProvider
import com.parth.reverie.core.notifications.RitualReminderScheduler
import com.parth.reverie.domain.models.Affirmation
import com.parth.reverie.domain.models.DailyProgress
import com.parth.reverie.domain.models.DayOfWeekMask
import com.parth.reverie.domain.models.Ritual
import com.parth.reverie.domain.models.RitualSession
import com.parth.reverie.domain.models.RitualType
import com.parth.reverie.domain.models.SessionStatus
import com.parth.reverie.domain.models.TodayRitualItem
import com.parth.reverie.domain.models.isScheduledOn
import com.parth.reverie.domain.models.sessionPlans
import com.parth.reverie.domain.repositories.AffirmationRepository
import com.parth.reverie.domain.repositories.RitualRepository
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import javax.inject.Inject

/**
 * Pure calculator computing today's ritual session items, completion ratio, and consecutive streak
 * strictly from real Room records. Zero hardcoded sample streaks or completion states.
 */
object RitualProgressCalculator {

    fun buildTodayItems(
        rituals: List<Ritual>,
        sessions: List<RitualSession>,
        today: LocalDate,
    ): List<TodayRitualItem> {
        val sessionMap = sessions.associateBy { it.ritualId to it.sessionIndex }
        return rituals
            .filter { it.isScheduledOn(today) }
            .flatMap { ritual ->
                ritual.sessionPlans().map { plan ->
                    TodayRitualItem(
                        ritual = ritual,
                        sessionPlan = plan,
                        session = sessionMap[ritual.id to plan.index],
                    )
                }
            }
    }

    /**
     * Calculates consecutive day streak ending at [today] (or [today].minusDays(1) if today is not finished yet).
     * A day counts toward the streak when at least 1 scheduled ritual session was completed and
     * all tracked totalRitualsCount > 0 were completed.
     */
    fun calculateStreakDays(
        progressRecords: List<DailyProgress>,
        today: LocalDate,
    ): Int {
        val completedDates = progressRecords
            .filter { it.totalRitualsCount > 0 && it.completedRitualsCount >= it.totalRitualsCount }
            .mapNotNull { DateUtils.parseIsoDate(it.dateIso) }
            .toSet()

        if (completedDates.isEmpty()) return 0

        var cursor = if (today in completedDates) today else today.minusDays(1)
        var streak = 0
        while (cursor in completedDates) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    /**
     * Calculates the longest consecutive day streak across all historical DailyProgress records.
     */
    fun calculateLongestStreakDays(
        progressRecords: List<DailyProgress>,
    ): Int {
        val sortedDates = progressRecords
            .filter { it.totalRitualsCount > 0 && it.completedRitualsCount >= it.totalRitualsCount }
            .mapNotNull { DateUtils.parseIsoDate(it.dateIso) }
            .distinct()
            .sorted()

        if (sortedDates.isEmpty()) return 0
        var longest = 1
        var current = 1
        for (i in 1 until sortedDates.size) {
            if (sortedDates[i] == sortedDates[i - 1].plusDays(1)) {
                current++
                if (current > longest) longest = current
            } else {
                current = 1
            }
        }
        return longest
    }
}

object RitualValidator {
    data class DraftInput(
        val title: String,
        val description: String,
        val promptText: String,
        val affirmationText: String,
        val repetitionsPerSession: Int,
        val sessionsPerDay: Int,
        val sessionNames: List<String>,
        val sessionRepetitions: List<Int>,
        val scheduleDaysMask: Int,
        val startDateIso: String,
        val endDateIso: String?,
        val reminderTimes: List<String>,
        val reminderEnabled: Boolean,
    )

    fun validate(input: DraftInput): String? {
        if (input.title.trim().isEmpty()) return "Please enter a ritual name."
        if (input.sessionsPerDay !in 1..12) return "Choose between 1 and 12 daily sessions."
        if (input.repetitionsPerSession !in 1..200) return "Repetitions per session must be between 1 and 200."
        if (input.sessionRepetitions.any { it !in 1..200 }) {
            return "Each session repetition count must be between 1 and 200."
        }
        if (input.scheduleDaysMask == 0) return "Select at least one scheduled day."
        val startDate = DateUtils.parseIsoDate(input.startDateIso)
            ?: return "Enter a valid start date (YYYY-MM-DD)."
        if (!input.endDateIso.isNullOrBlank()) {
            val endDate = DateUtils.parseIsoDate(input.endDateIso)
                ?: return "Enter a valid end date (YYYY-MM-DD)."
            if (endDate.isBefore(startDate)) return "End date cannot be before start date."
        }
        if (input.reminderEnabled) {
            val validCount = input.reminderTimes.count { DateUtils.parseTime24h(it) != null }
            if (validCount == 0) return "Add at least one valid reminder time (HH:mm)."
        }
        return null
    }
}

class EnsureDefaultRitualDataUseCase @Inject constructor(
    private val ritualRepository: RitualRepository,
    private val affirmationRepository: AffirmationRepository,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke() {
        // Seed built-in 369 Scripting template once (with ZERO completed sessions or fake streak).
        if (ritualRepository.countRitualsByType(RitualType.SCRIPTING_369) == 0) {
            val todayIso = DateUtils.formatIsoDate(timeProvider.today())
            ritualRepository.saveRitual(
                Ritual(
                    id = 0L,
                    title = "369 Scripting",
                    description = "Write your intention 3 times in the morning, 6 in the afternoon, and 9 at night.",
                    scheduledTimeOfDay = "MORNING",
                    durationMinutes = 10,
                    isEnabled = true,
                    sortOrder = 0,
                    ritualType = RitualType.SCRIPTING_369,
                    promptText = "Write your affirmation slowly and intentionally.",
                    affirmationText = "I am creating space for calm progress every single day.",
                    repetitionsPerSession = 3,
                    sessionsPerDay = 3,
                    sessionNamesCsv = "Morning Ritual|Afternoon Ritual|Night Ritual",
                    sessionRepetitionsCsv = "3,6,9",
                    scheduleDaysMask = DayOfWeekMask.ALL_DAYS,
                    reminderEnabled = false,
                    reminderTimesCsv = "08:00,14:00,21:00",
                    startDateIso = todayIso,
                    endDateIso = null,
                ),
            )
        }

        // Seed curated default affirmation deck once (non-favorite, non-custom).
        affirmationRepository.seedDefaultsIfEmpty(DEFAULT_AFFIRMATIONS)
    }

    companion object {
        val DEFAULT_AFFIRMATIONS = listOf(
            Affirmation(0L, "I am becoming calmer, clearer, and more intentional each day.", "Personal Growth", false, false, 0L),
            Affirmation(0L, "I give myself permission to move at a steady, grounded pace.", "Wellbeing", false, false, 0L),
            Affirmation(0L, "Small, consistent actions quietly shape my future.", "Study & Career", false, false, 0L),
            Affirmation(0L, "I welcome meaningful connections rooted in warmth and respect.", "Relationships", false, false, 0L),
            Affirmation(0L, "I make thoughtful decisions that support long-term stability.", "Financial Goals", false, false, 0L),
            Affirmation(0L, "I am already living moments I once hoped for.", "Gratitude", false, false, 0L),
            Affirmation(0L, "My attention belongs to what matters most today.", "Focus", false, false, 0L),
            Affirmation(0L, "I let go of rush and return to quiet presence.", "Wellbeing", false, false, 0L),
        )
    }
}

class SyncDailyProgressUseCase @Inject constructor(
    private val ritualRepository: RitualRepository,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(date: LocalDate = timeProvider.today()) {
        val dateIso = DateUtils.formatIsoDate(date)
        val rituals = ritualRepository.getEnabledRitualsOnce()
        val sessions = ritualRepository.observeSessionsForDate(dateIso).first()
        val items = RitualProgressCalculator.buildTodayItems(rituals, sessions, date)
        val completed = items.count { it.isCompleted }
        val existing = ritualRepository.observeDailyProgress(dateIso).first()
        ritualRepository.upsertDailyProgress(
            DailyProgress(
                dateIso = dateIso,
                completedRitualsCount = completed,
                totalRitualsCount = items.size,
                intentionText = existing?.intentionText.orEmpty(),
                mindfulMinutes = existing?.mindfulMinutes ?: 0,
            ),
        )
    }
}

class SubmitRitualRepetitionUseCase @Inject constructor(
    private val ritualRepository: RitualRepository,
    private val syncDailyProgressUseCase: SyncDailyProgressUseCase,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(
        sessionId: Long,
        promptText: String,
        responseText: String,
    ): RitualSession? {
        val updated = ritualRepository.recordRepetition(
            sessionId = sessionId,
            promptText = promptText,
            responseText = responseText,
        )
        if (updated?.status == SessionStatus.COMPLETED) {
            syncDailyProgressUseCase(timeProvider.today())
        }
        return updated
    }
}

class SaveAndScheduleRitualUseCase @Inject constructor(
    private val ritualRepository: RitualRepository,
    private val reminderScheduler: RitualReminderScheduler,
    private val syncDailyProgressUseCase: SyncDailyProgressUseCase,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(ritual: Ritual): Long {
        val savedId = ritualRepository.saveRitual(ritual)
        val persisted = ritual.copy(id = savedId)
        if (persisted.isEnabled && persisted.reminderEnabled) {
            reminderScheduler.scheduleForRitual(persisted)
        } else {
            reminderScheduler.cancelForRitual(savedId)
        }
        syncDailyProgressUseCase(timeProvider.today())
        return savedId
    }
}

class DeleteRitualUseCase @Inject constructor(
    private val ritualRepository: RitualRepository,
    private val reminderScheduler: RitualReminderScheduler,
    private val syncDailyProgressUseCase: SyncDailyProgressUseCase,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(ritualId: Long) {
        reminderScheduler.cancelForRitual(ritualId)
        ritualRepository.deleteRitual(ritualId)
        syncDailyProgressUseCase(timeProvider.today())
    }
}

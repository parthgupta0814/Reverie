package com.parth.reverie.domain.models

import com.parth.reverie.core.common.DateUtils
import java.time.DayOfWeek
import java.time.LocalDate

enum class RitualType(val storageValue: String) {
    SCRIPTING_369("SCRIPTING_369"),
    CUSTOM("CUSTOM"),
    ;

    companion object {
        fun fromStorage(value: String?): RitualType =
            entries.firstOrNull { it.storageValue == value } ?: CUSTOM
    }
}

enum class SessionStatus(val storageValue: String) {
    PENDING("PENDING"),
    IN_PROGRESS("IN_PROGRESS"),
    PAUSED("PAUSED"),
    COMPLETED("COMPLETED"),
    ;

    companion object {
        fun fromStorage(value: String?): SessionStatus =
            entries.firstOrNull { it.storageValue == value } ?: PENDING
    }
}

object DayOfWeekMask {
    const val ALL_DAYS: Int = 127 // bits 0..6 (Mon..Sun)

    fun bitFor(day: DayOfWeek): Int = 1 shl (day.value - 1)

    fun isScheduledOn(mask: Int, date: LocalDate): Boolean =
        (mask and bitFor(date.dayOfWeek)) != 0

    fun isScheduledOnDay(mask: Int, day: DayOfWeek): Boolean =
        (mask and bitFor(day)) != 0

    fun toggle(mask: Int, day: DayOfWeek): Int = mask xor bitFor(day)

    fun formatShort(mask: Int): String {
        if (mask == ALL_DAYS) return "Every day"
        if (mask == 0) return "No days"
        val labels = listOf(
            DayOfWeek.MONDAY to "Mon",
            DayOfWeek.TUESDAY to "Tue",
            DayOfWeek.WEDNESDAY to "Wed",
            DayOfWeek.THURSDAY to "Thu",
            DayOfWeek.FRIDAY to "Fri",
            DayOfWeek.SATURDAY to "Sat",
            DayOfWeek.SUNDAY to "Sun",
        )
        return labels.filter { isScheduledOnDay(mask, it.first) }.joinToString(", ") { it.second }
    }
}

data class RitualSessionPlan(
    val index: Int,
    val name: String,
    val targetRepetitions: Int,
    val reminderTime24h: String?,
)

data class RitualSession(
    val id: Long,
    val ritualId: Long,
    val dateIso: String,
    val status: SessionStatus,
    val sessionIndex: Int,
    val sessionName: String,
    val targetRepetitions: Int,
    val completedRepetitions: Int,
    val affirmationSnapshot: String,
    val draftText: String,
    val startedAtEpochMs: Long?,
    val completedAtEpochMs: Long?,
    val durationSeconds: Int,
    val updatedAtEpochMs: Long,
) {
    val remainingRepetitions: Int
        get() = (targetRepetitions - completedRepetitions).coerceAtLeast(0)

    val progressFraction: Float
        get() = if (targetRepetitions <= 0) 0f else (completedRepetitions.toFloat() / targetRepetitions).coerceIn(0f, 1f)
}

data class RitualEntry(
    val id: Long,
    val sessionId: Long,
    val promptText: String,
    val responseText: String,
    val repetitionNumber: Int,
    val createdAtEpochMs: Long,
)

data class Affirmation(
    val id: Long,
    val text: String,
    val category: String,
    val isFavorite: Boolean,
    val isCustom: Boolean,
    val createdAtEpochMs: Long,
)

data class TodayRitualItem(
    val ritual: Ritual,
    val sessionPlan: RitualSessionPlan,
    val session: RitualSession?,
) {
    val completedRepetitions: Int get() = session?.completedRepetitions ?: 0
    val targetRepetitions: Int get() = sessionPlan.targetRepetitions
    val status: SessionStatus get() = session?.status ?: SessionStatus.PENDING
    val isCompleted: Boolean get() = status == SessionStatus.COMPLETED
}

data class RitualValidationError(
    val fieldMessage: String,
)

/**
 * Pure helper evaluating whether a Ritual is scheduled on a given LocalDate.
 */
fun Ritual.isScheduledOn(date: LocalDate): Boolean {
    if (!isEnabled) return false
    if (!DayOfWeekMask.isScheduledOn(scheduleDaysMask, date)) return false
    val start = DateUtils.parseIsoDate(startDateIso)
    if (start != null && date.isBefore(start)) return false
    val end = DateUtils.parseIsoDate(endDateIso)
    if (end != null && date.isAfter(end)) return false
    return true
}

/**
 * Expands a Ritual into its ordered daily session configurations (e.g., 369 -> 3/6/9 sessions, 55x5 -> 5 sessions of 55).
 */
fun Ritual.sessionPlans(): List<RitualSessionPlan> {
    val names = sessionNamesCsv.split("|").map { it.trim() }.filter { it.isNotEmpty() }
    val customReps = sessionRepetitionsCsv.split(",")
        .mapNotNull { it.trim().toIntOrNull()?.takeIf { n -> n > 0 } }
    val reminders = reminderTimesCsv.split(",").map { it.trim() }

    val count = sessionsPerDay.coerceAtLeast(1)
    return (0 until count).map { idx ->
        val name = names.getOrElse(idx) {
            if (count == 1) "Daily Session" else "Session ${idx + 1}"
        }
        val reps = customReps.getOrElse(idx) { repetitionsPerSession.coerceAtLeast(1) }
        val reminder = reminders.getOrNull(idx)?.takeIf { DateUtils.parseTime24h(it) != null }
        RitualSessionPlan(
            index = idx,
            name = name,
            targetRepetitions = reps,
            reminderTime24h = reminder,
        )
    }
}

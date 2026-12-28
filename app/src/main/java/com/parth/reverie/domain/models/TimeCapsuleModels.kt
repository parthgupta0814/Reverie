package com.parth.reverie.domain.models

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class CapsuleStatus(val storageValue: String, val label: String) {
    DRAFT("DRAFT", "Draft"),
    SEALED("SEALED", "Sealed"),
    READY_TO_OPEN("READY_TO_OPEN", "Ready to Open"),
    OPENED("OPENED", "Opened"),
    ;

    val isEditable: Boolean get() = this == DRAFT
    val isLocked: Boolean get() = this == SEALED

    fun canTransitionTo(target: CapsuleStatus): Boolean = when (this) {
        DRAFT -> target == SEALED
        SEALED -> target == READY_TO_OPEN
        READY_TO_OPEN -> target == OPENED
        OPENED -> false
    }

    companion object {
        fun fromStorage(value: String?): CapsuleStatus =
            entries.firstOrNull { it.storageValue.equals(value, ignoreCase = true) } ?: DRAFT
    }
}

enum class CapsuleDurationPreset(
    val id: String,
    val label: String,
    val daysOffset: Long?,
    val yearsOffset: Long? = null,
) {
    DAYS_7("DAYS_7", "7 days", 7L),
    DAYS_30("DAYS_30", "30 days", 30L),
    DAYS_90("DAYS_90", "90 days", 90L),
    YEAR_1("YEAR_1", "1 year", null, yearsOffset = 1L),
    CUSTOM("CUSTOM", "Custom date", null),
    ;

    companion object {
        fun fromId(id: String?): CapsuleDurationPreset =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: DAYS_30
    }
}

data class CapsuleCountdown(
    val days: Long,
    val hours: Long,
    val minutes: Long,
    val isReady: Boolean,
) {
    fun primaryDisplay(): String = when {
        isReady -> "Ready"
        days >= 1L -> if (days == 1L) "1 day" else "$days days"
        hours >= 1L -> if (hours == 1L) "1 hour" else "$hours hours"
        minutes >= 1L -> if (minutes == 1L) "1 min" else "$minutes mins"
        else -> "Moments"
    }

    fun detailLine(): String = when {
        isReady -> "Ready to open now"
        days >= 1L -> "${hours}h ${minutes}m remaining"
        else -> "${hours}h ${minutes}m left"
    }
}

data class CapsuleReply(
    val id: Long = 0L,
    val capsuleId: Long,
    val body: String,
    val createdAtEpochMs: Long,
)

/**
 * Pure timestamp, timezone, countdown, and validation helpers for Future Self Time Capsules.
 * Always computes countdowns strictly from stored UTC epoch timestamps — never in-memory counters.
 */
object CapsuleDateCalculator {
    const val MAX_VOICE_RECORDING_MS = 120_000L

    fun formatVoiceDurationMmSs(durationMs: Long): String {
        val totalSec = (durationMs / 1000L).coerceAtLeast(0L)
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        return "%02d:%02d".format(mins, secs)
    }
    const val DEFAULT_OPEN_HOUR = 9
    const val DEFAULT_OPEN_MINUTE = 0
    private const val MILLIS_PER_MINUTE = 60_000L
    private const val MILLIS_PER_HOUR = 3_600_000L
    private const val MILLIS_PER_DAY = 86_400_000L

    fun computePresetUnlockEpochMs(
        preset: CapsuleDurationPreset,
        nowEpochMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Long {
        val nowZoned = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId)
        val targetDate = when {
            preset.yearsOffset != null -> nowZoned.toLocalDate().plusYears(preset.yearsOffset)
            preset.daysOffset != null -> nowZoned.toLocalDate().plusDays(preset.daysOffset)
            else -> nowZoned.toLocalDate().plusDays(30L)
        }
        return targetDate
            .atTime(LocalTime.of(nowZoned.hour, nowZoned.minute))
            .atZone(zoneId)
            .toInstant()
            .toEpochMilli()
    }

    fun computeCustomUnlockEpochMs(
        date: LocalDate,
        hour: Int,
        minute: Int,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Long = LocalDateTime.of(date, LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59)))
        .atZone(zoneId)
        .toInstant()
        .toEpochMilli()

    fun validateUnlockTimestamp(
        unlockAtEpochMs: Long,
        nowEpochMs: Long,
    ): String? {
        if (unlockAtEpochMs <= 0L) return "Please choose an opening date."
        // Require opening timestamp to be at least 1 minute in the future
        if (unlockAtEpochMs <= nowEpochMs + MILLIS_PER_MINUTE) {
            return "Choose an opening date and time in the future."
        }
        return null
    }

    fun calculateCountdown(
        unlockAtEpochMs: Long,
        nowEpochMs: Long,
    ): CapsuleCountdown {
        val diffMs = unlockAtEpochMs - nowEpochMs
        if (diffMs <= 0L) {
            return CapsuleCountdown(days = 0L, hours = 0L, minutes = 0L, isReady = true)
        }
        val days = diffMs / MILLIS_PER_DAY
        val remAfterDays = diffMs % MILLIS_PER_DAY
        val hours = remAfterDays / MILLIS_PER_HOUR
        val remAfterHours = remAfterDays % MILLIS_PER_HOUR
        val minutes = remAfterHours / MILLIS_PER_MINUTE
        return CapsuleCountdown(
            days = days,
            hours = hours,
            minutes = minutes,
            isReady = false,
        )
    }

    fun resolveEffectiveStatus(
        storedStatus: CapsuleStatus,
        unlockAtEpochMs: Long,
        nowEpochMs: Long,
    ): CapsuleStatus = when (storedStatus) {
        CapsuleStatus.SEALED -> if (nowEpochMs >= unlockAtEpochMs) CapsuleStatus.READY_TO_OPEN else CapsuleStatus.SEALED
        else -> storedStatus
    }

    fun formatOpeningDateTime(
        epochMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String {
        val zdt = Instant.ofEpochMilli(epochMs).atZone(zoneId)
        return zdt.format(DateTimeFormatter.ofPattern("MMM d, yyyy · h:mm a", Locale.getDefault()))
    }

    fun formatDateOnly(
        epochMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String {
        val zdt = Instant.ofEpochMilli(epochMs).atZone(zoneId)
        return zdt.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault()))
    }

    fun validateSealable(
        title: String,
        lifeNowText: String,
        goalsText: String,
        letterBody: String,
        unlockAtEpochMs: Long,
        nowEpochMs: Long,
    ): String? {
        if (title.trim().isEmpty()) return "Give your capsule a title."
        if (lifeNowText.trim().isEmpty()) return "Share a few words for Part 1."
        if (goalsText.trim().isEmpty()) return "Share your hopes for Part 2."
        if (letterBody.trim().isEmpty()) return "Write your letter in Part 3."
        return validateUnlockTimestamp(unlockAtEpochMs, nowEpochMs)
    }
}

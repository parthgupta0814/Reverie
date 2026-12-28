package com.parth.reverie.core.common

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

interface TimeProvider {
    fun nowEpochMs(): Long
    fun today(): LocalDate
    fun currentTime(): LocalTime
}

class SystemTimeProvider : TimeProvider {
    override fun nowEpochMs(): Long = System.currentTimeMillis()
    override fun today(): LocalDate = LocalDate.now()
    override fun currentTime(): LocalTime = LocalTime.now()
}

object DateUtils {
    fun formatIsoDate(date: LocalDate): String = date.format(DateTimeFormatter.ISO_LOCAL_DATE)

    fun parseIsoDate(iso: String?): LocalDate? =
        iso?.takeIf { it.isNotBlank() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    fun formatDisplayDate(date: LocalDate): String =
        date.format(DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.getDefault()))

    fun formatShortDate(date: LocalDate): String =
        date.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault()))

    fun formatShortMonthDay(date: LocalDate): String =
        date.format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()))

    fun formatMonthYear(yearMonth: java.time.YearMonth): String =
        yearMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))

    fun greetingForTime(time: LocalTime, name: String?): String {
        val salutation = when (time.hour) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            in 17..21 -> "Good evening"
            else -> "Good evening"
        }
        val cleanName = name?.trim().orEmpty()
        return if (cleanName.isNotEmpty()) "$salutation, $cleanName." else "$salutation."
    }

    fun formatReminderTime(hour: Int, minute: Int): String {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        val period = if (safeHour < 12) "AM" else "PM"
        val displayHour = when {
            safeHour == 0 -> 12
            safeHour > 12 -> safeHour - 12
            else -> safeHour
        }
        return String.format(Locale.getDefault(), "%d:%02d %s", displayHour, safeMinute, period)
    }

    fun formatTime24h(hour: Int, minute: Int): String =
        String.format(Locale.getDefault(), "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))

    fun parseTime24h(value: String?): Pair<Int, Int>? {
        val parts = value?.trim()?.split(":") ?: return null
        if (parts.size != 2) return null
        val hour = parts[0].toIntOrNull() ?: return null
        val minute = parts[1].toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour to minute
    }

    fun formatCountdown(totalSeconds: Long): String {
        val clamped = totalSeconds.coerceAtLeast(0L)
        val mins = clamped / 60L
        val secs = clamped % 60L
        return String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}

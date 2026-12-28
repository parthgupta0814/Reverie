package com.parth.reverie.core.notifications

import com.parth.reverie.domain.models.DayOfWeekMask
import java.time.ZonedDateTime

/**
 * Pure schedule calculator computing the next eligible trigger time for a ritual session reminder.
 */
object ReminderScheduleCalculator {
    fun nextTriggerEpochMs(
        hour: Int,
        minute: Int,
        daysMask: Int,
        now: ZonedDateTime,
    ): Long? {
        if (daysMask == 0) return null
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)

        for (dayOffset in 0..7) {
            val candidateDate = now.toLocalDate().plusDays(dayOffset.toLong())
            if (!DayOfWeekMask.isScheduledOn(daysMask, candidateDate)) continue
            val candidate = candidateDate
                .atTime(safeHour, safeMinute)
                .atZone(now.zone)
            if (candidate.isAfter(now)) {
                return candidate.toInstant().toEpochMilli()
            }
        }
        return null
    }
}

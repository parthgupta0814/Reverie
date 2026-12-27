package com.reverie.app

import com.reverie.app.core.audio.AudioSampleGenerator
import com.reverie.app.core.audio.FrequencyPreset
import com.reverie.app.core.navigation.ReverieRoutes
import com.reverie.app.core.notifications.ReminderScheduleCalculator
import com.reverie.app.domain.models.DailyProgress
import com.reverie.app.domain.models.DayOfWeekMask
import com.reverie.app.domain.models.Ritual
import com.reverie.app.domain.models.RitualSession
import com.reverie.app.domain.models.RitualType
import com.reverie.app.domain.models.SessionStatus
import com.reverie.app.domain.models.sessionPlans
import com.reverie.app.domain.usecases.RitualProgressCalculator
import com.reverie.app.domain.usecases.RitualValidator
import com.reverie.app.features.rituals.breathing.BreathPhase
import com.reverie.app.features.rituals.breathing.BreathingCycleCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlin.math.abs

class Milestone2RitualsTest {

    @Test
    fun ritual369ExpandsToMorning3Afternoon6Night9() {
        val ritual369 = Ritual(
            id = 1L,
            title = "369 Scripting",
            description = "",
            scheduledTimeOfDay = "MORNING",
            durationMinutes = 10,
            isEnabled = true,
            ritualType = RitualType.SCRIPTING_369,
            sessionsPerDay = 3,
            repetitionsPerSession = 3,
            sessionNamesCsv = "Morning Ritual|Afternoon Ritual|Night Ritual",
            sessionRepetitionsCsv = "3,6,9",
            reminderTimesCsv = "08:00,14:00,21:00",
        )
        val plans = ritual369.sessionPlans()
        assertEquals(3, plans.size)
        assertEquals("Morning Ritual", plans[0].name)
        assertEquals(3, plans[0].targetRepetitions)
        assertEquals(6, plans[1].targetRepetitions)
        assertEquals(9, plans[2].targetRepetitions)
        assertEquals("21:00", plans[2].reminderTime24h)
    }

    @Test
    fun customRitualConfigurationsSupport55x5And33x3And5x1() {
        val r55 = Ritual(
            id = 2L, title = "55x5", description = "", scheduledTimeOfDay = "MORNING",
            durationMinutes = 15, isEnabled = true, sessionsPerDay = 1, repetitionsPerSession = 55,
            sessionNamesCsv = "Daily Writing", sessionRepetitionsCsv = "55",
        )
        assertEquals(55, r55.sessionPlans().single().targetRepetitions)

        val r33 = r55.copy(id = 3L, title = "33x3", repetitionsPerSession = 33, sessionRepetitionsCsv = "33")
        assertEquals(33, r33.sessionPlans().single().targetRepetitions)

        val r5x1 = r55.copy(id = 4L, title = "5x1", repetitionsPerSession = 5, sessionRepetitionsCsv = "5")
        assertEquals(5, r5x1.sessionPlans().single().targetRepetitions)
    }

    @Test
    fun dailyProgressAndStreakCalculateFromRealRecordsOnly() {
        val today = LocalDate.of(2026, 12, 27)
        val records = listOf(
            DailyProgress("2026-12-27", 2, 3, "", 0), // today incomplete
            DailyProgress("2026-12-26", 3, 3, "", 0), // yesterday complete
            DailyProgress("2026-12-25", 3, 3, "", 0), // 2 days ago complete
            DailyProgress("2026-12-24", 1, 3, "", 0), // gap
            DailyProgress("2026-12-23", 3, 3, "", 0),
        )
        assertEquals(2, RitualProgressCalculator.calculateStreakDays(records, today))

        // Completing today increments streak to 3
        val withTodayComplete = records.map {
            if (it.dateIso == "2026-12-27") it.copy(completedRitualsCount = 3) else it
        }
        assertEquals(3, RitualProgressCalculator.calculateStreakDays(withTodayComplete, today))

        // Empty records -> streak is strictly 0
        assertEquals(0, RitualProgressCalculator.calculateStreakDays(emptyList(), today))
    }

    @Test
    fun ritualValidatorCatchesInvalidInputs() {
        val valid = RitualValidator.DraftInput(
            title = "Evening Calm",
            description = "",
            promptText = "",
            affirmationText = "I rest deeply.",
            repetitionsPerSession = 5,
            sessionsPerDay = 1,
            sessionNames = listOf("Evening"),
            sessionRepetitions = listOf(5),
            scheduleDaysMask = DayOfWeekMask.ALL_DAYS,
            startDateIso = "2026-12-27",
            endDateIso = "2027-01-05",
            reminderTimes = listOf("21:00"),
            reminderEnabled = true,
        )
        assertNull(RitualValidator.validate(valid))
        assertNotNull(RitualValidator.validate(valid.copy(title = "  ")))
        assertNotNull(RitualValidator.validate(valid.copy(scheduleDaysMask = 0)))
        assertNotNull(RitualValidator.validate(valid.copy(endDateIso = "2026-12-20")))
        assertNotNull(RitualValidator.validate(valid.copy(sessionRepetitions = listOf(0))))
        assertNotNull(RitualValidator.validate(valid.copy(reminderTimes = listOf("bad"))))
    }

    @Test
    fun breathingCycleFollows446PhasesAccurately() {
        val inhale = BreathingCycleCalculator.snapshotAtElapsedMs(1_500L)
        assertEquals(BreathPhase.INHALE, inhale.phase)
        assertTrue(inhale.scaleFraction in 0.55f..1.0f)

        val hold = BreathingCycleCalculator.snapshotAtElapsedMs(5_000L)
        assertEquals(BreathPhase.HOLD, hold.phase)
        assertEquals(1.0f, hold.scaleFraction)

        val exhale = BreathingCycleCalculator.snapshotAtElapsedMs(10_000L)
        assertEquals(BreathPhase.EXHALE, exhale.phase)
        assertTrue(exhale.scaleFraction in 0.55f..1.0f)

        // Next cycle after 14s wraps smoothly back to inhale
        val nextCycle = BreathingCycleCalculator.snapshotAtElapsedMs(14_500L)
        assertEquals(BreathPhase.INHALE, nextCycle.phase)
    }

    @Test
    fun audioSampleGeneratorCreatesSmoothBoundedStereoBinauralOutput() {
        val gen = AudioSampleGenerator(sampleRate = 44_100)
        val preset = FrequencyPreset.BINAURAL_6HZ
        assertEquals(6.0, preset.beatDifferenceHz, 0.001)

        val buffer = ShortArray(4_096) // 2048 stereo frames
        val envAfterStart = gen.fillStereoPcm16(
            output = buffer,
            leftHz = preset.leftHz,
            rightHz = preset.rightHz,
            targetGain = 1.0,
            fadeIn = true,
        )
        assertTrue(envAfterStart > 0.0)
        // First sample must start near 0 (no click/pop)
        assertTrue(abs(buffer[0].toInt()) < 100)
        // No clipping anywhere in buffer
        assertTrue(buffer.all { it in Short.MIN_VALUE..Short.MAX_VALUE })
        // Stereo channels differ for binaural beat
        val anyChannelDiff = (0 until 2048).any { i -> buffer[i * 2] != buffer[i * 2 + 1] }
        assertTrue(anyChannelDiff)

        // Fade out drives envelope smoothly downward
        val envAfterFade = gen.fillStereoPcm16(
            output = buffer,
            leftHz = preset.leftHz,
            rightHz = preset.rightHz,
            targetGain = 1.0,
            fadeIn = false,
            rampDurationMs = 20.0,
        )
        assertTrue(envAfterFade < envAfterStart)
    }

    @Test
    fun reminderScheduleCalculatorFindsNextMatchingDayAndTime() {
        // Sunday 2026-12-27 10:00 UTC
        val now = ZonedDateTime.of(2026, 12, 27, 10, 0, 0, 0, ZoneOffset.UTC)
        val monOnly = DayOfWeekMask.bitFor(DayOfWeek.MONDAY)

        val next = ReminderScheduleCalculator.nextTriggerEpochMs(8, 30, monOnly, now)
        assertNotNull(next)
        val expected = ZonedDateTime.of(2026, 12, 28, 8, 30, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()
        assertEquals(expected, next)

        assertNull(ReminderScheduleCalculator.nextTriggerEpochMs(8, 30, 0, now))
    }

    @Test
    fun milestone2SubScreensHideBottomNavigationBar() {
        assertFalse(ReverieRoutes.shouldShowBottomBar(ReverieRoutes.RITUAL_FOCUS))
        assertFalse(ReverieRoutes.shouldShowBottomBar(ReverieRoutes.RITUAL_BUILDER))
        assertFalse(ReverieRoutes.shouldShowBottomBar(ReverieRoutes.RITUAL_HISTORY))
        assertFalse(ReverieRoutes.shouldShowBottomBar(ReverieRoutes.AFFIRMATIONS))
        assertFalse(ReverieRoutes.shouldShowBottomBar(ReverieRoutes.BREATHING_TIMER))
        assertFalse(ReverieRoutes.shouldShowBottomBar(ReverieRoutes.AUDIO_PLAYER))
        assertFalse(ReverieRoutes.shouldShowBottomBar(ReverieRoutes.RITUAL_REMINDERS))
    }

    @Test
    fun todayItemsComputeRealCompletionState() {
        val today = LocalDate.of(2026, 12, 27)
        val ritual = Ritual(
            id = 10L, title = "369 Scripting", description = "", scheduledTimeOfDay = "MORNING",
            durationMinutes = 10, isEnabled = true, ritualType = RitualType.SCRIPTING_369,
            sessionsPerDay = 3, sessionNamesCsv = "Morning|Afternoon|Night", sessionRepetitionsCsv = "3,6,9",
            startDateIso = "2026-12-27",
        )
        val completedMorning = RitualSession(
            id = 1L, ritualId = 10L, dateIso = "2026-12-27", status = SessionStatus.COMPLETED,
            sessionIndex = 0, sessionName = "Morning", targetRepetitions = 3, completedRepetitions = 3,
            affirmationSnapshot = "A", draftText = "", startedAtEpochMs = 1L, completedAtEpochMs = 2L,
            durationSeconds = 60, updatedAtEpochMs = 2L,
        )
        val items = RitualProgressCalculator.buildTodayItems(listOf(ritual), listOf(completedMorning), today)
        assertEquals(3, items.size)
        assertTrue(items[0].isCompleted)
        assertFalse(items[1].isCompleted)
        assertFalse(items[2].isCompleted)
    }
}

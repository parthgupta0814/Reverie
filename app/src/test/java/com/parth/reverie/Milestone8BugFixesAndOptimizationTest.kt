package com.parth.reverie

import androidx.lifecycle.SavedStateHandle
import com.parth.reverie.core.common.readIntArg
import com.parth.reverie.core.common.readLongArg
import com.parth.reverie.core.navigation.ReverieRoutes
import com.parth.reverie.domain.models.CapsuleDateCalculator
import com.parth.reverie.domain.models.DailyProgress
import com.parth.reverie.domain.usecases.RitualProgressCalculator
import com.parth.reverie.features.mindmovie.export.ExportDurationValidator
import com.parth.reverie.features.mindmovie.export.ExportTimestampNormalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression test suite covering every bug fixed in Milestone 8:
 * - Part 1: 120s (2-minute) voice recording limit & mm:ss formatting
 * - Part 2: SavedStateHandle Long/Int/String ClassCastException fix for Create Ritual / + New / History +
 * - Part 3: ExportTimestampNormalizer preventing 327:27:15 CLOCK_MONOTONIC duration bug + validation
 * - Part 4: Longest streak historical calculation
 */
class Milestone8BugFixesAndOptimizationTest {

    // --- PART 1: 120-second voice notes ---

    @Test
    fun voiceNoteLimitIsTwoMinutesAndFormatsMmSs() {
        assertEquals(120_000L, CapsuleDateCalculator.MAX_VOICE_RECORDING_MS)
        assertEquals("00:00", CapsuleDateCalculator.formatVoiceDurationMmSs(0L))
        assertEquals("00:15", CapsuleDateCalculator.formatVoiceDurationMmSs(15_000L))
        assertEquals("01:05", CapsuleDateCalculator.formatVoiceDurationMmSs(65_000L))
        assertEquals("02:00", CapsuleDateCalculator.formatVoiceDurationMmSs(120_000L))
    }

    // --- PART 2: Ritual creation ClassCastException regression ---

    @Test
    fun savedStateReadLongArgHandlesDefaultNegativeLongWithoutClassCastException() {
        // Reproduces exact crash: navArgument default -1L stored as Long, old code called get<String>()
        val handleCreate = SavedStateHandle(mapOf("ritualId" to -1L))
        assertEquals(-1L, handleCreate.readLongArg("ritualId", -1L))
        assertNull(handleCreate.readLongArg("ritualId", -1L).takeIf { it > 0L })

        val handleEdit = SavedStateHandle(mapOf("ritualId" to 42L))
        assertEquals(42L, handleEdit.readLongArg("ritualId", -1L))

        val handleString = SavedStateHandle(mapOf("ritualId" to "7"))
        assertEquals(7L, handleString.readLongArg("ritualId", -1L))

        val handleMissing = SavedStateHandle()
        assertEquals(-1L, handleMissing.readLongArg("ritualId", -1L))

        val handleInt = SavedStateHandle(mapOf("sessionIndex" to 2))
        assertEquals(2, handleInt.readIntArg("sessionIndex", 0))
    }

    @Test
    fun ritualBuilderRouteAlwaysIncludesExplicitRitualIdParameter() {
        assertEquals("ritual_builder?ritualId=-1", ReverieRoutes.ritualBuilderRoute(null))
        assertEquals("ritual_builder?ritualId=-1", ReverieRoutes.ritualBuilderRoute(-1L))
        assertEquals("ritual_builder?ritualId=9", ReverieRoutes.ritualBuilderRoute(9L))
    }

    // --- PART 3: Mind Movie MP4 327:27:15 duration bug regression ---

    @Test
    fun exportTimestampNormalizerProducesZeroBasedMonotonicTimestamps() {
        val totalDurationUs = 32_000_000L // 32 seconds
        val normalizer = ExportTimestampNormalizer(fps = 24, totalDurationUs = totalDurationUs)

        val firstVideo = normalizer.nextVideoPtsUs()
        val secondVideo = normalizer.nextVideoPtsUs()
        assertEquals(0L, firstVideo)
        assertTrue(secondVideo > firstVideo)
        assertEquals(41_666L, secondVideo)

        // Repeat through entire 32s video (768 frames) and ensure final PTS never jumps to device uptime
        var lastPts = secondVideo
        repeat(766) {
            val next = normalizer.nextVideoPtsUs()
            assertTrue("Timestamps must remain strictly monotonic", next > lastPts)
            assertTrue("Timestamp must never exceed movie duration", next <= totalDurationUs)
            lastPts = next
        }
        assertTrue("Expected final video timestamp near 32s, got $lastPts us", lastPts in 31_000_000L..32_000_000L)
    }

    @Test
    fun exportTimestampNormalizerTruncatesAudioExceedingVideoDuration() {
        val totalDurationUs = 32_000_000L
        val normalizer = ExportTimestampNormalizer(fps = 24, totalDurationUs = totalDurationUs)

        assertNotNull(normalizer.normalizeAudioPtsUs(0L))
        assertNotNull(normalizer.normalizeAudioPtsUs(16_000_000L))
        assertNotNull(normalizer.normalizeAudioPtsUs(32_000_000L))
        // Audio exceeding movie duration must be rejected so MP4 never stretches
        assertNull(normalizer.normalizeAudioPtsUs(35_000_000L))
        // Corrupted CLOCK_MONOTONIC timestamp (327:27:15) must also be rejected
        val uptimeUs = 1_178_835_000_000L
        assertNull(normalizer.normalizeAudioPtsUs(uptimeUs))
    }

    @Test
    fun exportDurationValidatorRejectsCorrupted327HourDuration() {
        assertTrue(ExportDurationValidator.isDurationValid(actualDurationMs = 32_100L, expectedDurationMs = 32_000L))
        assertTrue(ExportDurationValidator.isDurationValid(actualDurationMs = 31_500L, expectedDurationMs = 32_000L))
        val corruptedMs = 1_178_835_000L // 327:27:15
        assertFalse(ExportDurationValidator.isDurationValid(actualDurationMs = corruptedMs, expectedDurationMs = 32_000L))
        assertFalse(ExportDurationValidator.isDurationValid(actualDurationMs = 0L, expectedDurationMs = 32_000L))
    }

    // --- PART 4: Longest streak calculation ---

    @Test
    fun longestStreakCalculatorFindsHistoricalBestStreak() {
        val records = listOf(
            DailyProgress("2026-12-01", 3, 3, "", 0),
            DailyProgress("2026-12-02", 3, 3, "", 0),
            DailyProgress("2026-12-03", 3, 3, "", 0),
            DailyProgress("2026-12-04", 3, 3, "", 0), // 4-day streak
            DailyProgress("2026-12-05", 1, 3, "", 0), // broken
            DailyProgress("2026-12-10", 2, 2, "", 0),
            DailyProgress("2026-12-11", 2, 2, "", 0), // 2-day current streak
        )
        assertEquals(4, RitualProgressCalculator.calculateLongestStreakDays(records))
        assertEquals(0, RitualProgressCalculator.calculateLongestStreakDays(emptyList()))
    }
}

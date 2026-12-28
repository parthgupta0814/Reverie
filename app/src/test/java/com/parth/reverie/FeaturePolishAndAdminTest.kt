package com.parth.reverie

import com.parth.reverie.core.audio.DuckingCurveCalculator
import com.parth.reverie.core.navigation.ReverieRoutes
import com.parth.reverie.domain.models.AdminAnalyticsCalculator
import com.parth.reverie.domain.models.AdminConstants
import com.parth.reverie.domain.models.AdminUserSummary
import com.parth.reverie.domain.models.MindMovieOrientation
import com.parth.reverie.domain.models.UserActivityDayRecord
import com.parth.reverie.features.mindmovie.export.ExportFileNameHelper
import com.parth.reverie.features.mindmovie.export.ExportFrameLayoutCalculator
import com.parth.reverie.features.mindmovie.export.ExportPcmAudioMixer
import com.parth.reverie.features.mindmovie.export.ExportResolutionSelector
import com.parth.reverie.features.mindmovie.player.MindMovieExportCapability
import com.parth.reverie.features.rituals.breathing.BreathingTimerUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import kotlin.math.abs

class FeaturePolishAndAdminTest {

    // --- PART 1: Breathing Timer UI Cleanup ---

    @Test
    fun breathingUiStateHasNoAnimationToggleProperty() {
        val fields = BreathingTimerUiState::class.java.declaredFields.map { it.name }
        assertFalse(fields.contains("animationsEnabled"))
    }

    // --- PART 2: Native Mind Movie MP4 Export ---

    @Test
    fun exportCapabilityEnabled() {
        assertTrue(MindMovieExportCapability.IS_AVAILABLE)
    }

    @Test
    fun exportResolutionSelects1080pWithFallbackTo720p() {
        val landscape1080 = ExportResolutionSelector.selectSupported(MindMovieOrientation.LANDSCAPE) { _, _ -> true }
        assertEquals(1920, landscape1080.width)
        assertEquals(1080, landscape1080.height)

        val portrait1080 = ExportResolutionSelector.selectSupported(MindMovieOrientation.PORTRAIT) { _, _ -> true }
        assertEquals(1080, portrait1080.width)
        assertEquals(1920, portrait1080.height)

        val fallback720 = ExportResolutionSelector.selectSupported(MindMovieOrientation.LANDSCAPE) { w, h -> w <= 1280 && h <= 720 }
        assertEquals(1280, fallback720.width)
        assertEquals(720, fallback720.height)
    }

    @Test
    fun exportStorageEstimateHasMinimumSafetyBuffer() {
        val res = ExportResolutionSelector.candidatesFor(MindMovieOrientation.LANDSCAPE).first()
        val est = ExportResolutionSelector.estimateRequiredBytes(12, res)
        assertTrue("Expected at least 30 MB headroom", est >= 30L * 1024L * 1024L)
    }

    @Test
    fun exportFrameFitRectPreservesAspectRatioWithoutStretching() {
        // Vertical 1000x2000 image placed inside 1920x1080 landscape frame
        val rect = ExportFrameLayoutCalculator.computeFitRect(
            srcWidth = 1000,
            srcHeight = 2000,
            canvasWidth = 1920,
            canvasHeight = 1080,
            zoomScale = 1.0f,
        )
        assertEquals(1080f, rect.height, 0.5f)
        assertEquals(540f, rect.width, 0.5f)
        // Centered horizontally
        assertEquals(690f, rect.left, 0.5f)
    }

    @Test
    fun exportFrameVisualsComputeKenBurnsCrossfadeAndAffirmationAlpha() {
        val start = ExportFrameLayoutCalculator.computeSlideVisuals(0L, 6000L, hasNextSlide = true, isFirstSlide = true)
        assertEquals(1.0f, start.kenBurnsScale, 0.001f)
        assertEquals(0f, start.affirmationAlpha, 0.001f)
        assertEquals(0f, start.crossfadeNextAlpha, 0.001f)

        val mid = ExportFrameLayoutCalculator.computeSlideVisuals(3000L, 6000L, hasNextSlide = true, isFirstSlide = false)
        assertTrue(mid.kenBurnsScale > 1.02f)
        assertEquals(1f, mid.affirmationAlpha, 0.001f)
        assertEquals(0f, mid.crossfadeNextAlpha, 0.001f)

        val tail = ExportFrameLayoutCalculator.computeSlideVisuals(5800L, 6000L, hasNextSlide = true, isFirstSlide = false)
        assertTrue(tail.crossfadeNextAlpha > 0.5f)
    }

    @Test
    fun exportPcmMixerResamplesMonoToStereoAndDucksMusicDuringVoiceover() {
        val monoInput = ShortArray(2205) { 10_000 }
        val resampled = ExportPcmAudioMixer.resampleToStereo44100(monoInput, 22_050, 1)
        // 2x sample rate * 2 channels
        assertEquals(2205 * 2 * 2, resampled.size)
        assertEquals(10_000.toShort(), resampled[0])
        assertEquals(10_000.toShort(), resampled[1])

        // Verify smooth ducking toward ~25% when voiceover chunk is present
        val frames = 10_000 // ~226ms at 44.1 kHz
        val dest = ShortArray(frames * 2)
        val music = ShortArray(frames * 2) { 10_000 }
        val voice = ShortArray(frames * 2) { 0 }
        val endGain = ExportPcmAudioMixer.mixChunk(
            dest = dest,
            musicChunk = music,
            musicVolume = 1.0f,
            voiceChunk = voice,
            voiceVolume = 1.0f,
            currentDuckGain = 1.0f,
            musicEnabled = true,
        )
        assertEquals(DuckingCurveCalculator.DUCK_FACTOR, endGain, 0.005f)
        val tailSample = dest[dest.size - 2].toInt()
        assertTrue("Music should duck near 2500 (25% of 10000), got $tailSample", abs(tailSample - 2500) <= 50)
    }

    @Test
    fun exportPcmMixerPreventsClippingOverflow() {
        val dest = ShortArray(4)
        val loud = ShortArray(4) { 30_000 }
        ExportPcmAudioMixer.mixChunk(
            dest = dest,
            musicChunk = loud,
            musicVolume = 1.0f,
            voiceChunk = loud,
            voiceVolume = 1.0f,
            currentDuckGain = 1.0f,
            musicEnabled = true,
        )
        assertEquals(Short.MAX_VALUE, dest[0])
    }

    @Test
    fun exportFileNameSanitizesTitleAndEncodesAspect() {
        val name = ExportFileNameHelper.buildFileName("Dream Life: 2027!", MindMovieOrientation.PORTRAIT, "20261228_0500")
        assertEquals("Reverie_Dream_Life_2027_9x16_20261228_0500.mp4", name)
    }

    // --- PART 3: Firebase Admin Authorization & Analytics ---

    @Test
    fun adminAuthorizationRequiresVerifiedEmailOrCustomClaim() {
        assertTrue(AdminConstants.isVerifiedAdmin("parthgupta0814@gmail.com", emailVerified = true, hasAdminCustomClaim = false))
        assertTrue(AdminConstants.isVerifiedAdmin("PARTHGUPTA0814@GMAIL.COM", emailVerified = true, hasAdminCustomClaim = false))
        assertFalse(AdminConstants.isVerifiedAdmin("parthgupta0814@gmail.com", emailVerified = false, hasAdminCustomClaim = false))
        assertFalse(AdminConstants.isVerifiedAdmin("other@example.com", emailVerified = true, hasAdminCustomClaim = false))
        assertTrue(AdminConstants.isVerifiedAdmin("other@example.com", emailVerified = false, hasAdminCustomClaim = true))
    }

    @Test
    fun adminAnalyticsCalculatorCountsDistinctUidsWithoutDoubleCounting() {
        val today = LocalDate.of(2026, 12, 28)
        val todayMs = today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val tenDaysAgo = today.minusDays(10)
        val tenDaysAgoMs = tenDaysAgo.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

        val users = listOf(
            AdminUserSummary("u1", "A", "a@example.com", null, todayMs, todayMs, today.toString(), 2),
            AdminUserSummary("u2", "B", "b@example.com", null, tenDaysAgoMs, todayMs, today.toString(), 1),
            AdminUserSummary("u3", "C", "c@example.com", null, tenDaysAgoMs, tenDaysAgoMs, tenDaysAgo.toString(), 1),
        )
        val activity = listOf(
            // Duplicate entries for u1 on today must still count as 1 DAU
            UserActivityDayRecord("u1", today.toString(), sessionCount = 5),
            UserActivityDayRecord("u1", today.toString(), sessionCount = 6),
            UserActivityDayRecord("u2", today.toString(), sessionCount = 1),
            UserActivityDayRecord("u1", today.minusDays(3).toString(), sessionCount = 1),
            UserActivityDayRecord("u3", tenDaysAgo.toString(), sessionCount = 2),
            // Outside 30-day MAU window
            UserActivityDayRecord("u4", today.minusDays(45).toString(), sessionCount = 1),
        )

        val metrics = AdminAnalyticsCalculator.computeDashboardMetrics(
            users = users,
            activityDays = activity,
            today = today,
            zoneId = ZoneOffset.UTC,
            trendWindowDays = 14,
        )

        assertEquals(3, metrics.totalRegisteredUsers)
        assertEquals(2, metrics.dau) // u1, u2
        assertEquals(2, metrics.wau) // u1, u2
        assertEquals(3, metrics.mau) // u1, u2, u3 (u4 excluded)
        assertEquals(14, metrics.dailyActiveTrend.size)
        assertEquals(14, metrics.weeklyActiveTrend.size)
        assertEquals(14, metrics.monthlyActiveTrend.size)
        assertEquals(1, metrics.registrationTrend.last().value)
    }

    @Test
    fun individualActivitySummaryAndCalendarHeatmapWorkCorrectly() {
        val today = LocalDate.of(2026, 12, 28)
        val records = listOf(
            UserActivityDayRecord("u1", "2026-12-28", sessionCount = 3),
            UserActivityDayRecord("u1", "2026-12-25", sessionCount = 1),
            UserActivityDayRecord("u1", "2026-12-01", sessionCount = 2),
            UserActivityDayRecord("u1", "2026-11-10", sessionCount = 1),
        )
        val summary = AdminAnalyticsCalculator.computeIndividualSummary(records, today = today)
        assertEquals(4, summary.totalActiveDays)
        assertEquals(2, summary.activeDaysLast7)
        assertEquals(3, summary.activeDaysLast30)
        assertEquals("2026-11-10", summary.firstActiveDateIso)
        assertEquals("2026-12-28", summary.lastActiveDateIso)

        val cells = AdminAnalyticsCalculator.buildMonthCalendar(YearMonth.of(2026, 12), summary.activeDatesMap, today)
        assertEquals(0, cells.size % 7)
        val dec28 = cells.first { it.dateIso == "2026-12-28" }
        assertTrue(dec28.isActive)
        assertTrue(dec28.isToday)
        assertEquals(3, dec28.sessionCount)
    }

    @Test
    fun adminRoutesHideBottomNavigationBar() {
        assertFalse(ReverieRoutes.shouldShowBottomBar(ReverieRoutes.ADMIN_DASHBOARD))
        assertFalse(ReverieRoutes.shouldShowBottomBar(ReverieRoutes.ADMIN_USER_DETAIL))
    }
}

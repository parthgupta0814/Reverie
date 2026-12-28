package com.parth.reverie

import com.parth.reverie.core.audio.DuckingCurveCalculator
import com.parth.reverie.core.media.BitmapSampleCalculator
import com.parth.reverie.core.navigation.ReverieRoutes
import com.parth.reverie.domain.models.SLIDE_DURATION_OPTIONS
import com.parth.reverie.features.mindmovie.player.MindMovieExportCapability
import com.parth.reverie.features.mindmovie.player.MindMovieTimelineCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Milestone3MindMovieTest {

    @Test
    fun slideDurationsMatchExpectedOptions() {
        assertEquals(listOf(4, 6, 8, 12, 15), SLIDE_DURATION_OPTIONS)
    }

    @Test
    fun timelineCalculatorBuildsAccurateWindowsAndSupportsSkipAndRepeat() {
        val windows = MindMovieTimelineCalculator.buildWindows(listOf(4, 8, 6))
        assertEquals(3, windows.size)
        assertEquals(0L, windows[0].startMs)
        assertEquals(4_000L, windows[0].endMs)
        assertEquals(4_000L, windows[1].startMs)
        assertEquals(12_000L, windows[1].endMs)
        assertEquals(18_000L, windows[2].endMs)

        val midSecond = MindMovieTimelineCalculator.resolvePosition(windows, 8_000L, repeat = false)
        assertEquals(1, midSecond.slideIndex)
        assertEquals(0.5f, midSecond.slideProgress, 0.001f)
        assertFalse(midSecond.finished)

        val pastEnd = MindMovieTimelineCalculator.resolvePosition(windows, 20_000L, repeat = false)
        assertTrue(pastEnd.finished)
        assertEquals(2, pastEnd.slideIndex)

        val wrapped = MindMovieTimelineCalculator.resolvePosition(windows, 20_000L, repeat = true)
        assertFalse(wrapped.finished)
        assertEquals(0, wrapped.slideIndex)
        assertEquals(2_000L, wrapped.slideElapsedMs)

        assertEquals(12_000L, MindMovieTimelineCalculator.startMsForSlide(windows, 2))
    }

    @Test
    fun duckingCurveLowersBackgroundMusicTo25PercentDuringVoiceover() {
        val normal = DuckingCurveCalculator.targetMusicGain(0.8f, isVoiceoverPlaying = false, isFocusDucked = false)
        assertEquals(0.8f, normal, 0.001f)

        val ducked = DuckingCurveCalculator.targetMusicGain(0.8f, isVoiceoverPlaying = true, isFocusDucked = false)
        assertEquals(0.2f, ducked, 0.001f) // 25% of 0.8 = 0.2

        val steppedDown = DuckingCurveCalculator.stepVolume(0.8f, ducked, 0.05f)
        assertEquals(0.75f, steppedDown, 0.001f)

        val steppedUp = DuckingCurveCalculator.stepVolume(0.2f, 0.8f, 0.05f)
        assertEquals(0.25f, steppedUp, 0.001f)
    }

    @Test
    fun bitmapSampleCalculatorProtectsMemoryOnLargePhotos() {
        assertEquals(1, BitmapSampleCalculator.calculateInSampleSize(1200, 900, 1600))
        assertEquals(2, BitmapSampleCalculator.calculateInSampleSize(4000, 3000, 1600))
        assertEquals(8, BitmapSampleCalculator.calculateInSampleSize(8000, 6000, 1000))

        val (w, h) = BitmapSampleCalculator.scaleToMaxEdge(3200, 1600, 1600)
        assertEquals(1600, w)
        assertEquals(800, h)
    }

    @Test
    fun mindMovieSubRoutesHideBottomNavigationBar() {
        assertTrue(ReverieRoutes.shouldShowBottomBar(ReverieRoutes.MIND_MOVIE))
        assertFalse(ReverieRoutes.shouldShowBottomBar(ReverieRoutes.MIND_MOVIE_BOARD))
        assertFalse(ReverieRoutes.shouldShowBottomBar(ReverieRoutes.MIND_MOVIE_SLIDE))
        assertFalse(ReverieRoutes.shouldShowBottomBar(ReverieRoutes.MIND_MOVIE_PLAY))
    }

    @Test
    fun mp4ExportCapabilityIsHonestlyDisabled() {
        assertFalse(MindMovieExportCapability.IS_AVAILABLE)
        assertTrue(MindMovieExportCapability.UNAVAILABLE_MESSAGE.contains("MediaCodec"))
    }
}

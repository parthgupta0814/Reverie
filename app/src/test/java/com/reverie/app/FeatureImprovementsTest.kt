package com.reverie.app

import android.content.Context
import android.media.AudioManager
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.reverie.app.core.audio.AmbientSoundscapeGenerator
import com.reverie.app.core.audio.BreathingAudioEngine
import com.reverie.app.core.audio.BreathingAudioMixCalculator
import com.reverie.app.core.datastore.PreferencesDataSource
import com.reverie.app.core.navigation.ReverieRoutes
import com.reverie.app.domain.models.MindMovieOrientation
import com.reverie.app.features.rituals.breathing.BreathPhase
import com.reverie.app.features.rituals.breathing.BreathingCycleCalculator
import com.reverie.app.features.rituals.breathing.BreathingPhaseTransitionTracker
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class FeatureImprovementsTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun mindMovieOrientationParsesTogglesAndEncodesInRoute() {
        assertEquals(MindMovieOrientation.PORTRAIT, MindMovieOrientation.fromStorage(null))
        assertEquals(MindMovieOrientation.PORTRAIT, MindMovieOrientation.fromStorage("PORTRAIT"))
        assertEquals(MindMovieOrientation.LANDSCAPE, MindMovieOrientation.fromStorage("landscape"))
        assertEquals(MindMovieOrientation.LANDSCAPE, MindMovieOrientation.PORTRAIT.toggled)
        assertEquals(MindMovieOrientation.PORTRAIT, MindMovieOrientation.LANDSCAPE.toggled)

        val portraitRoute = ReverieRoutes.mindMoviePlayRoute(42L, startIndex = 1, orientation = "PORTRAIT")
        val landscapeRoute = ReverieRoutes.mindMoviePlayRoute(42L, startIndex = 2, orientation = "LANDSCAPE")
        assertTrue(portraitRoute.contains("orientation=PORTRAIT"))
        assertTrue(landscapeRoute.contains("orientation=LANDSCAPE"))
        assertTrue(landscapeRoute.contains("startIndex=2"))
        assertFalse(ReverieRoutes.shouldShowBottomBar(ReverieRoutes.MIND_MOVIE_PLAY))
    }

    @Test
    fun breathingPhaseTransitionTrackerSpeaksOncePerPhaseAndSkipsStaleAfterResume() {
        val tracker = BreathingPhaseTransitionTracker()

        assertEquals("Inhale...", BreathPhase.INHALE.spokenInstruction)
        assertEquals("Hold...", BreathPhase.HOLD.spokenInstruction)
        assertEquals("Exhale slowly...", BreathPhase.EXHALE.spokenInstruction)

        // Start of cycle 0 -> inhale fires once
        assertEquals(BreathPhase.INHALE, tracker.onSnapshot(BreathingCycleCalculator.snapshotAtElapsedMs(0L)))
        assertNull(tracker.onSnapshot(BreathingCycleCalculator.snapshotAtElapsedMs(1_500L)))
        assertNull(tracker.onSnapshot(BreathingCycleCalculator.snapshotAtElapsedMs(3_900L)))

        // Transition to Hold at 4s
        assertEquals(BreathPhase.HOLD, tracker.onSnapshot(BreathingCycleCalculator.snapshotAtElapsedMs(4_000L)))
        assertNull(tracker.onSnapshot(BreathingCycleCalculator.snapshotAtElapsedMs(6_200L)))

        // Transition to Exhale at 8s
        assertEquals(BreathPhase.EXHALE, tracker.onSnapshot(BreathingCycleCalculator.snapshotAtElapsedMs(8_050L)))
        assertNull(tracker.onSnapshot(BreathingCycleCalculator.snapshotAtElapsedMs(12_000L)))

        // Cycle 1 repeats Inhale at 14s
        assertEquals(BreathPhase.INHALE, tracker.onSnapshot(BreathingCycleCalculator.snapshotAtElapsedMs(14_000L)))

        // Resuming from background syncs silently without firing stale phase
        val resumedSnapshot = BreathingCycleCalculator.snapshotAtElapsedMs(22_500L) // Cycle 1 Exhale
        tracker.syncSilently(resumedSnapshot)
        assertNull(tracker.onSnapshot(resumedSnapshot))
        // Next true transition (Cycle 2 Inhale at 28s) fires normally
        assertEquals(BreathPhase.INHALE, tracker.onSnapshot(BreathingCycleCalculator.snapshotAtElapsedMs(28_000L)))
    }

    @Test
    fun ambientSoundscapeGeneratorProducesSmoothBoundedStereoAudioWithFade() {
        val gen = AmbientSoundscapeGenerator(sampleRate = 44_100)
        val buffer = ShortArray(4_096) // 2048 stereo frames

        // Starts smoothly from silence (no pop/click)
        val envAfterStart = gen.fillStereoPcm16(
            output = buffer,
            targetGain = 0.8f,
            fadeIn = true,
            fadeDurationMs = 500.0,
        )
        assertTrue(envAfterStart > 0.0)
        assertTrue(abs(buffer[0].toInt()) < 50)
        assertTrue(buffer.all { it in Short.MIN_VALUE..Short.MAX_VALUE })

        // Warm detuned stereo pad produces distinct left/right channels
        repeat(10) {
            gen.fillStereoPcm16(buffer, targetGain = 0.8f, fadeIn = true, fadeDurationMs = 500.0)
        }
        assertTrue((0 until 2048).any { i -> buffer[i * 2] != buffer[i * 2 + 1] })

        // Fade-out drives envelope downward smoothly toward silence
        val envPeak = gen.fillStereoPcm16(buffer, targetGain = 0.8f, fadeIn = true, fadeDurationMs = 200.0)
        val envAfterFade = gen.fillStereoPcm16(buffer, targetGain = 0.8f, fadeIn = false, fadeDurationMs = 100.0)
        assertTrue(envAfterFade < envPeak)
    }

    @Test
    fun breathingAudioMixCalculatorHandlesIndependentControlsAndDucking() {
        assertEquals(0f, BreathingAudioMixCalculator.effectiveMusicGain(false, 0.8f, false, false), 0.001f)
        assertEquals(0.8f, BreathingAudioMixCalculator.effectiveMusicGain(true, 0.8f, false, false), 0.001f)

        val voiceDucked = BreathingAudioMixCalculator.effectiveMusicGain(true, 0.8f, true, false)
        assertEquals(0.8f * BreathingAudioMixCalculator.VOICE_DUCK_FACTOR, voiceDucked, 0.001f)

        val focusDucked = BreathingAudioMixCalculator.effectiveMusicGain(true, 0.8f, false, true)
        assertEquals(0.8f * BreathingAudioMixCalculator.FOCUS_DUCK_FACTOR, focusDucked, 0.001f)
    }

    @Test
    fun breathingAudioEngineHandlesIncomingCallFocusLoss() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = BreathingAudioEngine(context)
        var interrupted = false
        engine.setOnFocusLostListener { interrupted = true }

        engine.handleAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT)
        assertTrue(interrupted)

        interrupted = false
        engine.handleAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS)
        assertTrue(interrupted)

        interrupted = false
        engine.handleAudioFocusChange(AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK)
        assertFalse(interrupted)
        engine.release()
    }

    @Test
    fun dataStorePersistsIndependentBreathingAudioPreferences() = runTest {
        val scope = TestScope(UnconfinedTestDispatcher(testScheduler))
        val file = tempFolder.newFile("breathing_prefs.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(scope = scope, produceFile = { file })
        val source = PreferencesDataSource(dataStore)

        val defaults = source.userPreferences.first()
        assertTrue(defaults.breathingMusicEnabled)
        assertTrue(defaults.breathingVoiceEnabled)

        source.setBreathingAudioPreferences(
            musicEnabled = false,
            voiceEnabled = true,
            musicVolume = 0.35f,
            voiceVolume = 0.9f,
        )
        val updated = source.userPreferences.first()
        assertFalse(updated.breathingMusicEnabled)
        assertTrue(updated.breathingVoiceEnabled)
        assertEquals(0.35f, updated.breathingMusicVolume, 0.001f)
        assertEquals(0.9f, updated.breathingVoiceVolume, 0.001f)
    }
}

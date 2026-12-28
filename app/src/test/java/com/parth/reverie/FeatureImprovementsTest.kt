package com.parth.reverie

import android.content.Context
import android.media.AudioManager
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import com.parth.reverie.core.audio.AmbientSoundscapeGenerator
import com.parth.reverie.core.audio.BreathingAudioEngine
import com.parth.reverie.core.audio.BreathingAudioMixCalculator
import com.parth.reverie.core.audio.MindMovieAudioMixer
import com.parth.reverie.core.datastore.PreferencesDataSource
import com.parth.reverie.core.navigation.ReverieRoutes
import com.parth.reverie.domain.models.AudioRecording
import com.parth.reverie.domain.models.MindMovieOrientation
import com.parth.reverie.domain.models.MindMovieSlideItem
import com.parth.reverie.domain.models.VisionBoard
import com.parth.reverie.domain.models.VisionBoardDetail
import com.parth.reverie.domain.models.VisionSlide
import com.parth.reverie.domain.repositories.VisionBoardRepository
import com.parth.reverie.features.mindmovie.player.MindMoviePlayerViewModel
import com.parth.reverie.features.rituals.breathing.BreathPhase
import com.parth.reverie.features.rituals.breathing.BreathingCycleCalculator
import com.parth.reverie.features.rituals.breathing.BreathingPhaseTransitionTracker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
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
        assertEquals(MindMovieOrientation.LANDSCAPE, MindMovieOrientation.fromStorage(null))
        assertEquals(MindMovieOrientation.PORTRAIT, MindMovieOrientation.fromStorage("PORTRAIT"))
        assertEquals(MindMovieOrientation.LANDSCAPE, MindMovieOrientation.fromStorage("landscape"))
        assertEquals(MindMovieOrientation.LANDSCAPE, MindMovieOrientation.PORTRAIT.toggled)
        assertEquals(MindMovieOrientation.PORTRAIT, MindMovieOrientation.LANDSCAPE.toggled)

        val defaultRoute = ReverieRoutes.mindMoviePlayRoute(42L, startIndex = 1)
        val portraitRoute = ReverieRoutes.mindMoviePlayRoute(42L, startIndex = 1, orientation = "PORTRAIT")
        assertTrue(defaultRoute.contains("orientation=LANDSCAPE"))
        assertTrue(portraitRoute.contains("orientation=PORTRAIT"))
        assertTrue(defaultRoute.contains("startIndex=1"))
        assertFalse(ReverieRoutes.shouldShowBottomBar(ReverieRoutes.MIND_MOVIE_PLAY))
    }

    @Test
    fun mindMoviePlayerDefaultsToLandscapeAndPreservesPlaybackOnOrientationToggle() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        Dispatchers.setMain(dispatcher)
        try {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val mixer = MindMovieAudioMixer(context)
            val board = VisionBoard(
                id = 7L,
                title = "Morning Focus",
                description = "",
                coverImagePath = null,
                slideDurationSeconds = 4,
            )
            val slides = listOf(
                MindMovieSlideItem(
                    slide = VisionSlide(1L, 7L, null, null, "", "First", 0, durationSeconds = 4),
                ),
                MindMovieSlideItem(
                    slide = VisionSlide(2L, 7L, null, null, "", "Second", 1, durationSeconds = 4),
                ),
            )
            val repo = FakeMindMovieRepository(VisionBoardDetail(board, slides))
            val savedState = SavedStateHandle(
                mapOf<String, Any>(
                    "boardId" to 7L,
                    "startIndex" to 0,
                    MindMoviePlayerViewModel.KEY_SAVED_ELAPSED_MS to 6_000L,
                ),
            )
            val vm = MindMoviePlayerViewModel(savedState, repo, mixer)
            runCurrent()

            assertEquals(MindMovieOrientation.LANDSCAPE, vm.uiState.value.orientation)
            assertTrue(vm.uiState.value.isPlaying)
            assertEquals(1, vm.uiState.value.position.slideIndex)
            val elapsedBefore = savedState.get<Long>(MindMoviePlayerViewModel.KEY_SAVED_ELAPSED_MS) ?: 0L
            assertTrue(elapsedBefore >= 6_000L)

            // Toggle to Portrait: keeps playing, preserves slide & elapsed progress
            vm.toggleOrientation()
            assertEquals(MindMovieOrientation.PORTRAIT, vm.uiState.value.orientation)
            assertEquals("PORTRAIT", savedState.get<String>(MindMoviePlayerViewModel.KEY_SAVED_ORIENTATION))
            assertTrue(vm.uiState.value.isPlaying)
            assertEquals(1, vm.uiState.value.position.slideIndex)
            val elapsedInPortrait = savedState.get<Long>(MindMoviePlayerViewModel.KEY_SAVED_ELAPSED_MS) ?: 0L
            assertTrue(elapsedInPortrait >= elapsedBefore)

            // Toggle back to Landscape: still playing, elapsed progress never reset
            vm.toggleOrientation()
            assertEquals(MindMovieOrientation.LANDSCAPE, vm.uiState.value.orientation)
            assertEquals("LANDSCAPE", savedState.get<String>(MindMoviePlayerViewModel.KEY_SAVED_ORIENTATION))
            assertTrue(vm.uiState.value.isPlaying)
            assertEquals(1, vm.uiState.value.position.slideIndex)
            val elapsedBackLandscape = savedState.get<Long>(MindMoviePlayerViewModel.KEY_SAVED_ELAPSED_MS) ?: 0L
            assertTrue(elapsedBackLandscape >= elapsedInPortrait)

            vm.stopAndRelease()
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun breathingPhaseTransitionTrackerSpeaksOncePerPhaseAndSkipsStaleAfterResume() {
        val tracker = BreathingPhaseTransitionTracker()

        assertEquals("Inhale...", BreathPhase.INHALE.spokenInstruction)
        assertEquals("Hold...", BreathPhase.HOLD.spokenInstruction)
        assertEquals("Exhale slowly...", BreathPhase.EXHALE.spokenInstruction)

        // Start of cycle 0 -> inhale fires once (0..4999ms)
        assertEquals(BreathPhase.INHALE, tracker.onSnapshot(BreathingCycleCalculator.snapshotAtElapsedMs(0L)))
        assertNull(tracker.onSnapshot(BreathingCycleCalculator.snapshotAtElapsedMs(2_000L)))
        assertNull(tracker.onSnapshot(BreathingCycleCalculator.snapshotAtElapsedMs(4_999L)))

        // Transition to Hold at 5s (5000..8999ms)
        assertEquals(BreathPhase.HOLD, tracker.onSnapshot(BreathingCycleCalculator.snapshotAtElapsedMs(5_000L)))
        assertNull(tracker.onSnapshot(BreathingCycleCalculator.snapshotAtElapsedMs(7_200L)))
        assertNull(tracker.onSnapshot(BreathingCycleCalculator.snapshotAtElapsedMs(8_999L)))

        // Transition to Exhale at 9s (9000..13999ms)
        assertEquals(BreathPhase.EXHALE, tracker.onSnapshot(BreathingCycleCalculator.snapshotAtElapsedMs(9_000L)))
        assertNull(tracker.onSnapshot(BreathingCycleCalculator.snapshotAtElapsedMs(12_000L)))
        assertNull(tracker.onSnapshot(BreathingCycleCalculator.snapshotAtElapsedMs(13_999L)))

        // Cycle 1 repeats Inhale at 14s
        assertEquals(BreathPhase.INHALE, tracker.onSnapshot(BreathingCycleCalculator.snapshotAtElapsedMs(14_000L)))

        // Resuming from background syncs silently without firing stale phase
        val resumedSnapshot = BreathingCycleCalculator.snapshotAtElapsedMs(23_500L) // Cycle 1 Exhale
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

private class FakeMindMovieRepository(
    private val detail: VisionBoardDetail,
) : VisionBoardRepository {
    override fun observeBoards(): Flow<List<VisionBoard>> = flowOf(listOf(detail.board))
    override fun observeBoardDetail(boardId: Long): Flow<VisionBoardDetail?> =
        flowOf(if (boardId == detail.board.id) detail else null)
    override suspend fun getBoardById(boardId: Long): VisionBoard? =
        if (boardId == detail.board.id) detail.board else null
    override suspend fun createBoard(title: String, description: String): Long = detail.board.id
    override suspend fun updateBoard(board: VisionBoard) = Unit
    override suspend fun duplicateBoard(boardId: Long): Long? = null
    override suspend fun deleteBoard(boardId: Long) = Unit
    override suspend fun updateBoardMusic(
        boardId: Long,
        musicPath: String?,
        musicTitle: String,
        enabled: Boolean,
        volume: Float,
    ) = Unit
    override suspend fun updateBoardRepeat(boardId: Long, repeatEnabled: Boolean) = Unit
    override suspend fun addSlide(
        boardId: Long,
        imagePath: String?,
        thumbnailPath: String?,
        affirmationText: String,
        durationSeconds: Int,
    ): Long = 0L
    override suspend fun updateSlide(
        slideId: Long,
        imagePath: String?,
        thumbnailPath: String?,
        affirmationText: String,
        caption: String,
        durationSeconds: Int,
    ) = Unit
    override suspend fun reorderSlides(boardId: Long, orderedSlideIds: List<Long>) = Unit
    override suspend fun deleteSlide(slideId: Long) = Unit
    override suspend fun attachVoiceover(
        slideId: Long,
        filePath: String,
        durationMs: Long,
        title: String,
    ): AudioRecording = AudioRecording(1L, filePath, durationMs, title, AudioRecording.LINKED_TYPE_VISION_SLIDE, slideId, 0L)
    override suspend fun deleteVoiceover(slideId: Long) = Unit
    override suspend fun getRecordingById(recordingId: Long): AudioRecording? = null
}


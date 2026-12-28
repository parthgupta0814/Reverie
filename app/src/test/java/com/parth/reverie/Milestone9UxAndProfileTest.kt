package com.parth.reverie

import com.parth.reverie.core.common.TimeProvider
import com.parth.reverie.core.firebase.RecentLoginRequiredException
import com.parth.reverie.core.firebase.ReverieAuthService
import com.parth.reverie.core.navigation.ReverieRoutes
import com.parth.reverie.domain.models.DailyProgress
import com.parth.reverie.domain.models.GoalSelectionCodec
import com.parth.reverie.domain.models.MainIntention
import com.parth.reverie.domain.models.Ritual
import com.parth.reverie.domain.models.RitualEntry
import com.parth.reverie.domain.models.RitualSession
import com.parth.reverie.domain.models.RitualType
import com.parth.reverie.domain.models.SessionStatus
import com.parth.reverie.domain.models.ThemeMode
import com.parth.reverie.domain.models.UserPreferences
import com.parth.reverie.domain.models.UserProfile
import com.parth.reverie.domain.repositories.PreferencesRepository
import com.parth.reverie.domain.repositories.RitualRepository
import com.parth.reverie.domain.repositories.UserProfileRepository
import com.parth.reverie.domain.usecases.ObservePreferencesUseCase
import com.parth.reverie.domain.usecases.ObserveUserProfileUseCase
import com.parth.reverie.domain.usecases.SaveUserProfileUseCase
import com.parth.reverie.features.rituals.RitualsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

@OptIn(ExperimentalCoroutinesApi::class)
class Milestone9UxAndProfileTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun manageAccountRouteHidesBottomBarAndDiffersFromSettings() {
        assertFalse(ReverieRoutes.shouldShowBottomBar(ReverieRoutes.MANAGE_ACCOUNT))
        assertFalse(ReverieRoutes.shouldShowBottomBar(ReverieRoutes.SETTINGS))
        assertTrue(ReverieRoutes.MANAGE_ACCOUNT != ReverieRoutes.SETTINGS)
        assertTrue(ReverieRoutes.shouldShowBottomBar(ReverieRoutes.RITUALS))
    }

    @Test
    fun saveDailyIntentionUpdatesHomeStateAndPreservesProfileMetadata() = runTest {
        val profileRepo = InMemoryProfileRepo(
            UserProfile(
                displayName = "Parth",
                primaryIntention = MainIntention.WELLBEING.id,
                selectedGoalIds = listOf(MainIntention.WELLBEING.id),
                customIntention = "Move gently",
                avatarUrl = "https://example.com/avatar.jpg",
                avatarLocalPath = "/data/user/avatar.jpg",
                email = "parth@example.com",
                createdAtEpochMs = 100L,
                updatedAtEpochMs = 100L,
            ),
        )
        val prefsRepo = InMemoryPrefsRepo(
            UserPreferences(
                userName = "Parth",
                primaryIntentionId = MainIntention.WELLBEING.id,
                selectedGoalIds = listOf(MainIntention.WELLBEING.id),
                customIntention = "Move gently",
                avatarUrl = "https://example.com/avatar.jpg",
                avatarLocalPath = "/data/user/avatar.jpg",
            ),
        )
        val timeProvider = FixedTimeProvider()
        val vm = RitualsViewModel(
            observeUserProfileUseCase = ObserveUserProfileUseCase(profileRepo),
            observePreferencesUseCase = ObservePreferencesUseCase(prefsRepo),
            ritualRepository = EmptyRitualRepo(),
            timeProvider = timeProvider,
            saveUserProfileUseCase = SaveUserProfileUseCase(profileRepo, prefsRepo, timeProvider),
        )

        val initial = vm.uiState.first { !it.isLoading }
        assertEquals("Parth", initial.displayName)
        assertEquals("https://example.com/avatar.jpg", initial.avatarUrl)

        vm.saveDailyIntention(
            selectedGoalIds = listOf(MainIntention.STUDY_CAREER.id, MainIntention.MINDFULNESS.id),
            customIntention = "Stay grounded and ship thoughtfully.",
        )
        advanceUntilIdle()

        val updated = vm.uiState.first { it.intentionSavedTick == 1 }
        assertEquals("Stay grounded and ship thoughtfully.", updated.customIntention)
        assertEquals("Stay grounded and ship thoughtfully.", updated.intentionText)
        assertEquals(
            listOf(MainIntention.STUDY_CAREER.id, MainIntention.MINDFULNESS.id),
            updated.selectedGoalIds,
        )
        assertEquals("Parth", updated.displayName)
        assertEquals("https://example.com/avatar.jpg", updated.avatarUrl)
        assertEquals("/data/user/avatar.jpg", updated.avatarLocalPath)
        assertEquals("parth@example.com", updated.email)
    }

    @Test
    fun saveDailyIntentionAllowsClearingCustomIntentionSafely() = runTest {
        val profileRepo = InMemoryProfileRepo(
            UserProfile(
                displayName = "Aria",
                primaryIntention = MainIntention.PERSONAL_GROWTH.id,
                selectedGoalIds = listOf(MainIntention.PERSONAL_GROWTH.id),
                customIntention = "Old focus",
                email = "aria@example.com",
            ),
        )
        val prefsRepo = InMemoryPrefsRepo(
            UserPreferences(
                userName = "Aria",
                primaryIntentionId = MainIntention.PERSONAL_GROWTH.id,
                selectedGoalIds = listOf(MainIntention.PERSONAL_GROWTH.id),
                customIntention = "Old focus",
            ),
        )
        val timeProvider = FixedTimeProvider()
        val vm = RitualsViewModel(
            observeUserProfileUseCase = ObserveUserProfileUseCase(profileRepo),
            observePreferencesUseCase = ObservePreferencesUseCase(prefsRepo),
            ritualRepository = EmptyRitualRepo(),
            timeProvider = timeProvider,
            saveUserProfileUseCase = SaveUserProfileUseCase(profileRepo, prefsRepo, timeProvider),
        )
        vm.uiState.first { !it.isLoading }

        vm.saveDailyIntention(
            selectedGoalIds = listOf(MainIntention.PERSONAL_GROWTH.id),
            customIntention = "   ",
        )
        advanceUntilIdle()

        val updated = vm.uiState.first { it.intentionSavedTick == 1 }
        assertEquals("", updated.customIntention)
        assertEquals("Aria", updated.displayName)
        assertEquals("aria@example.com", updated.email)
    }

    @Test
    fun recentLoginRequiredThresholdAndExceptionAreWellDefined() {
        assertTrue(ReverieAuthService.RECENT_LOGIN_MAX_AGE_MS in 60_000L..300_000L)
        val ex = RecentLoginRequiredException()
        assertTrue(ex.message!!.contains("verify", ignoreCase = true))
    }

    @Test
    fun goalSelectionCodecSupportsMultiSelectToggleAndClear() {
        val step1 = GoalSelectionCodec.toggle(emptyList(), MainIntention.CREATIVITY.id)
        val step2 = GoalSelectionCodec.toggle(step1, MainIntention.INNER_PEACE.id)
        assertEquals(listOf(MainIntention.CREATIVITY.id, MainIntention.INNER_PEACE.id), step2)
        val step3 = GoalSelectionCodec.toggle(step2, MainIntention.CREATIVITY.id)
        assertEquals(listOf(MainIntention.INNER_PEACE.id), step3)
        val encoded = GoalSelectionCodec.encode(step3)
        assertEquals(listOf(MainIntention.INNER_PEACE.id), GoalSelectionCodec.decode(encoded))
    }

    private class FixedTimeProvider : TimeProvider {
        override fun nowEpochMs(): Long = 1_766_900_000_000L
        override fun today(): LocalDate = LocalDate.of(2026, 12, 28)
        override fun currentTime(): LocalTime = LocalTime.of(14, 30)
    }

    private class InMemoryProfileRepo(initial: UserProfile? = null) : UserProfileRepository {
        private val state = MutableStateFlow(initial)
        override fun observeProfile(): Flow<UserProfile?> = state
        override suspend fun getProfile(): UserProfile? = state.value
        override suspend fun saveProfile(profile: UserProfile) {
            state.value = profile
        }
    }

    private class InMemoryPrefsRepo(initial: UserPreferences = UserPreferences()) : PreferencesRepository {
        private val state = MutableStateFlow(initial)
        override val preferences: Flow<UserPreferences> = state

        override suspend fun saveOnboardingResult(
            userName: String,
            primaryIntentionId: String,
            customIntention: String,
            selectedGoalIds: List<String>,
            avatarUrl: String?,
            avatarLocalPath: String?,
            uid: String,
        ) {
            val goals = if (selectedGoalIds.isNotEmpty()) selectedGoalIds else listOfNotNull(primaryIntentionId.takeIf { it.isNotBlank() })
            state.value = state.value.copy(
                onboardingCompleted = true,
                onboardingCompletedForUid = uid,
                userName = userName,
                primaryIntentionId = goals.firstOrNull().orEmpty(),
                selectedGoalIds = goals,
                customIntention = customIntention,
                avatarUrl = avatarUrl ?: state.value.avatarUrl,
                avatarLocalPath = avatarLocalPath ?: state.value.avatarLocalPath,
            )
        }

        override suspend fun updateUserProfileSummary(
            userName: String,
            primaryIntentionId: String,
            customIntention: String,
            selectedGoalIds: List<String>,
            avatarUrl: String?,
            avatarLocalPath: String?,
        ) {
            val goals = if (selectedGoalIds.isNotEmpty()) selectedGoalIds else listOfNotNull(primaryIntentionId.takeIf { it.isNotBlank() })
            state.value = state.value.copy(
                userName = userName,
                primaryIntentionId = goals.firstOrNull().orEmpty(),
                selectedGoalIds = goals,
                customIntention = customIntention,
                avatarUrl = avatarUrl ?: state.value.avatarUrl,
                avatarLocalPath = avatarLocalPath ?: state.value.avatarLocalPath,
            )
        }

        override suspend fun setThemeMode(themeMode: ThemeMode) {
            state.value = state.value.copy(themeMode = themeMode)
        }

        override suspend fun setDailyReminders(enabled: Boolean, hour: Int, minute: Int) {
            state.value = state.value.copy(
                dailyRemindersEnabled = enabled,
                reminderHour = hour,
                reminderMinute = minute,
            )
        }

        override suspend fun setAudioPreferences(ambientEnabled: Boolean, volume: Float) {
            state.value = state.value.copy(
                audioAmbientEnabled = ambientEnabled,
                audioVolume = volume,
            )
        }

        override suspend fun setBreathingAudioPreferences(
            musicEnabled: Boolean,
            voiceEnabled: Boolean,
            musicVolume: Float,
            voiceVolume: Float,
        ) {
            state.value = state.value.copy(
                breathingMusicEnabled = musicEnabled,
                breathingVoiceEnabled = voiceEnabled,
                breathingMusicVolume = musicVolume,
                breathingVoiceVolume = voiceVolume,
            )
        }

        override suspend fun setCloudSyncMetadata(lastSyncedAtEpochMs: Long, lastSyncError: String) {
            state.value = state.value.copy(
                lastSyncedAtEpochMs = lastSyncedAtEpochMs,
                lastSyncError = lastSyncError,
            )
        }

        override suspend fun setCloudAutoSyncEnabled(enabled: Boolean) {
            state.value = state.value.copy(cloudAutoSyncEnabled = enabled)
        }

        override suspend fun resetOnboardingForDebug() {
            state.value = state.value.copy(onboardingCompleted = false)
        }
    }

    private class EmptyRitualRepo : RitualRepository {
        private val rituals = MutableStateFlow<List<Ritual>>(emptyList())
        private val sessions = MutableStateFlow<List<RitualSession>>(emptyList())
        private val entries = MutableStateFlow<List<RitualEntry>>(emptyList())
        private val progress = MutableStateFlow<DailyProgress?>(null)
        private val allProgress = MutableStateFlow<List<DailyProgress>>(emptyList())

        override fun observeRituals(): Flow<List<Ritual>> = rituals
        override fun observeAllRituals(): Flow<List<Ritual>> = rituals
        override fun observeRitualById(id: Long): Flow<Ritual?> = MutableStateFlow(null)
        override suspend fun getRitualById(id: Long): Ritual? = null
        override suspend fun getEnabledRitualsOnce(): List<Ritual> = rituals.value
        override suspend fun countRitualsByType(type: RitualType): Int = 0
        override suspend fun saveRitual(ritual: Ritual): Long = 1L
        override suspend fun setRitualEnabled(id: Long, enabled: Boolean) = Unit
        override suspend fun updateRitualAffirmation(id: Long, affirmation: String) = Unit
        override suspend fun updateRitualReminders(id: Long, enabled: Boolean, reminderTimesCsv: String, scheduleDaysMask: Int) = Unit
        override suspend fun deleteRitual(id: Long) = Unit

        override fun observeSessionsForDate(dateIso: String): Flow<List<RitualSession>> = sessions
        override fun observeSessionsForRitual(ritualId: Long): Flow<List<RitualSession>> = sessions
        override fun observeSession(ritualId: Long, dateIso: String, sessionIndex: Int): Flow<RitualSession?> = MutableStateFlow(null)
        override suspend fun getOrCreateSession(ritual: Ritual, dateIso: String, sessionIndex: Int): RitualSession =
            error("Unused in this test")
        override suspend fun saveSessionDraft(sessionId: Long, draftText: String) = Unit
        override suspend fun updateSessionStatus(sessionId: Long, status: SessionStatus) = Unit
        override suspend fun updateSessionAffirmation(sessionId: Long, affirmation: String) = Unit
        override suspend fun recordRepetition(sessionId: Long, promptText: String, responseText: String): RitualSession? = null

        override fun observeEntriesForSession(sessionId: Long): Flow<List<RitualEntry>> = entries
        override fun observeEntriesForRitual(ritualId: Long): Flow<List<RitualEntry>> = entries

        override fun observeDailyProgress(dateIso: String): Flow<DailyProgress?> = progress
        override fun observeAllDailyProgress(): Flow<List<DailyProgress>> = allProgress
        override suspend fun upsertDailyProgress(progress: DailyProgress) = Unit
    }
}

package com.parth.reverie

import com.parth.reverie.core.common.TimeProvider
import com.parth.reverie.domain.models.DailyProgress
import com.parth.reverie.domain.models.MainIntention
import com.parth.reverie.domain.models.Ritual
import com.parth.reverie.domain.models.ThemeMode
import com.parth.reverie.domain.models.UserPreferences
import com.parth.reverie.domain.models.UserProfile
import com.parth.reverie.domain.repositories.PreferencesRepository
import com.parth.reverie.domain.repositories.RitualRepository
import com.parth.reverie.domain.repositories.UserProfileRepository
import com.parth.reverie.domain.usecases.CompleteOnboardingUseCase
import com.parth.reverie.domain.usecases.ObservePreferencesUseCase
import com.parth.reverie.domain.usecases.ObserveUserProfileUseCase
import com.parth.reverie.features.onboarding.OnboardingStep
import com.parth.reverie.features.onboarding.OnboardingViewModel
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
class OnboardingAndRitualsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeProfileRepo: FakeUserProfileRepository
    private lateinit var fakePrefsRepo: FakePreferencesRepository
    private lateinit var fakeRitualRepo: FakeRitualRepository
    private lateinit var fakeTimeProvider: FakeTimeProvider

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeProfileRepo = FakeUserProfileRepository()
        fakePrefsRepo = FakePreferencesRepository()
        fakeRitualRepo = FakeRitualRepository()
        fakeTimeProvider = FakeTimeProvider()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun onboardingPersistsNameAndIntentionAcrossSteps() = runTest {
        val vm = OnboardingViewModel(
            CompleteOnboardingUseCase(fakeProfileRepo, fakePrefsRepo, fakeTimeProvider),
        )

        assertEquals(OnboardingStep.WELCOME, vm.uiState.value.currentStep)
        assertFalse(vm.onPreviousStep())

        vm.onNameChanged("  Elena  ")
        vm.onNextStep()
        assertEquals(OnboardingStep.INTENTION, vm.uiState.value.currentStep)

        vm.onIntentionSelected(MainIntention.PERSONAL_GROWTH)
        vm.onNextStep()
        assertEquals(OnboardingStep.READY, vm.uiState.value.currentStep)

        assertTrue(vm.onPreviousStep())
        assertEquals(OnboardingStep.INTENTION, vm.uiState.value.currentStep)
        vm.onNextStep()

        vm.onCompleteOnboarding()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isCompleted)
        val savedProfile = fakeProfileRepo.getProfile()
        assertEquals("Elena", savedProfile?.displayName)
        assertEquals(MainIntention.PERSONAL_GROWTH.id, savedProfile?.primaryIntention)

        val savedPrefs = fakePrefsRepo.preferences.first()
        assertTrue(savedPrefs.onboardingCompleted)
        assertEquals("Elena", savedPrefs.userName)
        assertEquals(MainIntention.PERSONAL_GROWTH.id, savedPrefs.primaryIntentionId)
    }

    @Test
    fun onboardingAllowsSkippingOptionalFields() = runTest {
        val vm = OnboardingViewModel(
            CompleteOnboardingUseCase(fakeProfileRepo, fakePrefsRepo, fakeTimeProvider),
        )

        vm.onNameChanged("Temp Name")
        vm.onSkipCurrentStep()
        assertEquals(OnboardingStep.INTENTION, vm.uiState.value.currentStep)
        assertEquals("", vm.uiState.value.nameInput)

        vm.onSkipCurrentStep()
        assertEquals(OnboardingStep.READY, vm.uiState.value.currentStep)

        vm.onCompleteOnboarding()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isCompleted)
        assertTrue(fakePrefsRepo.preferences.first().onboardingCompleted)
        assertEquals("", fakeProfileRepo.getProfile()?.displayName)
    }

    @Test
    fun ritualsViewModelCombinesProfilePreferencesAndEmptyRituals() = runTest {
        fakeProfileRepo.saveProfile(
            UserProfile(
                displayName = "Aria",
                primaryIntention = MainIntention.WELLBEING.id,
                createdAtEpochMs = 1L,
                updatedAtEpochMs = 1L,
            ),
        )
        val vm = RitualsViewModel(
            observeUserProfileUseCase = ObserveUserProfileUseCase(fakeProfileRepo),
            observePreferencesUseCase = ObservePreferencesUseCase(fakePrefsRepo),
            ritualRepository = fakeRitualRepo,
            timeProvider = fakeTimeProvider,
        )

        val state = vm.uiState.first { !it.isLoading }
        assertEquals("Good morning, Aria.", state.greeting)
        assertEquals("Health & Wellbeing", state.intentionText)
        assertEquals(0, state.totalRitualsCount)
        assertEquals(0f, state.progressFraction)
    }

    private class FakeTimeProvider : TimeProvider {
        override fun nowEpochMs(): Long = 1_766_800_000_000L
        override fun today(): LocalDate = LocalDate.of(2026, 12, 27)
        override fun currentTime(): LocalTime = LocalTime.of(9, 15)
    }

    private class FakeUserProfileRepository : UserProfileRepository {
        private val profileFlow = MutableStateFlow<UserProfile?>(null)
        override fun observeProfile(): Flow<UserProfile?> = profileFlow
        override suspend fun getProfile(): UserProfile? = profileFlow.value
        override suspend fun saveProfile(profile: UserProfile) {
            profileFlow.value = profile
        }
    }

    private class FakePreferencesRepository : PreferencesRepository {
        private val flow = MutableStateFlow(UserPreferences())
        override val preferences: Flow<UserPreferences> = flow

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
            flow.value = flow.value.copy(
                onboardingCompleted = true,
                onboardingCompletedForUid = uid,
                userName = userName,
                primaryIntentionId = goals.firstOrNull().orEmpty(),
                selectedGoalIds = goals,
                customIntention = customIntention,
                avatarUrl = avatarUrl ?: flow.value.avatarUrl,
                avatarLocalPath = avatarLocalPath ?: flow.value.avatarLocalPath,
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
            flow.value = flow.value.copy(
                userName = userName,
                primaryIntentionId = goals.firstOrNull().orEmpty(),
                selectedGoalIds = goals,
                customIntention = customIntention,
                avatarUrl = avatarUrl ?: flow.value.avatarUrl,
                avatarLocalPath = avatarLocalPath ?: flow.value.avatarLocalPath,
            )
        }

        override suspend fun setThemeMode(themeMode: ThemeMode) {
            flow.value = flow.value.copy(themeMode = themeMode)
        }

        override suspend fun setDailyReminders(enabled: Boolean, hour: Int, minute: Int) {
            flow.value = flow.value.copy(
                dailyRemindersEnabled = enabled,
                reminderHour = hour,
                reminderMinute = minute,
            )
        }

        override suspend fun setAudioPreferences(ambientEnabled: Boolean, volume: Float) {
            flow.value = flow.value.copy(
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
            flow.value = flow.value.copy(
                breathingMusicEnabled = musicEnabled,
                breathingVoiceEnabled = voiceEnabled,
                breathingMusicVolume = musicVolume,
                breathingVoiceVolume = voiceVolume,
            )
        }

        override suspend fun setCloudSyncMetadata(lastSyncedAtEpochMs: Long, lastSyncError: String) {
            flow.value = flow.value.copy(
                lastSyncedAtEpochMs = lastSyncedAtEpochMs,
                lastSyncError = lastSyncError,
            )
        }

        override suspend fun setCloudAutoSyncEnabled(enabled: Boolean) {
            flow.value = flow.value.copy(cloudAutoSyncEnabled = enabled)
        }

        override suspend fun resetOnboardingForDebug() {
            flow.value = flow.value.copy(onboardingCompleted = false)
        }
    }

    private class FakeRitualRepository : RitualRepository {
        private val rituals = MutableStateFlow<List<Ritual>>(emptyList())
        private val sessions = MutableStateFlow<List<com.parth.reverie.domain.models.RitualSession>>(emptyList())
        private val entries = MutableStateFlow<List<com.parth.reverie.domain.models.RitualEntry>>(emptyList())
        private val progress = MutableStateFlow<DailyProgress?>(null)
        private val allProgress = MutableStateFlow<List<DailyProgress>>(emptyList())

        override fun observeRituals(): Flow<List<Ritual>> = rituals
        override fun observeAllRituals(): Flow<List<Ritual>> = rituals
        override fun observeRitualById(id: Long): Flow<Ritual?> = MutableStateFlow(null)
        override suspend fun getRitualById(id: Long): Ritual? = null
        override suspend fun getEnabledRitualsOnce(): List<Ritual> = rituals.value
        override suspend fun countRitualsByType(type: com.parth.reverie.domain.models.RitualType): Int = 0
        override suspend fun saveRitual(ritual: Ritual): Long = 1L
        override suspend fun setRitualEnabled(id: Long, enabled: Boolean) = Unit
        override suspend fun updateRitualAffirmation(id: Long, affirmation: String) = Unit
        override suspend fun updateRitualReminders(id: Long, enabled: Boolean, reminderTimesCsv: String, scheduleDaysMask: Int) = Unit
        override suspend fun deleteRitual(id: Long) = Unit

        override fun observeSessionsForDate(dateIso: String): Flow<List<com.parth.reverie.domain.models.RitualSession>> = sessions
        override fun observeSessionsForRitual(ritualId: Long): Flow<List<com.parth.reverie.domain.models.RitualSession>> = sessions
        override fun observeSession(ritualId: Long, dateIso: String, sessionIndex: Int): Flow<com.parth.reverie.domain.models.RitualSession?> = MutableStateFlow(null)
        override suspend fun getOrCreateSession(ritual: Ritual, dateIso: String, sessionIndex: Int): com.parth.reverie.domain.models.RitualSession =
            error("Unused in this test")
        override suspend fun saveSessionDraft(sessionId: Long, draftText: String) = Unit
        override suspend fun updateSessionStatus(sessionId: Long, status: com.parth.reverie.domain.models.SessionStatus) = Unit
        override suspend fun updateSessionAffirmation(sessionId: Long, affirmation: String) = Unit
        override suspend fun recordRepetition(sessionId: Long, promptText: String, responseText: String): com.parth.reverie.domain.models.RitualSession? = null

        override fun observeEntriesForSession(sessionId: Long): Flow<List<com.parth.reverie.domain.models.RitualEntry>> = entries
        override fun observeEntriesForRitual(ritualId: Long): Flow<List<com.parth.reverie.domain.models.RitualEntry>> = entries

        override fun observeDailyProgress(dateIso: String): Flow<DailyProgress?> = progress
        override fun observeAllDailyProgress(): Flow<List<DailyProgress>> = allProgress
        override suspend fun upsertDailyProgress(progress: DailyProgress) = Unit
    }
}

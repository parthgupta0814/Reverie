package com.parth.reverie

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.parth.reverie.core.database.ReverieDatabase
import com.parth.reverie.core.database.entity.AffirmationEntity
import com.parth.reverie.core.database.entity.AudioRecordingEntity
import com.parth.reverie.core.database.entity.CapsuleReplyEntity
import com.parth.reverie.core.database.entity.DailyProgressEntity
import com.parth.reverie.core.database.entity.FutureCapsuleEntity
import com.parth.reverie.core.database.entity.JournalEntryEntity
import com.parth.reverie.core.database.entity.RitualEntity
import com.parth.reverie.core.database.entity.RitualEntryEntity
import com.parth.reverie.core.database.entity.RitualSessionEntity
import com.parth.reverie.core.database.entity.UserProfileEntity
import com.parth.reverie.core.database.entity.VisionBoardEntity
import com.parth.reverie.core.database.entity.VisionSlideEntity
import com.parth.reverie.core.datastore.PreferencesDataSource
import com.parth.reverie.domain.models.ThemeMode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class PersistenceVerificationTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var database: ReverieDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, ReverieDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun roomDatabaseInitializesAllTwelveEntitiesAndRelations() = runTest {
        val now = 1_766_800_000_000L

        database.userProfileDao().upsertProfile(
            UserProfileEntity(
                displayName = "Noa",
                primaryIntention = "wellbeing",
                customIntention = null,
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
            ),
        )
        assertEquals("Noa", database.userProfileDao().getProfile()?.displayName)

        val ritualId = database.ritualDao().upsert(
            RitualEntity(title = "Morning Breath", createdAtEpochMs = now, updatedAtEpochMs = now),
        )
        val sessionId = database.ritualSessionDao().insert(
            RitualSessionEntity(ritualId = ritualId, dateIso = "2026-12-27", status = "COMPLETED"),
        )
        database.ritualEntryDao().insert(
            RitualEntryEntity(
                sessionId = sessionId,
                promptText = "How do you feel?",
                responseText = "Calm",
                createdAtEpochMs = now,
            ),
        )
        database.dailyProgressDao().upsert(
            DailyProgressEntity(dateIso = "2026-12-27", completedRitualsCount = 1, totalRitualsCount = 1, updatedAtEpochMs = now),
        )
        assertEquals(1, database.ritualDao().observeAll().first().size)
        assertEquals(1, database.ritualSessionDao().observeByDate("2026-12-27").first().size)
        assertEquals(1, database.ritualEntryDao().observeBySession(sessionId).first().size)
        assertEquals(1, database.dailyProgressDao().observeByDate("2026-12-27").first()?.completedRitualsCount)

        val boardId = database.visionBoardDao().upsert(
            VisionBoardEntity(title = "2027 Vision", createdAtEpochMs = now, updatedAtEpochMs = now),
        )
        database.visionSlideDao().upsert(
            VisionSlideEntity(boardId = boardId, caption = "Peaceful studio", createdAtEpochMs = now),
        )
        assertEquals(1, database.visionBoardDao().observeAll().first().size)
        assertEquals(1, database.visionSlideDao().observeByBoard(boardId).first().size)

        database.journalEntryDao().upsert(
            JournalEntryEntity(category = "gratitude", body = "Morning light", createdAtEpochMs = now, updatedAtEpochMs = now),
        )
        assertEquals(1, database.journalEntryDao().observeByCategory("gratitude").first().size)

        val capsuleId = database.futureCapsuleDao().upsert(
            FutureCapsuleEntity(title = "Next Year", body = "Keep going", unlockAtEpochMs = now + 86_400_000L, createdAtEpochMs = now),
        )
        database.capsuleReplyDao().insert(
            CapsuleReplyEntity(capsuleId = capsuleId, body = "Grateful", createdAtEpochMs = now),
        )
        assertEquals(1, database.futureCapsuleDao().observeAll().first().size)
        assertEquals(1, database.capsuleReplyDao().observeByCapsule(capsuleId).first().size)

        database.affirmationDao().upsert(
            AffirmationEntity(text = "I move with calm clarity.", category = "wellbeing", createdAtEpochMs = now),
        )
        assertEquals(1, database.affirmationDao().observeAll().first().size)

        database.audioRecordingDao().upsert(
            AudioRecordingEntity(
                filePath = "/local/sample.m4a",
                durationMs = 12_000L,
                linkedEntityType = "JOURNAL",
                linkedEntityId = 1L,
                createdAtEpochMs = now,
            ),
        )
        assertEquals(1, database.audioRecordingDao().observeForEntity("JOURNAL", 1L).first().size)
    }

    @Test
    fun dataStorePersistsOnboardingAndPreferences() = runTest {
        val testScope = TestScope(UnconfinedTestDispatcher(testScheduler))
        val file = tempFolder.newFile("reverie_test.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = testScope,
            produceFile = { file },
        )
        val source = PreferencesDataSource(dataStore)

        val initial = source.userPreferences.first()
        assertEquals(false, initial.onboardingCompleted)
        assertEquals(ThemeMode.WARM_LIGHT, initial.themeMode)

        source.saveOnboardingResult(
            userName = " Maya ",
            primaryIntentionId = "personal_growth",
            customIntention = "Read daily",
        )
        source.setThemeMode(ThemeMode.DARK)
        source.setDailyReminders(enabled = true, hour = 7, minute = 45)
        source.setAudioPreferences(ambientEnabled = false, volume = 0.4f)

        val updated = source.userPreferences.first()
        assertTrue(updated.onboardingCompleted)
        assertEquals("Maya", updated.userName)
        assertEquals("personal_growth", updated.primaryIntentionId)
        assertEquals("Read daily", updated.customIntention)
        assertEquals(ThemeMode.DARK, updated.themeMode)
        assertTrue(updated.dailyRemindersEnabled)
        assertEquals(7, updated.reminderHour)
        assertEquals(45, updated.reminderMinute)
        assertEquals(false, updated.audioAmbientEnabled)
        assertEquals(0.4f, updated.audioVolume)
    }
}

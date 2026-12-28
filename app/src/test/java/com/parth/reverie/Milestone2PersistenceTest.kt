package com.parth.reverie

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.parth.reverie.core.common.TimeProvider
import com.parth.reverie.core.database.ReverieDatabase
import com.parth.reverie.core.notifications.RitualReminderScheduler
import com.parth.reverie.data.repositories.AffirmationRepositoryImpl
import com.parth.reverie.data.repositories.RitualRepositoryImpl
import com.parth.reverie.domain.models.Ritual
import com.parth.reverie.domain.models.RitualType
import com.parth.reverie.domain.models.SessionStatus
import com.parth.reverie.domain.usecases.DeleteRitualUseCase
import com.parth.reverie.domain.usecases.EnsureDefaultRitualDataUseCase
import com.parth.reverie.domain.usecases.SaveAndScheduleRitualUseCase
import com.parth.reverie.domain.usecases.SubmitRitualRepetitionUseCase
import com.parth.reverie.domain.usecases.SyncDailyProgressUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalTime

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class Milestone2PersistenceTest {

    private lateinit var database: ReverieDatabase
    private lateinit var ritualRepository: RitualRepositoryImpl
    private lateinit var affirmationRepository: AffirmationRepositoryImpl
    private lateinit var fakeTime: FakeTimeProvider
    private lateinit var fakeScheduler: FakeReminderScheduler

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, ReverieDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        fakeTime = FakeTimeProvider()
        fakeScheduler = FakeReminderScheduler()
        ritualRepository = RitualRepositoryImpl(
            ritualDao = database.ritualDao(),
            sessionDao = database.ritualSessionDao(),
            entryDao = database.ritualEntryDao(),
            dailyProgressDao = database.dailyProgressDao(),
            timeProvider = fakeTime,
        )
        affirmationRepository = AffirmationRepositoryImpl(
            affirmationDao = database.affirmationDao(),
            timeProvider = fakeTime,
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun focusModeDraftAutoSaveAndRepetitionCompletionRecoverFromRoom() = runTest {
        val seeder = EnsureDefaultRitualDataUseCase(ritualRepository, affirmationRepository, fakeTime)
        seeder()

        val rituals = ritualRepository.observeRituals().first()
        assertEquals(1, rituals.size)
        val ritual369 = rituals.first()
        assertEquals(RitualType.SCRIPTING_369, ritual369.ritualType)

        // Open morning session (3 repetitions)
        val session = ritualRepository.getOrCreateSession(ritual369, "2026-12-27", 0)
        assertEquals(3, session.targetRepetitions)
        assertEquals(0, session.completedRepetitions)

        // Auto-save unfinished draft — MUST NOT count as a completed repetition
        ritualRepository.saveSessionDraft(session.id, "Half typed thought...")
        val recoveredDraft = ritualRepository.getOrCreateSession(ritual369, "2026-12-27", 0)
        assertEquals("Half typed thought...", recoveredDraft.draftText)
        assertEquals(0, recoveredDraft.completedRepetitions)
        assertEquals(0, ritualRepository.observeEntriesForSession(session.id).first().size)

        // Submit 3 completed repetitions
        val syncProgress = SyncDailyProgressUseCase(ritualRepository, fakeTime)
        val submitRep = SubmitRitualRepetitionUseCase(ritualRepository, syncProgress, fakeTime)
        repeat(3) { i ->
            submitRep(session.id, "Prompt", "Repetition ${i + 1}")
        }

        val completed = ritualRepository.getOrCreateSession(ritual369, "2026-12-27", 0)
        assertEquals(SessionStatus.COMPLETED, completed.status)
        assertEquals(3, completed.completedRepetitions)
        assertEquals("", completed.draftText)
        assertEquals(3, ritualRepository.observeEntriesForSession(session.id).first().size)

        // Real DailyProgress row updated (1 of 3 daily sessions complete)
        val progress = ritualRepository.observeDailyProgress("2026-12-27").first()
        assertEquals(1, progress?.completedRitualsCount)
        assertEquals(3, progress?.totalRitualsCount)
    }

    @Test
    fun ritualCrudSchedulesAndCancelsReminders() = runTest {
        val syncProgress = SyncDailyProgressUseCase(ritualRepository, fakeTime)
        val saveRitual = SaveAndScheduleRitualUseCase(ritualRepository, fakeScheduler, syncProgress, fakeTime)
        val deleteRitual = DeleteRitualUseCase(ritualRepository, fakeScheduler, syncProgress, fakeTime)

        val id = saveRitual(
            Ritual(
                id = 0L,
                title = "55x5 Focus",
                description = "",
                scheduledTimeOfDay = "MORNING",
                durationMinutes = 15,
                isEnabled = true,
                sessionsPerDay = 1,
                repetitionsPerSession = 55,
                sessionNamesCsv = "Daily",
                sessionRepetitionsCsv = "55",
                reminderEnabled = true,
                reminderTimesCsv = "08:00",
                startDateIso = "2026-12-27",
            ),
        )
        assertTrue(id in fakeScheduler.scheduledIds)

        deleteRitual(id)
        assertTrue(id in fakeScheduler.cancelledIds)
        assertEquals(0, ritualRepository.observeAllRituals().first().size)
    }

    @Test
    fun affirmationsSupportFavoritesAndCustomCrud() = runTest {
        val seeder = EnsureDefaultRitualDataUseCase(ritualRepository, affirmationRepository, fakeTime)
        seeder()

        val initial = affirmationRepository.observeAll().first()
        assertTrue(initial.isNotEmpty())
        val first = initial.first()
        assertFalse(first.isFavorite)

        affirmationRepository.setFavorite(first.id, true)
        assertTrue(affirmationRepository.observeAll().first().first { it.id == first.id }.isFavorite)

        val customId = affirmationRepository.addCustom("I am steady.", "Focus")
        affirmationRepository.updateCustom(customId, "I move steadily.", "Calm")
        val updated = affirmationRepository.observeAll().first().first { it.id == customId }
        assertEquals("I move steadily.", updated.text)
        assertEquals("Calm", updated.category)

        affirmationRepository.deleteCustom(customId)
        assertFalse(affirmationRepository.observeAll().first().any { it.id == customId })
    }

    @Test
    fun migration1To2PreservesExistingRowsAndAppliesDefaults() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_test_v1_v2.db"
        context.deleteDatabase(dbName)
        val helper = android.database.sqlite.SQLiteOpenHelper::class.java
        val sqlite = context.openOrCreateDatabase(dbName, Context.MODE_PRIVATE, null)
        try {
            sqlite.execSQL(
                "CREATE TABLE IF NOT EXISTS rituals (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL, " +
                    "description TEXT NOT NULL, scheduledTimeOfDay TEXT NOT NULL, " +
                    "durationMinutes INTEGER NOT NULL, isEnabled INTEGER NOT NULL, " +
                    "sortOrder INTEGER NOT NULL, createdAtEpochMs INTEGER NOT NULL, " +
                    "updatedAtEpochMs INTEGER NOT NULL)",
            )
            sqlite.execSQL(
                "CREATE TABLE IF NOT EXISTS ritual_sessions (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, ritualId INTEGER NOT NULL, " +
                    "dateIso TEXT NOT NULL, status TEXT NOT NULL, startedAtEpochMs INTEGER, " +
                    "completedAtEpochMs INTEGER, durationSeconds INTEGER NOT NULL)",
            )
            sqlite.execSQL(
                "CREATE TABLE IF NOT EXISTS ritual_entries (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, sessionId INTEGER NOT NULL, " +
                    "promptText TEXT NOT NULL, responseText TEXT NOT NULL, moodTag TEXT, " +
                    "createdAtEpochMs INTEGER NOT NULL)",
            )
            sqlite.execSQL(
                "INSERT INTO rituals (title, description, scheduledTimeOfDay, durationMinutes, isEnabled, sortOrder, createdAtEpochMs, updatedAtEpochMs) " +
                    "VALUES ('Legacy Ritual', 'Keep me', 'MORNING', 5, 1, 0, 100, 100)",
            )
            sqlite.execSQL(
                "INSERT INTO ritual_sessions (ritualId, dateIso, status, durationSeconds) VALUES (1, '2026-12-26', 'COMPLETED', 120)",
            )
            sqlite.execSQL(
                "INSERT INTO ritual_entries (sessionId, promptText, responseText, createdAtEpochMs) VALUES (1, 'Prompt', 'Saved entry', 100)",
            )

            val supportDb = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory()
                .create(
                    androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                        .name(dbName)
                        .callback(
                            object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(2) {
                                override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) = Unit
                                override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldV: Int, newV: Int) = Unit
                            },
                        ).build(),
                ).writableDatabase

            com.parth.reverie.core.database.DatabaseMigrations.MIGRATION_1_2.migrate(supportDb)

            supportDb.query("SELECT title, ritualType, sessionsPerDay, scheduleDaysMask FROM rituals WHERE id = 1").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Legacy Ritual", cursor.getString(0))
                assertEquals("CUSTOM", cursor.getString(1))
                assertEquals(1, cursor.getInt(2))
                assertEquals(127, cursor.getInt(3))
            }
            supportDb.query("SELECT status, targetRepetitions, completedRepetitions, draftText FROM ritual_sessions WHERE id = 1").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("COMPLETED", cursor.getString(0))
                assertEquals(1, cursor.getInt(1))
                assertEquals(0, cursor.getInt(2))
                assertEquals("", cursor.getString(3))
            }
            supportDb.query("SELECT responseText, repetitionNumber FROM ritual_entries WHERE id = 1").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Saved entry", cursor.getString(0))
                assertEquals(1, cursor.getInt(1))
            }
            supportDb.close()
        } finally {
            sqlite.close()
            context.deleteDatabase(dbName)
            @Suppress("UNUSED_VARIABLE") val unused = helper
        }
    }

    @Test
    fun audioFocusInterruptionTransitionsStateProperly() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = com.parth.reverie.core.audio.FrequencyAudioEngine(context)
        engine.handleAudioFocusChange(android.media.AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK)
        assertTrue(engine.state.value.ducked)
        engine.handleAudioFocusChange(android.media.AudioManager.AUDIOFOCUS_GAIN)
        assertFalse(engine.state.value.ducked)
        engine.handleAudioFocusChange(android.media.AudioManager.AUDIOFOCUS_LOSS)
        assertEquals(com.parth.reverie.core.audio.AudioPlaybackState.STOPPED, engine.state.value.playbackState)
    }

    private class FakeTimeProvider : TimeProvider {
        override fun nowEpochMs(): Long = 1_766_800_000_000L
        override fun today(): LocalDate = LocalDate.of(2026, 12, 27)
        override fun currentTime(): LocalTime = LocalTime.of(19, 30)
    }

    private class FakeReminderScheduler : RitualReminderScheduler {
        val scheduledIds = mutableSetOf<Long>()
        val cancelledIds = mutableSetOf<Long>()
        override fun scheduleForRitual(ritual: Ritual) {
            scheduledIds.add(ritual.id)
        }
        override fun cancelForRitual(ritualId: Long, maxSessions: Int) {
            cancelledIds.add(ritualId)
        }
        override fun hasNotificationPermission(): Boolean = true
    }
}

package com.parth.reverie

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.parth.reverie.core.database.DatabaseMigrations
import com.parth.reverie.core.database.ReverieDatabase
import com.parth.reverie.data.repositories.JournalRepositoryImpl
import com.parth.reverie.domain.models.JournalCategory
import com.parth.reverie.domain.models.JournalEntry
import com.parth.reverie.domain.models.JournalSortOrder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class Milestone4PersistenceTest {

    private lateinit var database: ReverieDatabase
    private lateinit var repository: JournalRepositoryImpl

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, ReverieDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = JournalRepositoryImpl(database.journalEntryDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun journalRepositoryPersistsSearchesFiltersSortsAndIsolatesDrafts() = runTest {
        val id1 = repository.upsertEntry(
            JournalEntry(
                category = JournalCategory.ANGEL_NUMBERS.id,
                title = "Morning clock",
                body = "Noticed repeating sequence before meeting",
                angelNumber = "1111",
                notes = "Coffee shop window",
                entryDateIso = "2026-12-01",
                entryTime24h = "11:11",
                emotionTags = listOf("hopeful", "calm"),
                createdAtEpochMs = 1_000L,
                updatedAtEpochMs = 1_000L,
            ),
        )
        val id2 = repository.upsertEntry(
            JournalEntry(
                category = JournalCategory.COINCIDENCES.id,
                title = "Old friend call",
                body = "Thought of Asha right before she texted",
                notes = "Evening train",
                entryDateIso = "2026-12-10",
                entryTime24h = "18:30",
                emotionTags = listOf("grateful", "excited"),
                createdAtEpochMs = 2_000L,
                updatedAtEpochMs = 2_000L,
            ),
        )
        // Draft must never leak into published queries or search
        repository.upsertEntry(
            JournalEntry(
                category = JournalCategory.DAILY_REFLECTIONS.id,
                title = "Unfinished draft",
                wentWellPrompt = "Quiet coffee shop morning",
                entryDateIso = "2026-12-10",
                entryTime24h = "21:00",
                emotionTags = listOf("calm"),
                isDraft = true,
                createdAtEpochMs = 3_000L,
                updatedAtEpochMs = 3_000L,
            ),
        )

        assertEquals(2, repository.observeEntries().first().size)
        assertEquals(1, repository.observeDrafts().first().size)
        assertTrue(repository.findDraftForCategoryAndDate(JournalCategory.DAILY_REFLECTIONS.id, "2026-12-10") != null)

        // Search matches notes & angel number
        assertEquals(
            listOf(id1),
            repository.searchEntries("1111", null, null, null, JournalSortOrder.NEWEST).first().map { it.id },
        )
        assertEquals(
            listOf(id1),
            repository.searchEntries("Coffee shop", null, null, null, JournalSortOrder.NEWEST).first().map { it.id },
        )

        // Category, emotion, and date filters
        assertEquals(
            listOf(id2),
            repository.searchEntries("", JournalCategory.COINCIDENCES.id, null, null, JournalSortOrder.NEWEST).first().map { it.id },
        )
        assertEquals(
            listOf(id1),
            repository.searchEntries("", null, "calm", null, JournalSortOrder.NEWEST).first().map { it.id },
        )
        assertEquals(
            listOf(id2),
            repository.searchEntries("", null, null, "2026-12-10", JournalSortOrder.NEWEST).first().map { it.id },
        )

        // Sorting newest vs oldest
        assertEquals(
            listOf(id2, id1),
            repository.searchEntries("", null, null, null, JournalSortOrder.NEWEST).first().map { it.id },
        )
        assertEquals(
            listOf(id1, id2),
            repository.searchEntries("", null, null, null, JournalSortOrder.OLDEST).first().map { it.id },
        )

        // Delete entry removes it cleanly
        repository.deleteEntryById(id1)
        assertNull(repository.getEntryById(id1))
        assertEquals(1, repository.observeEntries().first().size)
    }

    @Test
    fun migration3To4PreservesExistingJournalRowAndBackfillsDateAndMoodTag() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = context.getDatabasePath("migration_3_4_test.db")
        dbFile.delete()

        val callback = object : SupportSQLiteOpenHelper.Callback(3) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `journal_entries` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`category` TEXT NOT NULL, " +
                        "`title` TEXT NOT NULL, " +
                        "`body` TEXT NOT NULL, " +
                        "`moodTag` TEXT, " +
                        "`isPinned` INTEGER NOT NULL, " +
                        "`createdAtEpochMs` INTEGER NOT NULL, " +
                        "`updatedAtEpochMs` INTEGER NOT NULL)",
                )
                db.execSQL(
                    "INSERT INTO journal_entries (id, category, title, body, moodTag, isPinned, createdAtEpochMs, updatedAtEpochMs) " +
                        "VALUES (1, 'gratitude', 'Quiet Dawn', 'Grateful for rest', 'calm', 0, 1735689600000, 1735689600000)",
                )
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.name)
                .callback(callback)
                .build(),
        )
        val sqliteDb = helper.writableDatabase
        DatabaseMigrations.MIGRATION_3_4.migrate(sqliteDb)

        sqliteDb.query("SELECT category, title, entryDateIso, emotionTagsCsv, isDraft FROM journal_entries WHERE id = 1").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("gratitude", cursor.getString(0))
            assertEquals("Quiet Dawn", cursor.getString(1))
            assertTrue(cursor.getString(2).matches(Regex("\\d{4}-\\d{2}-\\d{2}")))
            assertEquals("calm", cursor.getString(3))
            assertEquals(0, cursor.getInt(4))
        }
        helper.close()
        dbFile.delete()
    }
}

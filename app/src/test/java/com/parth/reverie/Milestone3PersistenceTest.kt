package com.parth.reverie

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.parth.reverie.core.common.TimeProvider
import com.parth.reverie.core.database.DatabaseMigrations
import com.parth.reverie.core.database.ReverieDatabase
import com.parth.reverie.core.storage.LocalStorageManager
import com.parth.reverie.data.repositories.VisionBoardRepositoryImpl
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate
import java.time.LocalTime

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class Milestone3PersistenceTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var database: ReverieDatabase
    private lateinit var storage: FakeLocalStorageManager
    private lateinit var repository: VisionBoardRepositoryImpl

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, ReverieDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        storage = FakeLocalStorageManager(tempFolder.root)
        repository = VisionBoardRepositoryImpl(
            boardDao = database.visionBoardDao(),
            slideDao = database.visionSlideDao(),
            audioRecordingDao = database.audioRecordingDao(),
            storageManager = storage,
            timeProvider = FakeTimeProvider(),
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun multipleBoardsSlidesReorderAndDuplicatePreserveSharedMediaSafely() = runTest {
        val imgFile = File(storage.getVisionMediaDir(), "slide_1.jpg").apply { writeText("img") }
        val thumbFile = File(storage.getVisionThumbnailsDir(), "thumb_1.jpg").apply { writeText("thumb") }
        val img2 = File(storage.getVisionMediaDir(), "slide_2.jpg").apply { writeText("img2") }
        val thumb2 = File(storage.getVisionThumbnailsDir(), "thumb_2.jpg").apply { writeText("thumb2") }
        val voFile = File(storage.getAudioRecordingsDir(), "vo_1.m4a").apply { writeText("vo") }
        val musicFile = File(storage.getBackgroundMusicDir(), "bg_1.mp3").apply { writeText("music") }

        val boardId = repository.createBoard("Career & Study", "Dream university")
        val s1 = repository.addSlide(boardId, imgFile.absolutePath, thumbFile.absolutePath, "First affirmation", 8)
        val s2 = repository.addSlide(boardId, img2.absolutePath, thumb2.absolutePath, "Second affirmation", 12)
        repository.attachVoiceover(s1, voFile.absolutePath, 4_200L)
        repository.updateBoardMusic(boardId, musicFile.absolutePath, "Calm Piano", true, 0.7f)

        // Reorder slides: s2 before s1
        repository.reorderSlides(boardId, listOf(s2, s1))
        val reordered = repository.observeBoardDetail(boardId).first()
        assertNotNull(reordered)
        assertEquals(listOf(s2, s1), reordered!!.slides.map { it.slide.id })
        assertEquals(20, reordered.totalDurationSeconds)

        // Duplicate board shares stored files safely
        val duplicateId = repository.duplicateBoard(boardId)
        assertNotNull(duplicateId)
        assertEquals(2, repository.observeBoards().first().size)

        // Deleting original board MUST keep files still referenced by the duplicate!
        repository.deleteBoard(boardId)
        assertTrue(imgFile.exists())
        assertTrue(thumbFile.exists())
        assertTrue(voFile.exists())
        assertTrue(musicFile.exists())

        // Deleting the last referencing board MUST clean up all unreferenced files!
        repository.deleteBoard(duplicateId!!)
        assertFalse(imgFile.exists())
        assertFalse(thumbFile.exists())
        assertFalse(img2.exists())
        assertFalse(thumb2.exists())
        assertFalse(voFile.exists())
        assertFalse(musicFile.exists())
    }

    @Test
    fun slideVoiceoverDeleteAndMusicRemovalCleanUpFiles() = runTest {
        val boardId = repository.createBoard("Wellbeing", "")
        val s1 = repository.addSlide(boardId, null, null, "I feel grounded", 6)
        val voFile = File(storage.getAudioRecordingsDir(), "vo_single.m4a").apply { writeText("audio") }
        val musicFile = File(storage.getBackgroundMusicDir(), "m_single.mp3").apply { writeText("music") }

        repository.attachVoiceover(s1, voFile.absolutePath, 3_000L)
        assertTrue(voFile.exists())
        repository.deleteVoiceover(s1)
        assertFalse(voFile.exists())
        assertNull(repository.observeBoardDetail(boardId).first()?.slides?.first()?.voiceover)

        repository.updateBoardMusic(boardId, musicFile.absolutePath, "Rain", true, 0.5f)
        assertTrue(musicFile.exists())
        repository.updateBoardMusic(boardId, null, "", false, 0.5f)
        assertFalse(musicFile.exists())
    }

    @Test
    fun migration2To3PreservesExistingVisionBoardsAndSlides() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_test_v2_v3.db"
        context.deleteDatabase(dbName)
        val sqlite = context.openOrCreateDatabase(dbName, Context.MODE_PRIVATE, null)
        try {
            sqlite.execSQL(
                "CREATE TABLE IF NOT EXISTS vision_boards (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL, " +
                    "description TEXT NOT NULL, coverImagePath TEXT, slideDurationSeconds INTEGER NOT NULL, " +
                    "createdAtEpochMs INTEGER NOT NULL, updatedAtEpochMs INTEGER NOT NULL)",
            )
            sqlite.execSQL(
                "CREATE TABLE IF NOT EXISTS vision_slides (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, boardId INTEGER NOT NULL, " +
                    "imagePath TEXT, caption TEXT NOT NULL, affirmationText TEXT NOT NULL, " +
                    "sortOrder INTEGER NOT NULL, createdAtEpochMs INTEGER NOT NULL)",
            )
            sqlite.execSQL(
                "INSERT INTO vision_boards (title, description, coverImagePath, slideDurationSeconds, createdAtEpochMs, updatedAtEpochMs) " +
                    "VALUES ('Legacy Board', 'Keep', NULL, 6, 100, 100)",
            )
            sqlite.execSQL(
                "INSERT INTO vision_slides (boardId, imagePath, caption, affirmationText, sortOrder, createdAtEpochMs) " +
                    "VALUES (1, NULL, 'cap', 'I am thriving.', 0, 100)",
            )

            val supportDb = FrameworkSQLiteOpenHelperFactory()
                .create(
                    SupportSQLiteOpenHelper.Configuration.builder(context)
                        .name(dbName)
                        .callback(
                            object : SupportSQLiteOpenHelper.Callback(3) {
                                override fun onCreate(db: SupportSQLiteDatabase) = Unit
                                override fun onUpgrade(db: SupportSQLiteDatabase, oldV: Int, newV: Int) = Unit
                            },
                        ).build(),
                ).writableDatabase

            DatabaseMigrations.MIGRATION_2_3.migrate(supportDb)

            supportDb.query("SELECT title, backgroundMusicEnabled, repeatEnabled FROM vision_boards WHERE id = 1").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Legacy Board", c.getString(0))
                assertEquals(0, c.getInt(1))
                assertEquals(0, c.getInt(2))
            }
            supportDb.query("SELECT affirmationText, durationSeconds, voiceoverRecordingId FROM vision_slides WHERE id = 1").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("I am thriving.", c.getString(0))
                assertEquals(8, c.getInt(1))
                assertTrue(c.isNull(2))
            }
            supportDb.close()
        } finally {
            sqlite.close()
            context.deleteDatabase(dbName)
        }
    }

    private class FakeLocalStorageManager(private val root: File) : LocalStorageManager {
        override fun getVisionMediaDir(): File = File(root, "vision_media").apply { mkdirs() }
        override fun getVisionThumbnailsDir(): File = File(root, "vision_media/thumbs").apply { mkdirs() }
        override fun getAudioRecordingsDir(): File = File(root, "audio_recordings").apply { mkdirs() }
        override fun getBackgroundMusicDir(): File = File(root, "background_music").apply { mkdirs() }
        override fun deleteFileIfExists(path: String?): Boolean {
            if (path.isNullOrBlank()) return false
            val f = File(path)
            return if (f.exists()) f.delete() else false
        }
    }

    private class FakeTimeProvider : TimeProvider {
        override fun nowEpochMs(): Long = 1_766_800_000_000L
        override fun today(): LocalDate = LocalDate.of(2026, 12, 27)
        override fun currentTime(): LocalTime = LocalTime.of(12, 0)
    }
}

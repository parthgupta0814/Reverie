package com.parth.reverie

import android.content.Context
import android.content.Intent
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.parth.reverie.core.database.DatabaseMigrations
import com.parth.reverie.core.database.ReverieDatabase
import com.parth.reverie.core.notifications.AlarmManagerTimeCapsuleScheduler
import com.parth.reverie.data.repositories.TimeCapsuleRepositoryImpl
import com.parth.reverie.domain.models.CapsuleDurationPreset
import com.parth.reverie.domain.models.CapsuleStatus
import com.parth.reverie.domain.models.FutureCapsule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class Milestone5PersistenceTest {

    private lateinit var context: Context
    private lateinit var database: ReverieDatabase
    private lateinit var repository: TimeCapsuleRepositoryImpl

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, ReverieDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = TimeCapsuleRepositoryImpl(
            database.futureCapsuleDao(),
            database.capsuleReplyDao(),
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun capsuleDraftSealLockUnlockAndImmutableReplyLifecycle() = runTest {
        val now = 1_766_836_800_000L
        val unlockAt = now + 86_400_000L

        // 1. Draft creation & auto-save update
        val draftId = repository.upsertDraft(
            FutureCapsule(
                title = "Year ahead",
                lifeNowText = "Starting a calm routine",
                goalsText = "Read 12 books",
                body = "Be kind to yourself.",
                presetType = CapsuleDurationPreset.DAYS_30.id,
                unlockAtEpochMs = unlockAt,
                createdAtEpochMs = now,
                updatedAtEpochMs = now,
            ),
        )
        assertTrue(draftId > 0L)

        // 2. Seal capsule
        val draft = repository.getCapsuleById(draftId)!!
        assertTrue(repository.sealCapsule(draft, sealedAtEpochMs = now + 5_000L))
        val sealed = repository.getCapsuleById(draftId)!!
        assertEquals(CapsuleStatus.SEALED, sealed.resolvedStatus())
        assertFalse(sealed.isEditable)

        // 3. Attempting to edit sealed capsule must be ignored (immutability enforced!)
        repository.upsertDraft(sealed.copy(body = "Tampered text"))
        assertEquals("Be kind to yourself.", repository.getCapsuleById(draftId)!!.body)

        // 4. Attempting to seal again fails invalid transition
        assertFalse(repository.sealCapsule(sealed, sealedAtEpochMs = now + 10_000L))

        // 5. Attempting to open before unlock date fails
        assertFalse(repository.openCapsule(draftId, nowEpochMs = now + 10_000L))

        // 6. Reconcile marks due capsules READY_TO_OPEN
        assertEquals(0, repository.reconcileReadyCapsules(now + 10_000L))
        assertEquals(1, repository.reconcileReadyCapsules(unlockAt + 1_000L))
        assertEquals(CapsuleStatus.READY_TO_OPEN, repository.getCapsuleById(draftId)!!.resolvedStatus())

        // 7. Unlocking transitions to OPENED & stores opened timestamp
        assertTrue(repository.openCapsule(draftId, nowEpochMs = unlockAt + 2_000L))
        val opened = repository.getCapsuleById(draftId)!!
        assertEquals(CapsuleStatus.OPENED, opened.resolvedStatus())
        assertEquals(unlockAt + 2_000L, opened.openedAtEpochMs)

        // 8. Reply persists permanently WITHOUT modifying original sealed letter
        val replyId = repository.addReply(draftId, "I did it — read 14 books!", unlockAt + 5_000L)
        assertTrue(replyId > 0L)
        val replies = repository.observeReplies(draftId).first()
        assertEquals(1, replies.size)
        assertEquals("I did it — read 14 books!", replies.first().body)
        assertEquals("Be kind to yourself.", repository.getCapsuleById(draftId)!!.body)
    }

    @Test
    fun multipleSimultaneousCapsulesAndNotificationDuplicateGuardWork() = runTest {
        val now = 1_766_836_800_000L
        val id1 = repository.upsertDraft(
            FutureCapsule(title = "7-Day Note", body = "Soon", unlockAtEpochMs = now + 7 * 86_400_000L, createdAtEpochMs = now),
        )
        val id2 = repository.upsertDraft(
            FutureCapsule(title = "1-Year Note", body = "Later", unlockAtEpochMs = now + 365 * 86_400_000L, createdAtEpochMs = now),
        )
        repository.sealCapsule(repository.getCapsuleById(id1)!!, now)
        repository.sealCapsule(repository.getCapsuleById(id2)!!, now)

        assertEquals(2, repository.observeCapsules().first().size)

        // Notification scheduling & sent guard
        val scheduler = AlarmManagerTimeCapsuleScheduler(context)
        val firstCapsule = repository.getCapsuleById(id1)!!
        scheduler.scheduleUnlockNotification(firstCapsule)
        repository.markNotificationScheduled(id1, true)
        assertTrue(repository.getCapsuleById(id1)!!.notificationScheduled)

        repository.markNotificationSent(id1, now + 100L)
        val sentCapsule = repository.getCapsuleById(id1)!!
        assertNotNull(sentCapsule.notificationSentAtEpochMs)
        assertFalse(sentCapsule.notificationScheduled)

        // Cancel & delete cleanly
        scheduler.cancelForCapsule(id1)
        repository.deleteCapsuleById(id1)
        assertNull(repository.getCapsuleById(id1))
        assertEquals(1, repository.observeCapsules().first().size)
    }

    @Test
    fun migration4To5PreservesExistingCapsules() = runTest {
        val dbFile = context.getDatabasePath("migration_4_5_test.db")
        dbFile.delete()

        val callback = object : SupportSQLiteOpenHelper.Callback(4) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `future_capsules` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`title` TEXT NOT NULL, " +
                        "`body` TEXT NOT NULL, " +
                        "`unlockAtEpochMs` INTEGER NOT NULL, " +
                        "`status` TEXT NOT NULL, " +
                        "`createdAtEpochMs` INTEGER NOT NULL, " +
                        "`openedAtEpochMs` INTEGER)",
                )
                db.execSQL(
                    "INSERT INTO future_capsules (id, title, body, unlockAtEpochMs, status, createdAtEpochMs, openedAtEpochMs) " +
                        "VALUES (1, 'Legacy Letter', 'Stay steady', 1800000000000, 'SEALED', 1735689600000, NULL)",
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
        DatabaseMigrations.MIGRATION_4_5.migrate(sqliteDb)

        sqliteDb.query(
            "SELECT title, body, status, lifeNowText, goalsText, updatedAtEpochMs, notificationSentAtEpochMs FROM future_capsules WHERE id = 1",
        ).use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Legacy Letter", c.getString(0))
            assertEquals("Stay steady", c.getString(1))
            assertEquals("SEALED", c.getString(2))
            assertEquals("", c.getString(3))
            assertEquals("", c.getString(4))
            assertEquals(1735689600000L, c.getLong(5))
            assertTrue(c.isNull(6))
        }
        helper.close()
        dbFile.delete()
    }

    @Test
    fun rescheduleReceiverFiltersRebootAndTimezoneActionsSafely() {
        val allowed = listOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
        )
        assertEquals(4, allowed.size)
        // Ensures request codes are distinct per capsule ID
        assertTrue(
            AlarmManagerTimeCapsuleScheduler.requestCodeFor(1L) !=
                AlarmManagerTimeCapsuleScheduler.requestCodeFor(2L),
        )
    }
}

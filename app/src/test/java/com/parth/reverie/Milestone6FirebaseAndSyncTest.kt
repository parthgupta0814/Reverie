package com.parth.reverie

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.google.firebase.FirebaseNetworkException
import com.parth.reverie.core.database.DatabaseMigrations
import com.parth.reverie.core.database.ReverieDatabase
import com.parth.reverie.core.database.entity.JournalEntryEntity
import com.parth.reverie.core.database.entity.SyncQueueEntity
import com.parth.reverie.core.firebase.FirebaseAuthServiceImpl
import com.parth.reverie.core.navigation.ReverieRoutes
import com.parth.reverie.domain.models.AccountMigrationPlanner
import com.parth.reverie.domain.models.AuthAccountState
import com.parth.reverie.domain.models.CloudMediaSyncPolicy
import com.parth.reverie.domain.models.CloudSyncConflictResolver
import com.parth.reverie.domain.models.SyncBackoffCalculator
import com.parth.reverie.domain.models.SyncConflictResolution
import com.parth.reverie.domain.models.SyncOperation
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class Milestone6FirebaseAndSyncTest {

    private lateinit var context: Context
    private lateinit var database: ReverieDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, ReverieDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun conflictResolverPrioritizesTimestampThenVersion() {
        assertEquals(
            SyncConflictResolution.LOCAL_WINS,
            CloudSyncConflictResolver.resolve(2000L, 1, 1000L, 5),
        )
        assertEquals(
            SyncConflictResolution.REMOTE_WINS,
            CloudSyncConflictResolver.resolve(1000L, 5, 2000L, 1),
        )
        assertEquals(
            SyncConflictResolution.LOCAL_WINS,
            CloudSyncConflictResolver.resolve(1000L, 3, 1000L, 2),
        )
        assertEquals(
            SyncConflictResolution.REMOTE_WINS,
            CloudSyncConflictResolver.resolve(1000L, 1, 1000L, 4),
        )
        assertEquals(
            SyncConflictResolution.IN_SYNC,
            CloudSyncConflictResolver.resolve(1000L, 2, 1000L, 2),
        )
    }

    @Test
    fun retryBackoffGrowsExponentiallyAndCapsAtMaxDelay() {
        assertEquals(30_000L, SyncBackoffCalculator.nextDelayMs(0))
        assertEquals(60_000L, SyncBackoffCalculator.nextDelayMs(1))
        assertEquals(120_000L, SyncBackoffCalculator.nextDelayMs(2))
        assertEquals(1_920_000L, SyncBackoffCalculator.nextDelayMs(6))
        assertTrue(SyncBackoffCalculator.nextDelayMs(99) <= SyncBackoffCalculator.MAX_DELAY_MS)
        assertTrue(SyncBackoffCalculator.shouldRetry(0))
        assertTrue(SyncBackoffCalculator.shouldRetry(5))
        assertFalse(SyncBackoffCalculator.shouldRetry(6))
    }

    @Test
    fun guestToAccountMigrationPreservesUidAndLocalData() {
        val anonGuest = AuthAccountState(
            uid = "anon-uid-123",
            email = null,
            displayName = null,
            isAnonymous = true,
            isAuthenticated = true,
        )
        val decisionFromAnon = AccountMigrationPlanner.planUpgradeFrom(anonGuest)
        assertTrue(decisionFromAnon.shouldLinkAnonymousAccount)
        assertTrue(decisionFromAnon.preservesExistingUid)
        assertTrue(decisionFromAnon.keepsLocalGuestData)
        assertTrue(decisionFromAnon.requiresInitialBackup)

        val localOnlyGuest = AuthAccountState(
            uid = null,
            email = null,
            displayName = null,
            isAnonymous = true,
            isAuthenticated = false,
        )
        val decisionFromLocal = AccountMigrationPlanner.planUpgradeFrom(localOnlyGuest)
        assertFalse(decisionFromLocal.shouldLinkAnonymousAccount)
        assertTrue(decisionFromLocal.keepsLocalGuestData)
        assertTrue(decisionFromLocal.requiresInitialBackup)

        val signedIn = AuthAccountState(
            uid = "user-uid-456",
            email = "parth@example.com",
            displayName = "Parth",
            isAnonymous = false,
            isAuthenticated = true,
        )
        val decisionSignedIn = AccountMigrationPlanner.planUpgradeFrom(signedIn)
        assertFalse(decisionSignedIn.shouldLinkAnonymousAccount)
        assertTrue(decisionSignedIn.preservesExistingUid)
        assertTrue(decisionSignedIn.keepsLocalGuestData)
        assertFalse(decisionSignedIn.requiresInitialBackup)
    }

    @Test
    fun authAccountStateLabelsMatchGuestAndSignedInModes() {
        assertEquals("Guest (Local Only)", AuthAccountState().statusLabel)
        assertEquals(
            "Guest (Anonymous)",
            AuthAccountState(uid = "abc", isAnonymous = true, isAuthenticated = true).statusLabel,
        )
        assertEquals(
            "Signed In",
            AuthAccountState(
                uid = "abc",
                email = "a@b.com",
                isAnonymous = false,
                isAuthenticated = true,
            ).statusLabel,
        )
    }

    @Test
    fun mediaSyncPolicyKeepsBoardImagesLocalOnly() {
        assertEquals(
            CloudMediaSyncPolicy.STATUS_LOCAL_ONLY,
            CloudMediaSyncPolicy.resolveBoardMediaStatus(hasLocalImages = true),
        )
        assertEquals(
            CloudMediaSyncPolicy.STATUS_CLOUD_SYNCED,
            CloudMediaSyncPolicy.resolveBoardMediaStatus(hasLocalImages = false),
        )
    }

    @Test
    fun authErrorMapperProducesFriendlyOfflineAndAdminMessages() {
        val networkMsg = FirebaseAuthServiceImpl.mapFriendlyAuthError(
            FirebaseNetworkException("no internet"),
        )
        assertTrue(networkMsg.contains("offline", ignoreCase = true))

        val adminMsg = FirebaseAuthServiceImpl.mapFriendlyAuthError(
            IllegalStateException("ADMIN_ONLY_OPERATION"),
        )
        assertTrue(adminMsg.contains("Firebase Console", ignoreCase = true))
    }

    @Test
    fun authRouteHidesBottomNavigationBar() {
        assertFalse(ReverieRoutes.shouldShowBottomBar(ReverieRoutes.AUTH))
        assertFalse(ReverieRoutes.shouldShowBottomBar(ReverieRoutes.SETTINGS))
        assertTrue(ReverieRoutes.shouldShowBottomBar(ReverieRoutes.RITUALS))
    }

    @Test
    fun syncQueueDeduplicatesMarksFailedAndClearsCleanly() = runTest {
        val dao = database.syncQueueDao()

        dao.upsert(
            SyncQueueEntity(
                entityType = "journal_entry",
                entityId = "42",
                operation = SyncOperation.UPSERT.storageValue,
                payloadJson = "{\"v\":1}",
                updatedAtEpochMs = 1_000L,
                version = 1,
                status = "PENDING",
            ),
        )
        // Duplicate key replaces cleanly instead of duplicating row
        dao.upsert(
            SyncQueueEntity(
                entityType = "journal_entry",
                entityId = "42",
                operation = SyncOperation.UPSERT.storageValue,
                payloadJson = "{\"v\":2}",
                updatedAtEpochMs = 2_000L,
                version = 2,
                status = "PENDING",
            ),
        )
        assertEquals(1, dao.getAll().size)
        assertEquals(1, dao.observePendingCount().first())
        assertEquals(2, dao.getAll().first().version)

        val item = dao.getAll().first()
        dao.markFailed(
            id = item.id,
            retryCount = 1,
            nextRetryAtEpochMs = 62_000L,
            error = "timeout",
        )
        assertEquals(0, dao.getDueItems(nowEpochMs = 10_000L).size)
        assertEquals(1, dao.getDueItems(nowEpochMs = 65_000L).size)

        dao.clearAll()
        assertEquals(0, dao.observePendingCount().first())
    }

    @Test
    fun migration5To6CreatesSyncQueueAndPreservesExistingLocalData() {
        val dbName = "reverie_m6_migration_test.db"
        context.deleteDatabase(dbName)

        val v5Callback = object : SupportSQLiteOpenHelper.Callback(5) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `journal_entries` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`category` TEXT NOT NULL, `title` TEXT NOT NULL, `body` TEXT NOT NULL, " +
                        "`moodTag` TEXT, `createdAtEpochMs` INTEGER NOT NULL, " +
                        "`updatedAtEpochMs` INTEGER NOT NULL, `angelNumber` TEXT, " +
                        "`wentWellPrompt` TEXT NOT NULL DEFAULT '', `tomorrowFocusPrompt` TEXT NOT NULL DEFAULT '', " +
                        "`notes` TEXT NOT NULL DEFAULT '', `entryDateIso` TEXT NOT NULL DEFAULT '', " +
                        "`entryTime24h` TEXT NOT NULL DEFAULT '09:00', `emotionTagsCsv` TEXT NOT NULL DEFAULT '', " +
                        "`isDraft` INTEGER NOT NULL DEFAULT 0)",
                )
                db.execSQL(
                    "INSERT INTO journal_entries (category, title, body, createdAtEpochMs, updatedAtEpochMs) " +
                        "VALUES ('DAILY_REFLECTION', 'Kept entry', 'Local data must survive', 1000, 1000)",
                )
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(v5Callback)
                .build(),
        )
        val db = helper.writableDatabase
        DatabaseMigrations.MIGRATION_5_6.migrate(db)

        // Existing journal record preserved
        db.query("SELECT title FROM journal_entries").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Kept entry", cursor.getString(0))
        }
        // sync_queue created with unique index
        db.execSQL(
            "INSERT INTO sync_queue (entityType, entityId, operation, payloadJson, updatedAtEpochMs, version, status, retryCount, nextRetryAtEpochMs) " +
                "VALUES ('journal_entry', '1', 'UPSERT', '{}', 1000, 1, 'PENDING', 0, 0)",
        )
        db.query("SELECT COUNT(*) FROM sync_queue").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(1, cursor.getInt(0))
        }

        helper.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun localDatabaseWritesSucceedOfflineWithoutFirebase() = runTest {
        val insertedId = database.journalEntryDao().upsert(
            JournalEntryEntity(
                category = "MEANINGFUL_MOMENT",
                title = "Offline first",
                body = "Saved locally without requiring auth or network",
                createdAtEpochMs = 1_766_836_800_000L,
                updatedAtEpochMs = 1_766_836_800_000L,
                entryDateIso = "2026-12-28",
                entryTime24h = "08:00",
            ),
        )
        assertTrue(insertedId > 0L)
        val fetched = database.journalEntryDao().getById(insertedId)
        assertEquals("Offline first", fetched?.title)
    }
}

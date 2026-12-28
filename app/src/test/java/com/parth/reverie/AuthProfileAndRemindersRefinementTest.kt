package com.parth.reverie

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.parth.reverie.core.database.DatabaseMigrations
import com.parth.reverie.core.navigation.ReverieRoutes
import com.parth.reverie.core.notifications.AlarmManagerDailyReminderScheduler
import com.parth.reverie.domain.models.AuthAccountState
import com.parth.reverie.domain.models.GoalSelectionCodec
import com.parth.reverie.domain.models.MainIntention
import com.parth.reverie.domain.models.UserPreferences
import com.parth.reverie.domain.models.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class AuthProfileAndRemindersRefinementTest {

    @Test
    fun goalSelectionCodecSupportsMultipleSelectDeselectAndLegacyMigration() {
        // Legacy single goal migrates cleanly
        assertEquals(
            listOf("wellbeing"),
            GoalSelectionCodec.decode(csv = "", legacyPrimaryId = "wellbeing"),
        )

        // Multiple selections encode/decode deduplicated
        var goals = listOf<String>()
        goals = GoalSelectionCodec.toggle(goals, MainIntention.PERSONAL_GROWTH.id)
        goals = GoalSelectionCodec.toggle(goals, MainIntention.MINDFULNESS.id)
        goals = GoalSelectionCodec.toggle(goals, MainIntention.CREATIVITY.id)
        assertEquals(3, goals.size)

        val encoded = GoalSelectionCodec.encode(goals + MainIntention.MINDFULNESS.id)
        assertEquals(
            listOf("personal_growth", "mindfulness", "creativity"),
            GoalSelectionCodec.decode(encoded),
        )

        // Deselecting works cleanly
        goals = GoalSelectionCodec.toggle(goals, MainIntention.MINDFULNESS.id)
        assertEquals(listOf("personal_growth", "creativity"), goals)

        val titles = GoalSelectionCodec.resolveTitles(goals)
        assertEquals(listOf("Personal Growth", "Creativity"), titles)
    }

    @Test
    fun userProfileAndPreferencesKeepBackwardCompatibleEffectiveGoals() {
        val legacyProfile = UserProfile(
            displayName = "Parth",
            primaryIntention = "study_career",
            selectedGoalIds = emptyList(),
        )
        assertEquals(listOf("study_career"), legacyProfile.effectiveGoalIds)
        assertEquals("Career Success", legacyProfile.resolvedIntentionLabel)

        val multiProfile = UserProfile(
            displayName = "Parth",
            selectedGoalIds = listOf("confidence", "inner_peace"),
        )
        assertEquals("Confidence · Inner Peace", multiProfile.resolvedIntentionLabel)

        val legacyPrefs = UserPreferences(primaryIntentionId = "financial_goals")
        assertEquals(listOf("financial_goals"), legacyPrefs.effectiveGoalIds)
    }

    @Test
    fun dailyReminderTriggerSchedulesSameDayOrRollsToNextDay() {
        val zone = ZoneId.of("Asia/Kolkata")
        val morningNow = ZonedDateTime.of(2026, 12, 28, 7, 15, 0, 0, zone)

        val sameDayTrigger = AlarmManagerDailyReminderScheduler.nextDailyTriggerEpochMs(8, 0, morningNow)
        val expectedSameDay = ZonedDateTime.of(2026, 12, 28, 8, 0, 0, 0, zone).toInstant().toEpochMilli()
        assertEquals(expectedSameDay, sameDayTrigger)

        val laterNow = ZonedDateTime.of(2026, 12, 28, 8, 0, 0, 0, zone)
        val nextDayTrigger = AlarmManagerDailyReminderScheduler.nextDailyTriggerEpochMs(8, 0, laterNow)
        val expectedNextDay = ZonedDateTime.of(2026, 12, 29, 8, 0, 0, 0, zone).toInstant().toEpochMilli()
        assertEquals(expectedNextDay, nextDayTrigger)
    }

    @Test
    fun notificationPermissionRouteHidesBottomBar() {
        assertFalse(ReverieRoutes.shouldShowBottomBar(ReverieRoutes.NOTIFICATION_PERMISSION))
        assertFalse(ReverieRoutes.shouldShowBottomBar(ReverieRoutes.AUTH))
        assertFalse(ReverieRoutes.shouldShowBottomBar(ReverieRoutes.SETTINGS))
        assertTrue(ReverieRoutes.shouldShowBottomBar(ReverieRoutes.RITUALS))
    }

    @Test
    fun signedOutStateNeverReportsSignedInAccount() {
        val signedOut = AuthAccountState(uid = null, email = null, isAnonymous = false, isAuthenticated = false)
        assertFalse(signedOut.isSignedInAccount)

        val signedIn = AuthAccountState(uid = "uid-1", email = "user@example.com", isAnonymous = false, isAuthenticated = true)
        assertTrue(signedIn.isSignedInAccount)
    }

    @Test
    fun migration6To7BackfillsLegacySingleGoalAndAddsAvatarAndEmailColumns() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val dbName = "reverie_m7_migration_test.db"
        context.deleteDatabase(dbName)

        val v6Callback = object : SupportSQLiteOpenHelper.Callback(6) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `user_profiles` (" +
                        "`id` INTEGER NOT NULL PRIMARY KEY, " +
                        "`displayName` TEXT NOT NULL, " +
                        "`primaryIntention` TEXT NOT NULL, " +
                        "`customIntention` TEXT, " +
                        "`createdAtEpochMs` INTEGER NOT NULL, " +
                        "`updatedAtEpochMs` INTEGER NOT NULL)",
                )
                db.execSQL(
                    "INSERT INTO user_profiles (id, displayName, primaryIntention, createdAtEpochMs, updatedAtEpochMs) " +
                        "VALUES (1, 'Parth', 'personal_growth', 1000, 1000)",
                )
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(v6Callback)
                .build(),
        )
        val db = helper.writableDatabase
        DatabaseMigrations.MIGRATION_6_7.migrate(db)

        db.query("SELECT displayName, selectedGoalsCsv, avatarUrl, email FROM user_profiles WHERE id = 1").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Parth", c.getString(0))
            assertEquals("personal_growth", c.getString(1))
            assertTrue(c.isNull(2))
            assertTrue(c.isNull(3))
        }

        helper.close()
        context.deleteDatabase(dbName)
    }
}

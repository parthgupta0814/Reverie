package com.parth.reverie

import com.parth.reverie.core.common.DateUtils
import com.parth.reverie.core.navigation.BottomNavTab
import com.parth.reverie.core.navigation.ReverieRoutes
import com.parth.reverie.domain.models.DailyProgress
import com.parth.reverie.domain.models.MainIntention
import com.parth.reverie.domain.models.ThemeMode
import com.parth.reverie.domain.models.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class CoreDomainAndNavigationTest {

    @Test
    fun greetingAdaptsToTimeAndName() {
        assertEquals("Good morning, Aria.", DateUtils.greetingForTime(LocalTime.of(8, 30), " Aria "))
        assertEquals("Good afternoon.", DateUtils.greetingForTime(LocalTime.of(14, 0), ""))
        assertEquals("Good evening, Sam.", DateUtils.greetingForTime(LocalTime.of(19, 15), "Sam"))
        assertEquals("Good evening.", DateUtils.greetingForTime(LocalTime.of(23, 45), null))
    }

    @Test
    fun reminderTimeFormatsCorrectly() {
        assertEquals("8:00 AM", DateUtils.formatReminderTime(8, 0))
        assertEquals("12:30 PM", DateUtils.formatReminderTime(12, 30))
        assertEquals("12:05 AM", DateUtils.formatReminderTime(0, 5))
        assertEquals("9:45 PM", DateUtils.formatReminderTime(21, 45))
    }

    @Test
    fun isoDateFormatsPredictably() {
        assertEquals("2026-12-27", DateUtils.formatIsoDate(LocalDate.of(2026, 12, 27)))
    }

    @Test
    fun bottomBarShowsOnlyOnTopLevelTabs() {
        assertEquals(4, BottomNavTab.entries.size)
        assertTrue(ReverieRoutes.shouldShowBottomBar(ReverieRoutes.RITUALS))
        assertTrue(ReverieRoutes.shouldShowBottomBar(ReverieRoutes.MIND_MOVIE))
        assertTrue(ReverieRoutes.shouldShowBottomBar(ReverieRoutes.JOURNAL))
        assertTrue(ReverieRoutes.shouldShowBottomBar(ReverieRoutes.TIME_CAPSULE))

        assertFalse(ReverieRoutes.shouldShowBottomBar(ReverieRoutes.ONBOARDING))
        assertFalse(ReverieRoutes.shouldShowBottomBar(ReverieRoutes.SETTINGS))
        assertFalse(ReverieRoutes.shouldShowBottomBar("focus_session"))
        assertFalse(ReverieRoutes.shouldShowBottomBar(null))
    }

    @Test
    fun userProfileResolvesCustomIntentionBeforePreset() {
        val customProfile = UserProfile(
            displayName = "Mira",
            primaryIntention = MainIntention.WELLBEING.id,
            customIntention = "Deep rest every evening",
        )
        assertEquals("Deep rest every evening", customProfile.resolvedIntentionLabel)

        val presetProfile = UserProfile(
            displayName = "Mira",
            primaryIntention = MainIntention.STUDY_CAREER.id,
            customIntention = "   ",
        )
        assertEquals("Study & Career", presetProfile.resolvedIntentionLabel)
    }

    @Test
    fun themeModeDefaultsToWarmLight() {
        assertEquals(ThemeMode.WARM_LIGHT, ThemeMode.fromStorageValue(null))
        assertEquals(ThemeMode.WARM_LIGHT, ThemeMode.fromStorageValue("UNKNOWN"))
        assertEquals(ThemeMode.DARK, ThemeMode.fromStorageValue("DARK"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStorageValue("SYSTEM"))
    }

    @Test
    fun dailyProgressClampsAndHandlesZeroTotal() {
        val empty = DailyProgress("2026-12-27", 0, 0, "", 0)
        assertEquals(0f, empty.completionFraction)

        val half = DailyProgress("2026-12-27", 2, 4, "", 10)
        assertEquals(0.5f, half.completionFraction)

        val over = DailyProgress("2026-12-27", 5, 3, "", 20)
        assertEquals(1f, over.completionFraction)
    }
}

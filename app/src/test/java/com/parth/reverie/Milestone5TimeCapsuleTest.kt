package com.parth.reverie

import com.parth.reverie.core.navigation.ReverieRoutes
import com.parth.reverie.core.notifications.TIME_CAPSULE_NOTIFICATION_TITLE
import com.parth.reverie.domain.models.CapsuleDateCalculator
import com.parth.reverie.domain.models.CapsuleDurationPreset
import com.parth.reverie.domain.models.CapsuleStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class Milestone5TimeCapsuleTest {

    @Test
    fun stateMachineEnforcesStrictCapsuleTransitionsAndEditability() {
        assertTrue(CapsuleStatus.DRAFT.isEditable)
        assertFalse(CapsuleStatus.SEALED.isEditable)
        assertFalse(CapsuleStatus.READY_TO_OPEN.isEditable)
        assertFalse(CapsuleStatus.OPENED.isEditable)

        assertTrue(CapsuleStatus.DRAFT.canTransitionTo(CapsuleStatus.SEALED))
        assertFalse(CapsuleStatus.DRAFT.canTransitionTo(CapsuleStatus.OPENED))
        assertFalse(CapsuleStatus.DRAFT.canTransitionTo(CapsuleStatus.READY_TO_OPEN))

        assertTrue(CapsuleStatus.SEALED.canTransitionTo(CapsuleStatus.READY_TO_OPEN))
        assertFalse(CapsuleStatus.SEALED.canTransitionTo(CapsuleStatus.DRAFT))
        assertFalse(CapsuleStatus.SEALED.canTransitionTo(CapsuleStatus.OPENED))

        assertTrue(CapsuleStatus.READY_TO_OPEN.canTransitionTo(CapsuleStatus.OPENED))
        assertFalse(CapsuleStatus.READY_TO_OPEN.canTransitionTo(CapsuleStatus.DRAFT))

        assertFalse(CapsuleStatus.OPENED.canTransitionTo(CapsuleStatus.DRAFT))
        assertFalse(CapsuleStatus.OPENED.canTransitionTo(CapsuleStatus.SEALED))
    }

    @Test
    fun presetDatesAndCustomValidationHandleLeapYearsAndRejectPastDates() {
        val zone = ZoneId.of("UTC")
        val now = Instant.parse("2026-12-27T09:00:00Z").toEpochMilli()

        val d7 = CapsuleDateCalculator.computePresetUnlockEpochMs(CapsuleDurationPreset.DAYS_7, now, zone)
        val d30 = CapsuleDateCalculator.computePresetUnlockEpochMs(CapsuleDurationPreset.DAYS_30, now, zone)
        val d90 = CapsuleDateCalculator.computePresetUnlockEpochMs(CapsuleDurationPreset.DAYS_90, now, zone)
        val y1 = CapsuleDateCalculator.computePresetUnlockEpochMs(CapsuleDurationPreset.YEAR_1, now, zone)

        assertEquals(7L, (d7 - now) / 86_400_000L)
        assertEquals(30L, (d30 - now) / 86_400_000L)
        assertEquals(90L, (d90 - now) / 86_400_000L)
        assertEquals(365L, (y1 - now) / 86_400_000L)

        // Past & zero timestamps are rejected
        assertNotNull(CapsuleDateCalculator.validateUnlockTimestamp(0L, now))
        assertNotNull(CapsuleDateCalculator.validateUnlockTimestamp(now - 60_000L, now))
        assertNotNull(CapsuleDateCalculator.validateUnlockTimestamp(now + 10_000L, now))
        assertNull(CapsuleDateCalculator.validateUnlockTimestamp(now + 120_000L, now))

        // Leap year Feb 29, 2028 valid custom date
        val leapUnlock = CapsuleDateCalculator.computeCustomUnlockEpochMs(LocalDate.of(2028, 2, 29), 9, 30, zone)
        assertNull(CapsuleDateCalculator.validateUnlockTimestamp(leapUnlock, now))
    }

    @Test
    fun countdownComputesExactDaysHoursMinutesAndHandlesTimezoneChanges() {
        val now = Instant.parse("2026-12-27T09:00:00Z").toEpochMilli()
        val targetUtc = Instant.parse("2026-12-30T14:25:00Z").toEpochMilli()

        val cd = CapsuleDateCalculator.calculateCountdown(targetUtc, now)
        assertFalse(cd.isReady)
        assertEquals(3L, cd.days)
        assertEquals(5L, cd.hours)
        assertEquals(25L, cd.minutes)
        assertEquals("3 days", cd.primaryDisplay())

        // Changing display timezone must NEVER alter epoch-anchored countdown math
        val ist = CapsuleDateCalculator.formatOpeningDateTime(targetUtc, ZoneId.of("Asia/Kolkata"))
        val nyc = CapsuleDateCalculator.formatOpeningDateTime(targetUtc, ZoneId.of("America/New_York"))
        assertTrue(ist.contains("7:55"))
        assertTrue(nyc.contains("9:25"))

        val ready = CapsuleDateCalculator.calculateCountdown(targetUtc, targetUtc + 1_000L)
        assertTrue(ready.isReady)
        assertEquals(0L, ready.days)
        assertEquals(0L, ready.hours)
        assertEquals(0L, ready.minutes)
        assertEquals(
            CapsuleStatus.READY_TO_OPEN,
            CapsuleDateCalculator.resolveEffectiveStatus(CapsuleStatus.SEALED, targetUtc, targetUtc),
        )
    }

    @Test
    fun sealValidationChecksAllThreePartsTitleAndFutureDate() {
        val now = 1_000_000_000L
        val future = now + 86_400_000L

        assertNotNull(CapsuleDateCalculator.validateSealable("", "a", "b", "c", future, now))
        assertNotNull(CapsuleDateCalculator.validateSealable("t", "", "b", "c", future, now))
        assertNotNull(CapsuleDateCalculator.validateSealable("t", "a", "", "c", future, now))
        assertNotNull(CapsuleDateCalculator.validateSealable("t", "a", "b", "", future, now))
        assertNotNull(CapsuleDateCalculator.validateSealable("t", "a", "b", "c", now - 1000L, now))
        assertNull(CapsuleDateCalculator.validateSealable("t", "a", "b", "c", future, now))
    }

    @Test
    fun notificationCopyAndBottomBarVisibilityMatchContract() {
        assertEquals("Your past self left you a letter.", TIME_CAPSULE_NOTIFICATION_TITLE)
        assertTrue(ReverieRoutes.shouldShowBottomBar(ReverieRoutes.TIME_CAPSULE))
        assertFalse(ReverieRoutes.shouldShowBottomBar(ReverieRoutes.TIME_CAPSULE_EDITOR))
        assertFalse(ReverieRoutes.shouldShowBottomBar(ReverieRoutes.TIME_CAPSULE_DETAIL))
    }
}

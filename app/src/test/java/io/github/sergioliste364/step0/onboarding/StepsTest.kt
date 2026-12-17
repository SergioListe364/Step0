package io.github.sergioliste364.step0.onboarding

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StepsTest {
    private val fresh = PermState(
        welcomeSeen = false, needsRestricted = true, restrictedConfirmed = false,
        accessibilityOn = false, batteryUnrestricted = false,
    )

    @Test fun goesThroughAllStepsInOrder() {
        var s = fresh
        assertEquals(Step.WELCOME, firstPending(s))
        s = s.copy(welcomeSeen = true)
        assertEquals(Step.RESTRICTED, firstPending(s))
        s = s.copy(restrictedConfirmed = true)
        assertEquals(Step.ACCESSIBILITY, firstPending(s))
        s = s.copy(accessibilityOn = true)
        assertEquals(Step.BATTERY, firstPending(s))
        s = s.copy(batteryUnrestricted = true)
        assertEquals(Step.DONE, firstPending(s))
    }

    @Test fun skipsRestrictedWhenNotNeeded() {
        val s = fresh.copy(welcomeSeen = true, needsRestricted = false)
        assertEquals(Step.ACCESSIBILITY, firstPending(s))
        assertFalse(Step.RESTRICTED in visibleSteps(s))
    }

    @Test fun activeAccessibilityImpliesRestrictedAllowed() {
        val s = fresh.copy(welcomeSeen = true, accessibilityOn = true)
        assertEquals(Step.BATTERY, firstPending(s))
    }

    @Test fun asksForWeeklyReportOnceAfterBattery() {
        val s = fresh.copy(welcomeSeen = true, accessibilityOn = true, batteryUnrestricted = true, notificationsAllowed = false)
        assertEquals(Step.NOTIFICATIONS, firstPending(s))
        assertEquals(Step.DONE, firstPending(s.copy(notificationsAsked = true)))
        assertEquals(Step.DONE, firstPending(s.copy(notificationsAllowed = true)))
        assertFalse(missingPermission(s))
    }

    @Test fun notificationStepHiddenWhenAlreadyAllowed() {
        assertFalse(Step.NOTIFICATIONS in visibleSteps(fresh))
        assertTrue(Step.NOTIFICATIONS in visibleSteps(fresh.copy(notificationsAllowed = false)))
    }

    @Test fun xiaomiGetsItsOwnStepAfterBattery() {
        val s = fresh.copy(welcomeSeen = true, accessibilityOn = true, batteryUnrestricted = true, isXiaomi = true)
        assertEquals(Step.XIAOMI, firstPending(s))
        assertTrue(Step.XIAOMI in visibleSteps(s))
        assertEquals(Step.DONE, firstPending(s.copy(xiaomiConfirmed = true)))
        assertFalse(Step.XIAOMI in visibleSteps(fresh))
    }

    @Test fun lostPermissionReopensItsStep() {
        val done = fresh.copy(welcomeSeen = true, restrictedConfirmed = true, accessibilityOn = true, batteryUnrestricted = true)
        assertFalse(missingPermission(done))
        val lost = done.copy(accessibilityOn = false)
        assertTrue(missingPermission(lost))
        assertEquals(Step.ACCESSIBILITY, firstPending(lost))
    }
}

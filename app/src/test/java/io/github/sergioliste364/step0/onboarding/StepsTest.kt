package io.github.sergioliste364.step0.onboarding

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StepsTest {
    private val fresh = PermState(
        welcomeSeen = false, needsRestricted = true,
        accessibilityOn = false, batteryUnrestricted = false,
    )

    @Test fun goesThroughAllStepsInOrder() {
        var s = fresh
        assertEquals(Step.WELCOME, firstPending(s))
        s = s.copy(welcomeSeen = true)
        assertEquals(Step.ACCESSIBILITY, firstPending(s))
        s = s.copy(accessibilityOn = true)
        assertEquals(Step.BATTERY, firstPending(s))
        s = s.copy(batteryUnrestricted = true)
        assertEquals(Step.DONE, firstPending(s))
    }

    @Test fun onlyTwoPermissionSteps() {
        assertEquals(listOf(Step.WELCOME, Step.ACCESSIBILITY, Step.BATTERY, Step.DONE), visibleSteps(fresh))
    }

    @Test fun batteryAlreadyAllowedIsSkipped() {
        val s = fresh.copy(welcomeSeen = true, accessibilityOn = true, batteryUnrestricted = true)
        assertEquals(Step.DONE, firstPending(s))
    }

    @Test fun lostPermissionReopensItsStep() {
        val done = fresh.copy(welcomeSeen = true, accessibilityOn = true, batteryUnrestricted = true)
        assertFalse(missingPermission(done))
        val lost = done.copy(accessibilityOn = false)
        assertTrue(missingPermission(lost))
        assertEquals(Step.ACCESSIBILITY, firstPending(lost))
    }
}

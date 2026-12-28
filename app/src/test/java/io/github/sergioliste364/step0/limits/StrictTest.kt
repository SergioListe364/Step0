package io.github.sergioliste364.step0.limits

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StrictTest {
    private val now = 1_800_000_000_000L
    private val on = Strict(on = true)

    @Test fun onlyMorePermissiveRulesLoosen() {
        assertTrue(loosens(BLOCKED, 30))
        assertTrue(loosens(BLOCKED, null))
        assertTrue(loosens(30, 31))
        assertTrue(loosens(30, null))
        assertFalse(loosens(30, 30))
        assertFalse(loosens(30, 15))
        assertFalse(loosens(30, BLOCKED))
        assertFalse(loosens(null, 30))
        assertFalse(loosens(null, null))
    }

    @Test fun waitsThenOpensThenLocksAgain() {
        assertEquals(StrictPhase.OFF, Strict().phase(now))
        assertEquals(StrictPhase.LOCKED, on.phase(now))
        val asked = on.request(now)
        assertEquals(StrictPhase.WAITING, asked.phase(now))
        assertEquals(StrictPhase.WAITING, asked.phase(now + STRICT_WAIT_MS - 1))
        assertEquals(StrictPhase.OPEN, asked.phase(now + STRICT_WAIT_MS))
        assertEquals(StrictPhase.LOCKED, asked.phase(now + STRICT_WAIT_MS + STRICT_WINDOW_MS))
    }

    @Test fun emergencyOpensNowButOncePerWeek() {
        val used = on.useEmergency(now)
        assertEquals(StrictPhase.OPEN, used.phase(now))
        val later = now + STRICT_WINDOW_MS
        assertFalse(used.canUseEmergency(later))
        assertEquals(StrictPhase.LOCKED, used.useEmergency(later).phase(later))
        assertTrue(used.canUseEmergency(now + STRICT_EMERGENCY_MS))
    }

    @Test fun movingTheClockBackDoesNotLockForever() {
        val asked = on.request(now).useEmergency(now)
        val before = now - STRICT_EMERGENCY_MS
        assertEquals(StrictPhase.LOCKED, asked.phase(before))
        assertTrue(asked.canUseEmergency(before))
    }
}

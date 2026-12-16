package io.github.sergioliste364.step0.limits

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LimitsTest {

    @Test fun accumulatesPerApp() {
        val u = DailyUsage(day = 100)
        u.add("a", 1_000, today = 100)
        u.add("a", 2_000, today = 100)
        u.add("b", 500, today = 100)
        assertEquals(3_000, u.usedMs("a", 100))
        assertEquals(500, u.usedMs("b", 100))
        assertEquals(0, u.usedMs("c", 100))
    }

    @Test fun resetsOnNewDay() {
        val u = DailyUsage(day = 100, used = mapOf("a" to 50_000L))
        assertEquals(0, u.usedMs("a", today = 101))
        u.add("a", 1_000, today = 101)
        assertEquals(1_000, u.usedMs("a", 101))
        assertEquals(101, u.day)
    }

    @Test fun addOnNewDayDropsYesterday() {
        val u = DailyUsage(day = 100, used = mapOf("a" to 50_000L, "b" to 10L))
        u.add("a", 1_000, today = 101)
        assertEquals(mapOf("a" to 1_000L), u.snapshot())
    }

    @Test fun verdicts() {
        assertEquals(Verdict.ALLOWED, verdict(rule = null, usedMs = 999_999))
        assertEquals(Verdict.BLOCKED, verdict(rule = BLOCKED, usedMs = 0))
        assertEquals(Verdict.ALLOWED, verdict(rule = 30, usedMs = 29 * 60_000L))
        assertEquals(Verdict.LIMIT_REACHED, verdict(rule = 30, usedMs = 30 * 60_000L))
    }

    @Test fun warnsInLastMinuteOnly() {
        assertFalse(shouldWarn(30, 28 * 60_000L))
        assertTrue(shouldWarn(30, 29 * 60_000L + 1))
        assertFalse(shouldWarn(30, 30 * 60_000L))
        assertFalse(shouldWarn(BLOCKED, 0))
        assertFalse(shouldWarn(null, 0))
    }
}

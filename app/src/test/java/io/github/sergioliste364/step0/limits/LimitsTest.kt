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

    @Test fun opensCountOnlyAfterAGap() {
        val o = Opens(DailyUsage(day = 1))
        assertTrue(o.use("a", 0, today = 1))
        assertFalse(o.use("a", 5_000, today = 1))
        assertFalse(o.exhausted("a", 1, 10_000, today = 1)) // sigue dentro
        assertTrue(o.exhausted("a", 1, 60_000, today = 1))
        assertFalse(o.exhausted("a", 2, 60_000, today = 1))
        assertFalse(o.exhausted("a", null, 60_000, today = 1))
        assertFalse(o.exhausted("a", 1, 60_000, today = 2))
    }

    @Test fun keepingAnAppOpenIsNotOpeningIt() {
        val o = Opens(DailyUsage(day = 1))
        o.keep("a", 0) // no estaba abierta: no hace nada
        assertTrue(o.use("a", 1_000, today = 1))
        o.keep("a", 25_000)
        assertFalse(o.use("a", 50_000, today = 1))
    }

    @Test fun groupsShareTime() {
        val g = Group(1, "Redes | y más", 30, setOf("a", "b"))
        assertEquals(30_000L, g.usedMs(DailyUsage(5, mapOf("a" to 10_000L, "b" to 20_000L, "c" to 9L)), today = 5))
        assertEquals(g, decodeGroup(g.encode()))
        assertEquals(null, decodeGroup("roto"))
        assertEquals(null, decodeGroup("1|0|a|cero"))
    }

    // 2027-01-01 fue viernes.
    private val friday = java.time.LocalDate.of(2027, 1, 1).toEpochDay()

    @Test fun weekendHasItsOwnLimit() {
        assertEquals(listOf(30, 60, 60, 30), (0L..3L).map { ruleOn(30, 60, friday + it) })
        assertEquals(30, ruleOn(30, null, friday + 1))
        assertEquals(BLOCKED, ruleOn(BLOCKED, 60, friday + 1))
        assertEquals(null, ruleOn(null, 60, friday + 1))
    }

    @Test fun weekendInAGroup() {
        val g = Group(1, "x", 30, setOf("a"), weekend = 60)
        assertEquals(listOf(30, 60, 60, 30), (0L..3L).map { g.minutesOn(friday + it) })
        assertEquals(g, decodeGroup(g.encode()))
        assertEquals(null, decodeGroup("1|30/0|a|x"))
        assertTrue(g.loosenedBy(g.copy(weekend = 61)))
        assertFalse(g.loosenedBy(g.copy(weekend = null)))
        assertTrue(g.copy(weekend = 10).loosenedBy(g.copy(weekend = null)))
    }

    @Test fun looseningAGroup() {
        val g = Group(1, "x", 30, setOf("a", "b"))
        assertTrue(g.loosenedBy(null))
        assertTrue(g.loosenedBy(g.copy(minutes = 31)))
        assertTrue(g.loosenedBy(g.copy(apps = setOf("a"))))
        assertFalse(g.loosenedBy(g.copy(name = "y", minutes = 20, apps = setOf("a", "b", "c"))))
    }

    @Test fun comingBackFromANoticeIsNotANewOpen() {
        val o = Opens(DailyUsage(day = 1))
        o.use("a", 0, today = 1)
        o.resume("a", 120_000)
        assertFalse(o.exhausted("a", max = 1, nowMs = 121_000, today = 1))
        assertFalse(o.use("a", 121_000, today = 1))
    }

    @Test fun stretchCountsOnlyTimeInARow() {
        val s = Stretch()
        s.add("a", 1_000, nowMs = 1_000)
        s.add("a", 1_000, nowMs = 2_000)
        assertEquals(2_000, s.ms("a", 2_000))
        // Mirar un mensaje un momento no corta el rato.
        s.add("a", 1_000, nowMs = 2_000 + STRETCH_GAP_MS)
        assertEquals(3_000, s.ms("a", 2_000 + STRETCH_GAP_MS))
        // Ni pasar un momento por otra app vigilada.
        s.add("b", 500, nowMs = 2_500 + STRETCH_GAP_MS)
        assertEquals(500, s.ms("b", 2_500 + STRETCH_GAP_MS))
        assertEquals(3_000, s.ms("a", 2_500 + STRETCH_GAP_MS))
        s.add("a", 1_000, nowMs = 3_000 + 2 * STRETCH_GAP_MS)
        assertEquals(1_000, s.ms("a", 3_000 + 2 * STRETCH_GAP_MS))
        s.reset("a")
        assertEquals(0, s.ms("a", 3_000 + 2 * STRETCH_GAP_MS))
    }
}

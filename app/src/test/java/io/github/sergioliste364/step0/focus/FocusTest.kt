package io.github.sergioliste364.step0.focus

import io.github.sergioliste364.step0.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

class FocusTest {
    private val zone = ZoneId.of("Europe/Madrid")
    private val weekdays = DayOfWeek.entries.take(5).toSet()

    /** 2026-12-21 es lunes. */
    private fun at(day: Int, hour: Int, min: Int = 0) =
        LocalDateTime.of(2026, 12, day, hour, min).atZone(zone).toInstant().toEpochMilli()

    @Test fun plainSessionIsOneBlock() {
        val s = Session(0, 180 * MINUTE)
        assertEquals(PhaseKind.WORK, s.phaseAt(90 * MINUTE)!!.kind)
        assertEquals(180 * MINUTE, s.phaseAt(0)!!.endMs)
        assertNull(s.phaseAt(180 * MINUTE))
        assertNull(s.phaseAt(-1))
    }

    @Test fun pomodoroAlternatesAndEndsWithWork() {
        val p = Pomodoro(25, 5, 15, 5)
        assertEquals(25 * 5 + 5 * 3 + 15, p.totalMinutes)
        val s = Session(0, p.totalMinutes * MINUTE, p)
        val phases = s.phases.toList()
        assertEquals(9, phases.size)
        assertEquals(PhaseKind.WORK, phases.last().kind)
        assertEquals(s.endMs, phases.last().endMs)
        // El descanso tras la cuarta ronda es el largo.
        val longRest = phases.single { it.kind == PhaseKind.REST && it.round == 4 }
        assertEquals(15 * MINUTE, longRest.endMs - longRest.startMs)
        assertEquals(PhaseKind.REST, s.phaseAt(25 * MINUTE)!!.kind)
        assertEquals(2, s.phaseAt(30 * MINUTE)!!.round)
    }

    @Test fun workTimeSkipsRests() {
        val s = Session(0, 60 * MINUTE, Pomodoro())
        assertEquals(50 * MINUTE, s.workMs(0, 60 * MINUTE))
        assertEquals(10 * MINUTE, s.workMs(20 * MINUTE, 35 * MINUTE))
        assertEquals(0, s.workMs(26 * MINUTE, 29 * MINUTE))
        assertEquals(50 * MINUTE, s.workMs(0, 999 * MINUTE))
    }

    @Test fun scheduleRunsOnItsDays() {
        val s = Schedule(1, weekdays, 16 * 60, 19 * 60)
        assertEquals(at(21, 16) to at(21, 19), s.runningAt(at(21, 17), zone))
        assertNull(s.runningAt(at(21, 19), zone))
        assertNull(s.runningAt(at(26, 17), zone)) // sábado
        assertNull(s.copy(enabled = false).runningAt(at(21, 17), zone))
        assertEquals(at(28, 16), s.nextStart(at(25, 20), zone)) // del viernes al lunes
    }

    @Test fun overnightScheduleContinuesNextDay() {
        val s = Schedule(1, setOf(DayOfWeek.FRIDAY), 23 * 60, 7 * 60)
        assertEquals(at(25, 23) to at(26, 7), s.runningAt(at(26, 6), zone))
        assertNull(s.runningAt(at(25, 6), zone))
    }

    @Test fun manualSessionWinsAndEndingSkipsOnlyThatRun() {
        val data = FocusData(
            manual = Session(at(21, 17), at(21, 18), strict = true),
            schedules = listOf(Schedule(1, weekdays, 16 * 60, 19 * 60)),
        )
        assertFalse(data.active(at(21, 17, 30), zone)!!.scheduled)
        assertTrue(data.active(at(21, 18, 30), zone)!!.scheduled)
        val skipped = data.copy(manual = null, skipUntilMs = at(21, 19))
        assertNull(skipped.active(at(21, 18, 30), zone))
        assertTrue(skipped.active(at(22, 17), zone)!!.scheduled)
    }

    @Test fun nextChangeIsPhaseEndOrNextSchedule() {
        val data = FocusData(schedules = listOf(Schedule(1, weekdays, 16 * 60, 19 * 60, pomodoro = true)))
        assertEquals(at(21, 16), data.nextChange(at(21, 10), zone))
        assertEquals(at(21, 16, 25), data.nextChange(at(21, 16), zone))
        assertNull(FocusData().nextChange(0, zone))
    }

    @Test fun whatIsBlocked() {
        val all = FocusConfig(allowed = setOf("notas"), restApps = setOf("musica"))
        assertTrue(all.blocks("juego", PhaseKind.WORK, true))
        assertTrue(all.blocks("juego", PhaseKind.REST, true))
        assertFalse(all.blocks("notas", PhaseKind.WORK, true))
        assertTrue(all.blocks("musica", PhaseKind.WORK, true))
        assertFalse(all.blocks("musica", PhaseKind.REST, true))
        // Sin descansos, la lista de apps de descanso no cuenta.
        assertFalse(all.copy(allowed = setOf("musica")).blocks("musica", PhaseKind.WORK, false))
        val only = FocusConfig(scope = Scope.ONLY, blocked = setOf("juego"))
        assertTrue(only.blocks("juego", PhaseKind.WORK, true))
        assertFalse(only.blocks("notas", PhaseKind.WORK, true))
    }

    @Test fun survivesSaving() {
        val session = Session(1, 2, Pomodoro(50, 10, 20, 3), strict = true)
        assertEquals(session, decodeSession(session.encode()))
        assertEquals(session.copy(pomodoro = null), decodeSession(session.copy(pomodoro = null).encode()))
        val schedule = Schedule(9, weekdays, 60, 90, pomodoro = true, enabled = false)
        assertEquals(schedule, decodeSchedule(schedule.encode()))
        assertNull(decodeSession("roto"))
        assertNull(decodeSchedule("1|2"))
        assertNull(decodePomodoro("0,5,15,4"))
    }

    @Test fun workCrossingMidnightGoesToEachDay() {
        val zone = ZoneId.of("Europe/Madrid")
        val day = LocalDate.of(2026, 12, 28)
        val start = day.atTime(23, 30).atZone(zone).toInstant().toEpochMilli()
        val session = Session(start, start + 90 * 60_000L)
        assertEquals(
            mapOf(day.toEpochDay() to 30 * 60_000L, day.toEpochDay() + 1 to 60 * 60_000L),
            session.workByDay(start, session.endMs, zone),
        )
    }

    @Test fun texts() {
        assertEquals("3 h", durationText(180))
        assertEquals("1 h 35 min", durationText(95))
        assertEquals(R.string.focus_weekdays, daysPreset(weekdays))
        assertNull(daysPreset(setOf(DayOfWeek.WEDNESDAY, DayOfWeek.MONDAY)))
        withLocale("es") { assertEquals("L X", daysLetters(setOf(DayOfWeek.WEDNESDAY, DayOfWeek.MONDAY))) }
        assertEquals("09:05", clockText(545))
    }

    @Test fun articleBeforeTheTime() {
        withLocale("es") {
            assertEquals("la 1:30", withArticle("1:30"))
            assertEquals("la 01:00", withArticle("01:00"))
            assertEquals("las 13:00", withArticle("13:00"))
            assertEquals("las 10:15", withArticle("10:15"))
        }
        withLocale("en") { assertEquals("1:30", withArticle("1:30")) }
    }

    private fun withLocale(language: String, block: () -> Unit) {
        val before = Locale.getDefault()
        Locale.setDefault(Locale(language))
        try {
            block()
        } finally {
            Locale.setDefault(before)
        }
    }
}

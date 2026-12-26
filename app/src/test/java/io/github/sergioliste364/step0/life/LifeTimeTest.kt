package io.github.sergioliste364.step0.life

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class LifeTimeTest {
    @Test fun fourHoursADay() {
        val c = screenTimeCost(4 * 60)
        assertEquals(1460, c.hoursPerYear)
        assertEquals(60, c.daysPerYear)
        assertEquals(25, c.awakePercent)
        assertEquals(8.3, c.yearsIn50, 0.001)
    }

    @Test fun weekStartsOnMondayAndIgnoresFutureDays() {
        val wednesday = LocalDate.of(2026, 12, 16).toEpochDay()
        val monday = wednesday - 2
        val r = weekReport(mapOf(monday to 2, monday + 1 to 4, wednesday to 0, monday - 1 to 3), wednesday)
        assertEquals(listOf(2, 4, 0, null, null, null, null), r.stopsPerDay)
        assertEquals(6, r.stops)
        assertEquals(30, r.savedMinutes)
        assertEquals(10, r.avgMinutesPerDay)
        assertEquals(15, r.lastWeekSavedMinutes)
    }

    @Test fun durations() {
        assertEquals("45 min", formatDuration(45))
        assertEquals("2 h", formatDuration(120))
        assertEquals("2 h 15 min", formatDuration(135))
    }

    @Test fun years() {
        assertEquals("0,5 años", yearsText(0.5))
        assertEquals("1 año", yearsText(1.0))
        assertEquals("8,3 años", yearsText(8.3))
    }

    @Test fun mondayMessage() {
        val sunday = LocalDate.of(2026, 12, 20).toEpochDay()
        val r = weekReport(mapOf(sunday to 14, sunday - 7 to 2), sunday)
        assertEquals("Recuperaste 1 h 10 min, una media de 10 min al día. La semana anterior: 10 min.", weeklyMessage(r))
        assertEquals("La semana pasada Step0 no tuvo que pararte ni una vez.", weeklyMessage(weekReport(emptyMap(), sunday)))
    }
}

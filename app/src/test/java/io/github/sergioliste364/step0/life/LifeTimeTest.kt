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
}

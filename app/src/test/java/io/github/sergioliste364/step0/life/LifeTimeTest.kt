package io.github.sergioliste364.step0.life

import io.github.sergioliste364.step0.R
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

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
        val spanish = Locale.forLanguageTag("es-ES")
        assertEquals("0,5", yearsNumber(0.5, spanish))
        assertEquals("1", yearsNumber(1.0, spanish))
        assertEquals("8.3", yearsNumber(8.3, Locale.US))
        assertEquals(1, yearsQuantity(1.0))
        assertEquals(2, yearsQuantity(8.3))
    }

    @Test fun mondayMessage() {
        val sunday = LocalDate.of(2026, 12, 20).toEpochDay()
        val r = weekReport(mapOf(sunday to 14, sunday - 7 to 2), sunday)
        assertEquals(R.string.life_weekly_recovered to listOf("1 h 10 min", "10 min", "10 min"), weeklyMessage(r))
        assertEquals(R.string.life_weekly_none to emptyList<String>(), weeklyMessage(weekReport(emptyMap(), sunday)))
    }
}

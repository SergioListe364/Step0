package io.github.sergioliste364.step0.life

import io.github.sergioliste364.step0.R
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale

/** Lo que suma una media de pantalla diaria a lo largo del tiempo. */
data class ScreenTimeCost(
    val hoursPerYear: Int,
    /** Días completos (24 h) al año. */
    val daysPerYear: Int,
    /** Parte de las horas despiertas (16 h al día), en %. */
    val awakePercent: Int,
    /** Años completos frente a la pantalla en los próximos 50 años. */
    val yearsIn50: Double,
)

fun screenTimeCost(minutesPerDay: Int): ScreenTimeCost {
    val hoursPerYear = minutesPerDay * 365 / 60
    return ScreenTimeCost(
        hoursPerYear = hoursPerYear,
        daysPerYear = hoursPerYear / 24,
        awakePercent = Math.round(minutesPerDay * 100f / (16 * 60)),
        yearsIn50 = Math.round(minutesPerDay * 50.0 / (24 * 60) * 10) / 10.0,
    )
}

/**
 * Minutos que estimamos que te ahorras cada vez que Step0 te para (Reels, app bloqueada o límite):
 * lo que suele durar una sesión de deslizar vídeos.
 */
const val MINUTES_PER_STOP = 5

/** Informe de una semana (lunes a domingo). */
data class WeekReport(
    /** Paradas por día, de lunes a domingo. Los días futuros valen null. */
    val stopsPerDay: List<Int?>,
    val stops: Int,
    val savedMinutes: Int,
    /** Media de minutos ahorrados por día, contando solo los días que ya han pasado o están en curso. */
    val avgMinutesPerDay: Int,
    val lastWeekSavedMinutes: Int,
)

/** [stops] = paradas por día (epochDay -> número). */
fun weekReport(stops: Map<Long, Int>, today: Long): WeekReport {
    val monday = LocalDate.ofEpochDay(today).with(DayOfWeek.MONDAY).toEpochDay()
    val perDay = (0 until 7).map { i -> if (monday + i > today) null else stops[monday + i] ?: 0 }
    val total = perDay.sumOf { it ?: 0 }
    val elapsed = (today - monday + 1).toInt()
    val lastWeek = (1..7).sumOf { stops[monday - it] ?: 0 }
    return WeekReport(
        stopsPerDay = perDay,
        stops = total,
        savedMinutes = total * MINUTES_PER_STOP,
        avgMinutesPerDay = total * MINUTES_PER_STOP / elapsed,
        lastWeekSavedMinutes = lastWeek * MINUTES_PER_STOP,
    )
}

/** Cifra de años con la coma o el punto del idioma: 8.3 -> "8,3"; 1.0 -> "1". */
fun yearsNumber(years: Double, locale: Locale): String =
    NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 1 }.format(years)

/** Cantidad para el plural de "año": solo 1.0 es singular. */
fun yearsQuantity(years: Double): Int = if (years == 1.0) 1 else 2

/** "2 h 15 min", "45 min". */
fun formatDuration(minutes: Int): String = when {
    minutes < 60 -> "$minutes min"
    minutes % 60 == 0 -> "${minutes / 60} h"
    else -> "${minutes / 60} h ${minutes % 60} min"
}

/** Texto de la notificación del lunes (recurso y sus huecos), con la semana que acaba de terminar. */
fun weeklyMessage(r: WeekReport): Pair<Int, List<String>> = when {
    r.stops == 0 -> R.string.life_weekly_none to emptyList()
    else -> R.string.life_weekly_recovered to
        listOf(r.savedMinutes, r.avgMinutesPerDay, r.lastWeekSavedMinutes).map(::formatDuration)
}

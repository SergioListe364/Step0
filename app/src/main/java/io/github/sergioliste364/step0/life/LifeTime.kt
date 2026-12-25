package io.github.sergioliste364.step0.life

import java.time.DayOfWeek
import java.time.LocalDate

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

/** 8.3 -> "8,3 años"; 1.0 -> "1 año". */
fun yearsText(years: Double): String =
    years.toString().removeSuffix(".0").replace('.', ',') + if (years == 1.0) " año" else " años"

/** "2 h 15 min", "45 min". */
fun formatDuration(minutes: Int): String = when {
    minutes < 60 -> "$minutes min"
    minutes % 60 == 0 -> "${minutes / 60} h"
    else -> "${minutes / 60} h ${minutes % 60} min"
}

/** Texto de la notificación del lunes, a partir del informe de la semana que acaba de terminar. */
fun weeklyMessage(r: WeekReport): String = when {
    r.stops == 0 -> "La semana pasada Step0 no tuvo que pararte ni una vez."
    else -> "Recuperaste ${formatDuration(r.savedMinutes)}, una media de ${formatDuration(r.avgMinutesPerDay)} al día. " +
        "La semana anterior: ${formatDuration(r.lastWeekSavedMinutes)}."
}

package io.github.sergioliste364.step0.focus

import androidx.annotation.StringRes
import io.github.sergioliste364.step0.R
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

const val MINUTE = 60_000L

/** Cada cuántas rondas toca el descanso largo. */
const val LONG_REST_EVERY = 4

/** Tiempos en minutos. */
data class Pomodoro(val work: Int = 25, val rest: Int = 5, val longRest: Int = 15, val rounds: Int = 4) {
    /** Lo que dura entero: tras la última ronda ya no hay descanso. */
    val totalMinutes: Int
        get() = (1..rounds).sumOf { work + if (it == rounds) 0 else restAfter(it) }

    fun restAfter(round: Int) = if (round % LONG_REST_EVERY == 0) longRest else rest
}

enum class PhaseKind { WORK, REST }

data class Phase(val kind: PhaseKind, val round: Int, val startMs: Long, val endMs: Long)

/** Un rato de concentración, empezado a mano o por un horario. Sin [pomodoro] es un único bloque. */
data class Session(
    val startMs: Long,
    val endMs: Long,
    val pomodoro: Pomodoro? = null,
    /** Terminar antes de tiempo cuesta: hay que esperar. */
    val strict: Boolean = false,
    val scheduled: Boolean = false,
) {
    val phases: Sequence<Phase>
        get() = sequence {
            if (pomodoro == null) {
                yield(Phase(PhaseKind.WORK, 1, startMs, endMs))
                return@sequence
            }
            var at = startMs
            var round = 1
            while (at < endMs) {
                val workEnd = minOf(at + pomodoro.work * MINUTE, endMs)
                yield(Phase(PhaseKind.WORK, round, at, workEnd))
                val restEnd = minOf(workEnd + pomodoro.restAfter(round) * MINUTE, endMs)
                if (workEnd < restEnd) yield(Phase(PhaseKind.REST, round, workEnd, restEnd))
                at = restEnd
                round++
            }
        }

    fun phaseAt(nowMs: Long): Phase? = phases.firstOrNull { nowMs >= it.startMs && nowMs < it.endMs }

    /** Tiempo de trabajo (sin descansos) entre dos momentos. */
    fun workMs(fromMs: Long, toMs: Long): Long = phases
        .filter { it.kind == PhaseKind.WORK }
        .sumOf { (minOf(it.endMs, toMs) - maxOf(it.startMs, fromMs)).coerceAtLeast(0) }

    /** Lo mismo, repartido por días (epochDay): una sesión puede cruzar la medianoche. */
    fun workByDay(fromMs: Long, toMs: Long, zone: ZoneId): Map<Long, Long> =
        generateSequence(fromMs.toDate(zone)) { it.plusDays(1) }
            .takeWhile { it.at(0, zone) < toMs }
            .associate { it.toEpochDay() to workMs(maxOf(fromMs, it.at(0, zone)), minOf(toMs, it.plusDays(1).at(0, zone))) }
}

/** Horario semanal. Si acaba antes de la hora a la que empieza, acaba al día siguiente. */
data class Schedule(
    val id: Long,
    val days: Set<DayOfWeek>,
    /** Minutos desde medianoche. */
    val start: Int,
    val end: Int,
    val pomodoro: Boolean = false,
    val enabled: Boolean = true,
) {
    private fun startOn(day: LocalDate, zone: ZoneId) = day.at(start, zone)
    private fun endOn(day: LocalDate, zone: ZoneId) = (if (end > start) day else day.plusDays(1)).at(end, zone)

    /** Inicio y fin de la vez que está en marcha ahora, si la hay. */
    fun runningAt(nowMs: Long, zone: ZoneId): Pair<Long, Long>? {
        if (!enabled) return null
        val today = nowMs.toDate(zone)
        return listOf(today, today.minusDays(1))
            .filter { it.dayOfWeek in days }
            .map { startOn(it, zone) to endOn(it, zone) }
            .firstOrNull { (s, e) -> nowMs in s until e }
    }

    fun nextStart(nowMs: Long, zone: ZoneId): Long? {
        if (!enabled) return null
        val today = nowMs.toDate(zone)
        return (0L..7L).map { today.plusDays(it) }
            .filter { it.dayOfWeek in days }
            .map { startOn(it, zone) }
            .firstOrNull { it > nowMs }
    }
}

private fun LocalDate.at(minutes: Int, zone: ZoneId) =
    atTime(minutes / 60, minutes % 60).atZone(zone).toInstant().toEpochMilli()

private fun Long.toDate(zone: ZoneId) = java.time.Instant.ofEpochMilli(this).atZone(zone).toLocalDate()

enum class Scope { ALL_EXCEPT, ONLY }

/** Lo que se bloquea al concentrarse y cómo empieza la próxima sesión. */
data class FocusConfig(
    val scope: Scope = Scope.ALL_EXCEPT,
    val allowed: Set<String> = emptySet(),
    val blocked: Set<String> = emptySet(),
    /** Apps que solo se abren en los descansos del Pomodoro. */
    val restApps: Set<String> = emptySet(),
    val minutes: Int = 60,
    val pomodoro: Pomodoro = Pomodoro(),
    val usePomodoro: Boolean = false,
    val strict: Boolean = false,
) {
    /**
     * ¿Se bloquea esta app en la fase [kind]? Si la sesión tiene descansos ([pomodoro]),
     * las apps de descanso mandan sobre la lista general.
     */
    fun blocks(pkg: String, kind: PhaseKind, pomodoro: Boolean): Boolean = when {
        pomodoro && pkg in restApps -> kind == PhaseKind.WORK
        scope == Scope.ALL_EXCEPT -> pkg !in allowed
        else -> pkg in blocked
    }

    fun newSession(nowMs: Long) = Session(
        nowMs,
        nowMs + (if (usePomodoro) pomodoro.totalMinutes else minutes) * MINUTE,
        pomodoro.takeIf { usePomodoro },
        strict,
    )
}

data class FocusData(
    val config: FocusConfig = FocusConfig(),
    val manual: Session? = null,
    val schedules: List<Schedule> = emptyList(),
    /** Los horarios que acaban como tarde a esta hora se han terminado antes de tiempo. */
    val skipUntilMs: Long = 0,
) {
    /** La sesión en marcha: la empezada a mano manda sobre los horarios. */
    fun active(nowMs: Long, zone: ZoneId): Session? =
        manual?.takeIf { nowMs in it.startMs until it.endMs } ?: scheduled(nowMs, zone)

    fun scheduled(nowMs: Long, zone: ZoneId): Session? = schedules
        .mapNotNull { s -> s.runningAt(nowMs, zone)?.let { s to it } }
        .filter { (_, run) -> run.second > skipUntilMs }
        .maxByOrNull { (_, run) -> run.second }
        ?.let { (s, run) ->
            Session(run.first, run.second, config.pomodoro.takeIf { s.pomodoro }, config.strict, scheduled = true)
        }

    /** Cuándo hay que volver a mirar: el próximo cambio de fase o el próximo horario. */
    fun nextChange(nowMs: Long, zone: ZoneId): Long? = listOfNotNull(
        active(nowMs, zone)?.phaseAt(nowMs)?.endMs,
        schedules.mapNotNull { it.nextStart(nowMs, zone) }.minOrNull(),
    ).minOrNull()
}

// ---------- Textos ----------

/** 95 -> "1 h 35 min". */
fun durationText(minutes: Int): String = when {
    minutes < 60 -> "$minutes min"
    minutes % 60 == 0 -> "${minutes / 60} h"
    else -> "${minutes / 60} h ${minutes % 60} min"
}

/** Idioma en el que salen los textos: con el móvil en francés, por ejemplo, la app está en inglés. */
fun uiLocale(): Locale = Locale.getDefault().takeIf { it.language in setOf("en", "es") } ?: Locale.ENGLISH

/** En español, "16:00" -> "las 16:00" y "1:30" -> "la 1:30"; en otros idiomas, la hora tal cual. */
fun withArticle(time: String): String = when {
    uiLocale().language != "es" -> time
    Regex("0?1\\D.*").matches(time) -> "la $time"
    else -> "las $time"
}

fun clockText(minutes: Int): String = "%02d:%02d".format(minutes / 60, minutes % 60)

fun dayLetter(day: DayOfWeek): String = day.getDisplayName(TextStyle.NARROW, uiLocale())

/** Nombre del conjunto de días, o null si no tiene uno propio y hay que listar [daysLetters]. */
@StringRes
fun daysPreset(days: Set<DayOfWeek>): Int? = when (days) {
    DayOfWeek.entries.toSet() -> R.string.focus_every_day
    DayOfWeek.entries.take(5).toSet() -> R.string.focus_weekdays
    setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY) -> R.string.focus_weekends
    else -> null
}

fun daysLetters(days: Set<DayOfWeek>): String = days.sorted().joinToString(" ") { dayLetter(it) }

// ---------- Para guardarlo como texto ----------

fun Pomodoro.encode() = "$work,$rest,$longRest,$rounds"
fun decodePomodoro(text: String): Pomodoro? {
    val n = text.split(",").mapNotNull { it.toIntOrNull() }
    // Con duraciones de cero la sesión no avanzaría nunca.
    return if (n.size == 4 && n.all { it > 0 }) Pomodoro(n[0], n[1], n[2], n[3]) else null
}

fun Session.encode() = "$startMs|$endMs|${pomodoro?.encode().orEmpty()}|$strict"
fun decodeSession(text: String): Session? {
    val p = text.split("|")
    if (p.size != 4) return null
    return Session(p[0].toLongOrNull() ?: return null, p[1].toLongOrNull() ?: return null, decodePomodoro(p[2]), p[3].toBoolean())
}

fun Schedule.encode() = "$id|${days.sorted().joinToString("") { "${it.value}" }}|$start|$end|$pomodoro|$enabled"
fun decodeSchedule(text: String): Schedule? {
    val p = text.split("|")
    if (p.size != 6) return null
    return Schedule(
        p[0].toLongOrNull() ?: return null,
        p[1].mapNotNull { c -> c.digitToIntOrNull()?.takeIf { it in 1..7 }?.let(DayOfWeek::of) }.toSet(),
        p[2].toIntOrNull() ?: return null,
        p[3].toIntOrNull() ?: return null,
        p[4].toBoolean(),
        p[5].toBoolean(),
    )
}

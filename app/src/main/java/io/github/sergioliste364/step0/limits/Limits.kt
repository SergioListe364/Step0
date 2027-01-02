package io.github.sergioliste364.step0.limits

import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Regla por app guardada como minutos: [BLOCKED] (0) = bloqueada, >0 = límite diario.
 * Sin regla = sin límite.
 */
const val BLOCKED = 0

fun isWeekend(day: Long): Boolean = LocalDate.ofEpochDay(day).dayOfWeek >= DayOfWeek.SATURDAY

/** La regla que toca el día [day]. [weekend] solo cuenta si hay un límite diario: una app bloqueada lo está siempre. */
fun ruleOn(rule: Int?, weekend: Int?, day: Long): Int? =
    if (rule != null && rule > 0 && weekend != null && isWeekend(day)) weekend else rule

/** Tiempo de uso de hoy por app. Al cambiar de día se reinicia a cero. */
class DailyUsage(day: Long, used: Map<String, Long> = emptyMap()) {
    var day = day
        private set
    private val used = used.toMutableMap()

    fun add(pkg: String, ms: Long, today: Long) {
        rollTo(today)
        used[pkg] = (used[pkg] ?: 0) + ms
    }

    fun usedMs(pkg: String, today: Long): Long {
        rollTo(today)
        return used[pkg] ?: 0
    }

    fun snapshot(): Map<String, Long> = used.toMap()

    private fun rollTo(today: Long) {
        if (today != day) {
            day = today
            used.clear()
        }
    }
}

/** Varias apps que comparten un tiempo al día. [weekend]: minutos de sábado y domingo, si son otros. */
data class Group(val id: Int, val name: String, val minutes: Int, val apps: Set<String>, val weekend: Int? = null) {
    fun minutesOn(day: Long): Int = if (weekend != null && isWeekend(day)) weekend else minutes

    fun usedMs(usage: DailyUsage, today: Long): Long = apps.sumOf { usage.usedMs(it, today) }

    /** ¿Es [new] más permisivo? Más minutos, o alguna app que deja de contar (null = se borra). */
    fun loosenedBy(new: Group?): Boolean = new == null || new.minutes > minutes ||
        (new.weekend ?: new.minutes) > (weekend ?: minutes) || !new.apps.containsAll(apps)

    // El nombre va al final porque puede llevar cualquier carácter.
    fun encode() = "$id|$minutes${weekend?.let { "/$it" }.orEmpty()}|${apps.joinToString(",")}|$name"
}

fun decodeGroup(text: String): Group? {
    val parts = text.split("|", limit = 4)
    if (parts.size < 4) return null
    val minutes = parts[1].split("/").map { it.toIntOrNull()?.takeIf { n -> n > 0 } ?: return null }
    if (minutes.size > 2) return null
    return Group(
        parts[0].toIntOrNull() ?: return null,
        parts[3],
        minutes[0],
        parts[2].split(",").filter { it.isNotEmpty() }.toSet(),
        minutes.getOrNull(1),
    )
}

/** Rato seguido en cada app. Dejarla más de [STRETCH_GAP_MS] lo pone a cero. */
class Stretch {
    private class Run(val ms: Long, val seenMs: Long)

    private val runs = mutableMapOf<String, Run>()

    fun ms(pkg: String, nowMs: Long): Long = runs[pkg]?.takeIf { nowMs - it.seenMs <= STRETCH_GAP_MS }?.ms ?: 0

    fun add(pkg: String, deltaMs: Long, nowMs: Long) {
        runs[pkg] = Run(ms(pkg, nowMs) + deltaMs, nowMs)
    }

    fun reset(pkg: String) {
        runs.remove(pkg)
    }
}

const val STRETCH_GAP_MS = 2 * 60_000L

/**
 * Cuenta las veces que se abre cada app. Volver a ella antes de [OPEN_GAP_MS] es seguir usándola, no abrirla otra vez.
 * [count] lleva las de hoy (veces, no milisegundos).
 */
class Opens(val count: DailyUsage) {
    private val seen = mutableMapOf<String, Long>()

    fun inUse(pkg: String, nowMs: Long) = seen[pkg]?.let { nowMs - it < OPEN_GAP_MS } == true

    fun exhausted(pkg: String, max: Int?, nowMs: Long, today: Long): Boolean =
        max != null && !inUse(pkg, nowMs) && count.usedMs(pkg, today) >= max

    /** Sigue abierta aunque ahora no se vea (cortina de notificaciones). */
    fun keep(pkg: String, nowMs: Long) {
        if (inUse(pkg, nowMs)) resume(pkg, nowMs)
    }

    /** Vuelve de un aviso de Step0: por mucho que haya tardado, no cuenta como abrirla otra vez. */
    fun resume(pkg: String, nowMs: Long) {
        seen[pkg] = nowMs
    }

    /** La app está en uso. Devuelve true si eso cuenta como abrirla. */
    fun use(pkg: String, nowMs: Long, today: Long): Boolean {
        val opened = !inUse(pkg, nowMs)
        if (opened) count.add(pkg, 1, today)
        seen[pkg] = nowMs
        return opened
    }
}

private const val OPEN_GAP_MS = 30_000L

enum class Verdict { ALLOWED, BLOCKED, LIMIT_REACHED }

fun verdict(rule: Int?, usedMs: Long): Verdict = when {
    rule == null -> Verdict.ALLOWED
    rule == BLOCKED -> Verdict.BLOCKED
    usedMs >= rule * 60_000L -> Verdict.LIMIT_REACHED
    else -> Verdict.ALLOWED
}

/** Avisar cuando quede un minuto o menos (y aún no se haya agotado). */
fun shouldWarn(rule: Int?, usedMs: Long): Boolean =
    rule != null && rule > 0 && rule * 60_000L - usedMs in 1..60_000

fun formatMinutes(ms: Long): String = "${ms / 60_000} min"

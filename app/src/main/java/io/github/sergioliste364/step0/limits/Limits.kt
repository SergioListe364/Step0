package io.github.sergioliste364.step0.limits

/**
 * Regla por app guardada como minutos: [BLOCKED] (0) = bloqueada, >0 = límite diario.
 * Sin regla = sin límite.
 */
const val BLOCKED = 0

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

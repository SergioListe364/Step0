package io.github.sergioliste364.step0.limits

const val STRICT_WAIT_MS = 30 * 60_000L
const val STRICT_WINDOW_MS = 10 * 60_000L
const val STRICT_EMERGENCY_MS = 7 * 24 * 60 * 60_000L

/** ¿Es la regla nueva más permisiva? La más dura es bloquear (0) y la más suave, no tener límite (null). */
fun loosens(old: Int?, new: Int?): Boolean = (new ?: Int.MAX_VALUE) > (old ?: Int.MAX_VALUE)

enum class StrictPhase { OFF, LOCKED, WAITING, OPEN }

/**
 * Modo estricto: endurecer un límite es inmediato; para relajarlo hay que pedirlo y esperar media hora.
 * Entonces se puede cambiar todo durante 10 minutos.
 */
data class Strict(
    val on: Boolean = false,
    /** Cuándo se abren los cambios que se han pedido (0 = no se han pedido). */
    val opensAtMs: Long = 0,
    /** Última salida de emergencia. */
    val emergencyMs: Long = 0,
) {
    fun phase(nowMs: Long): StrictPhase = when {
        !on -> StrictPhase.OFF
        nowMs in opensAtMs until opensAtMs + STRICT_WINDOW_MS -> StrictPhase.OPEN
        // Más lejos que la espera solo puede ser que se haya cambiado la hora: se vuelve a pedir.
        nowMs in opensAtMs - STRICT_WAIT_MS until opensAtMs -> StrictPhase.WAITING
        else -> StrictPhase.LOCKED
    }

    fun request(nowMs: Long) = copy(opensAtMs = nowMs + STRICT_WAIT_MS)

    /** Una por semana, para que haya salida pero no costumbre. */
    fun canUseEmergency(nowMs: Long): Boolean = nowMs !in emergencyMs until emergencyMs + STRICT_EMERGENCY_MS

    fun useEmergency(nowMs: Long) = if (canUseEmergency(nowMs)) copy(opensAtMs = nowMs, emergencyMs = nowMs) else this
}

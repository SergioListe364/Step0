package io.github.sergioliste364.step0.onboarding

/**
 * Pasos del asistente. Solo hay dos permisos: accesibilidad (imprescindible) y que Android
 * no cierre Step0 por ahorro de batería. Los "ajustes restringidos" de Android 13+ no son un
 * paso aparte: se explican dentro del de accesibilidad, solo si hacen falta.
 */
enum class Step { WELCOME, ACCESSIBILITY, BATTERY, DONE }

/** Lo que sabemos ahora mismo del dispositivo y de lo que ha hecho el usuario. */
data class PermState(
    val welcomeSeen: Boolean,
    /** Android 13+ e instalada fuera de Google Play: Android puede pedir "permitir ajustes restringidos". */
    val needsRestricted: Boolean,
    val accessibilityOn: Boolean,
    val batteryUnrestricted: Boolean,
    /** Activada en Ajustes pero el servicio no corre (Android lo paró tras un fallo). */
    val serviceStuck: Boolean = false,
)

/** Primer paso pendiente; DONE si no falta nada. */
fun firstPending(s: PermState): Step = when {
    !s.welcomeSeen -> Step.WELCOME
    !s.accessibilityOn -> Step.ACCESSIBILITY
    !s.batteryUnrestricted -> Step.BATTERY
    else -> Step.DONE
}

/** Pasos que se enseñan en la barra de progreso. */
fun visibleSteps(@Suppress("UNUSED_PARAMETER") s: PermState): List<Step> = Step.entries

/** Falta algo imprescindible (para el aviso de la pantalla principal). */
fun missingPermission(s: PermState): Boolean = !s.accessibilityOn || !s.batteryUnrestricted

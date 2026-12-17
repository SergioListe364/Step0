package io.github.sergioliste364.step0.onboarding

/**
 * Pasos del asistente. En Android 13+ con la app instalada fuera de Google Play, primero hay que
 * permitir los "ajustes restringidos"; si no, Android no deja activar la accesibilidad.
 */
enum class Step { WELCOME, RESTRICTED, ACCESSIBILITY, BATTERY, XIAOMI, NOTIFICATIONS, DONE }

/** Lo que sabemos ahora mismo del dispositivo y de lo que ha hecho el usuario. */
data class PermState(
    val welcomeSeen: Boolean,
    /** Android 13+ e instalada fuera de Google Play: hay que permitir "ajustes restringidos". */
    val needsRestricted: Boolean,
    val restrictedConfirmed: Boolean,
    val accessibilityOn: Boolean,
    val batteryUnrestricted: Boolean,
    /** Puede enseñar la notificación del informe semanal (siempre true antes de Android 13). */
    val notificationsAllowed: Boolean = true,
    /** Ya se le preguntó por el informe semanal, dijera lo que dijera. */
    val notificationsAsked: Boolean = false,
    /** Xiaomi/Redmi/POCO: HyperOS cierra apps a la fuerza y eso apaga la accesibilidad. */
    val isXiaomi: Boolean = false,
    /** Ya hizo los ajustes de Xiaomi (no se pueden comprobar desde la app). */
    val xiaomiConfirmed: Boolean = false,
    /** Activada en Ajustes pero el servicio no corre (Android lo paró tras un fallo). */
    val serviceStuck: Boolean = false,
)

/** Primer paso pendiente; DONE si no falta nada. */
fun firstPending(s: PermState): Step = when {
    !s.welcomeSeen -> Step.WELCOME
    // Si la accesibilidad ya está activa, los ajustes restringidos ya se permitieron.
    s.needsRestricted && !s.restrictedConfirmed && !s.accessibilityOn -> Step.RESTRICTED
    !s.accessibilityOn -> Step.ACCESSIBILITY
    !s.batteryUnrestricted -> Step.BATTERY
    s.isXiaomi && !s.xiaomiConfirmed -> Step.XIAOMI
    // Opcional: se pregunta una vez y no se insiste.
    !s.notificationsAllowed && !s.notificationsAsked -> Step.NOTIFICATIONS
    else -> Step.DONE
}

/** Pasos que se enseñan en la barra de progreso. */
fun visibleSteps(s: PermState): List<Step> = Step.entries.filter {
    (it != Step.RESTRICTED || s.needsRestricted) &&
        (it != Step.XIAOMI || s.isXiaomi) &&
        (it != Step.NOTIFICATIONS || !s.notificationsAllowed || s.notificationsAsked)
}

/** Falta algo imprescindible (para el aviso de la pantalla principal). */
fun missingPermission(s: PermState): Boolean = !s.accessibilityOn || !s.batteryUnrestricted

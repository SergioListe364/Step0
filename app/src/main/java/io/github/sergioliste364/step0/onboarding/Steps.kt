package io.github.sergioliste364.step0.onboarding

/**
 * Pasos del asistente. En Android 13+ con la app instalada fuera de Google Play, primero hay que
 * permitir los "ajustes restringidos"; si no, Android no deja activar la accesibilidad.
 */
enum class Step { WELCOME, RESTRICTED, ACCESSIBILITY, BATTERY, VENDOR, NOTIFICATIONS, CLEANUP, DONE }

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
    /** Instalación nueva con Instagram: se propone dejar de seguir cuentas que solo suben reels. */
    val cleanupOffered: Boolean = false,
    /** Ya se le propuso, lo hiciera o no. */
    val cleanupAsked: Boolean = false,
    /** Marca con ajustes propios que cierran apps a la fuerza (y eso apaga la accesibilidad). */
    val vendor: Vendor? = null,
    /** Ya hizo los ajustes de su marca (no se pueden comprobar desde la app). */
    val vendorConfirmed: Boolean = false,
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
    s.vendor != null && !s.vendorConfirmed -> Step.VENDOR
    // Opcional: se pregunta una vez y no se insiste.
    !s.notificationsAllowed && !s.notificationsAsked -> Step.NOTIFICATIONS
    s.cleanupOffered && !s.cleanupAsked -> Step.CLEANUP
    else -> Step.DONE
}

/** Pasos que se enseñan en la barra de progreso. */
fun visibleSteps(s: PermState): List<Step> = Step.entries.filter {
    (it != Step.RESTRICTED || s.needsRestricted) &&
        (it != Step.VENDOR || s.vendor != null) &&
        (it != Step.NOTIFICATIONS || !s.notificationsAllowed || s.notificationsAsked) &&
        (it != Step.CLEANUP || s.cleanupOffered)
}

/** Falta algo imprescindible (para el aviso de la pantalla principal). */
fun missingPermission(s: PermState): Boolean = !s.accessibilityOn || !s.batteryUnrestricted

/**
 * Marcas que, además del ahorro de batería de Android, tienen su propio gestor que cierra apps.
 * Google Pixel (y Android sin capa) no necesita nada más que el paso de batería.
 */
enum class Vendor { XIAOMI, SAMSUNG, OPPO }

fun vendorOf(manufacturer: String): Vendor? = when (manufacturer.trim().lowercase()) {
    "xiaomi", "redmi", "poco" -> Vendor.XIAOMI
    "samsung" -> Vendor.SAMSUNG
    "oppo", "realme", "oneplus" -> Vendor.OPPO
    else -> null
}

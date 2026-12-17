package io.github.sergioliste364.step0.onboarding

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings as AndroidSettings
import io.github.sergioliste364.step0.Settings
import io.github.sergioliste364.step0.vertical.VerticalContentBlockerService

/** Comprobaciones y accesos directos a los ajustes del sistema. */
object Permissions {

    fun state(
        context: Context,
        welcomeSeen: Boolean,
        restrictedConfirmed: Boolean,
        notificationsAsked: Boolean,
        xiaomiConfirmed: Boolean,
    ) = PermState(
        welcomeSeen = welcomeSeen,
        needsRestricted = needsRestricted(context),
        restrictedConfirmed = restrictedConfirmed,
        accessibilityOn = Settings.isServiceEnabled(context),
        batteryUnrestricted = context.getSystemService(PowerManager::class.java)
            .isIgnoringBatteryOptimizations(context.packageName),
        notificationsAllowed = context.getSystemService(NotificationManager::class.java).areNotificationsEnabled(),
        notificationsAsked = notificationsAsked,
        isXiaomi = isXiaomi(),
        xiaomiConfirmed = xiaomiConfirmed,
    )

    fun isXiaomi(): Boolean = Build.MANUFACTURER.lowercase() in setOf("xiaomi", "redmi", "poco")

    /** Xiaomi: Seguridad > Permisos > Inicio automático. */
    fun openXiaomiAutostart(context: Context) {
        val ok = context.open(
            Intent().setClassName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
        )
        if (!ok) openAppDetails(context)
    }

    /** Xiaomi: ahorro de batería de Step0 (para elegir "Sin restricciones"). */
    fun openXiaomiBattery(context: Context) {
        val ok = context.open(
            Intent("miui.intent.action.HIDDEN_APPS_CONFIG_ACTIVITY")
                .setClassName("com.miui.powerkeeper", "com.miui.powerkeeper.ui.HiddenAppsConfigActivity")
                .putExtra("package_name", context.packageName)
                .putExtra("package_label", "Step0"),
        )
        if (!ok) openAppDetails(context)
    }

    private fun needsRestricted(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        val installer = runCatching {
            context.packageManager.getInstallSourceInfo(context.packageName).installingPackageName
        }.getOrNull()
        return installer != "com.android.vending"
    }

    fun openAppDetails(context: Context) = context.open(
        Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")),
    )

    /** Intenta abrir los ajustes de accesibilidad con Step0 resaltado. */
    fun openAccessibility(context: Context) {
        val component = ComponentName(context, VerticalContentBlockerService::class.java).flattenToString()
        val intent = Intent(AndroidSettings.ACTION_ACCESSIBILITY_SETTINGS)
            .putExtra(":settings:fragment_args_key", component)
            .putExtra(":settings:show_fragment_args", Bundle().apply { putString(":settings:fragment_args_key", component) })
        context.open(intent)
    }

    fun openNotificationSettings(context: Context) = context.open(
        Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(AndroidSettings.EXTRA_APP_PACKAGE, context.packageName),
    )

    fun requestBatteryUnrestricted(context: Context) {
        val ok = context.open(
            Intent(AndroidSettings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}")),
        )
        if (!ok) context.open(Intent(AndroidSettings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
    }

    /** Ajuste extra de algunas marcas que cierran apps en segundo plano; null si no hace falta. */
    fun vendorNote(): String? = when (Build.MANUFACTURER.lowercase()) {
        "samsung" -> "En Samsung, en Batería, pon Step0 en \"Sin restricciones\" y quítala de \"Apps en suspensión\"."
        "huawei", "honor" -> "En Huawei, en \"Inicio de apps\", deja Step0 en gestión manual con todo activado."
        "oppo", "realme", "oneplus", "vivo" -> "En tu móvil, activa también el \"Inicio automático\" de Step0 en los ajustes de la app."
        else -> null
    }

    private fun Context.open(intent: Intent): Boolean = runCatching {
        startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess
}

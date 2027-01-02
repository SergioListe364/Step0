package io.github.sergioliste364.step0.onboarding

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.security.advancedprotection.AdvancedProtectionManager
import android.provider.Settings as AndroidSettings
import androidx.annotation.StringRes
import io.github.sergioliste364.step0.R
import io.github.sergioliste364.step0.Settings
import io.github.sergioliste364.step0.vertical.VerticalContentBlockerService

/** Abre la política de privacidad en el navegador; si no hay ninguno, no hace nada. */
fun openPrivacyPolicy(context: Context) {
    val file = if (context.resources.configuration.locales[0].language == "es") "privacidad.md" else "privacy.md"
    val url = Uri.parse("https://github.com/SergioListe364/Step0/blob/main/docs/$file")
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

private const val INSTAGRAM = "com.instagram.android"

/** Comprobaciones y accesos directos a los ajustes del sistema. */
object Permissions {

    fun state(
        context: Context,
        welcomeSeen: Boolean,
        restrictedConfirmed: Boolean,
        notificationsAsked: Boolean,
        vendorConfirmed: Boolean,
        newInstall: Boolean,
        cleanupAsked: Boolean,
    ) = PermState(
        welcomeSeen = welcomeSeen,
        needsRestricted = needsRestricted(context),
        restrictedConfirmed = restrictedConfirmed,
        accessibilityOn = Settings.isServiceEnabled(context),
        batteryUnrestricted = context.getSystemService(PowerManager::class.java)
            .isIgnoringBatteryOptimizations(context.packageName),
        notificationsAllowed = context.getSystemService(NotificationManager::class.java).areNotificationsEnabled(),
        notificationsAsked = notificationsAsked,
        vendor = vendorOf(Build.MANUFACTURER),
        vendorConfirmed = vendorConfirmed,
        cleanupOffered = (newInstall || !welcomeSeen) && context.packageManager.getLaunchIntentForPackage(INSTAGRAM) != null,
        cleanupAsked = cleanupAsked,
    )

    fun openInstagram(context: Context) {
        context.packageManager.getLaunchIntentForPackage(INSTAGRAM)?.let { context.open(it) }
    }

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

    /** Samsung: Batería > Límites de uso en segundo plano (para "Apps que nunca se suspenden"). */
    fun openSamsungBattery(context: Context) {
        val ok = context.openFirst(
            Intent().setClassName("com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity"),
            Intent().setClassName("com.samsung.android.lool", "com.samsung.android.sm.ui.battery.BatteryActivity"),
            Intent().setClassName("com.samsung.android.sm", "com.samsung.android.sm.ui.battery.BatteryActivity"),
        )
        if (!ok) openAppDetails(context)
    }

    /** Oppo, OnePlus y realme (ColorOS): Inicio automático. */
    fun openOppoAutostart(context: Context) {
        val ok = context.openFirst(
            Intent().setClassName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
            Intent().setClassName("com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"),
            Intent().setClassName("com.oplus.safecenter", "com.oplus.safecenter.permission.startup.StartupAppListActivity"),
            Intent().setClassName("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"),
            Intent().setClassName("com.oneplus.security", "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity"),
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

    /**
     * Antes de ir a los ajustes de accesibilidad, Google Play exige un aviso con consentimiento:
     * mientras no se haya aceptado (o si Protección Avanzada impide activarla) sale [AccessibilityConsentActivity].
     */
    fun openAccessibility(context: Context) {
        val blocked = !Settings.isServiceEnabled(context) && advancedProtectionOn(context)
        if (consent(context).getBoolean(ACCEPTED, false) && !blocked) openAccessibilitySettings(context)
        else context.open(Intent(context, AccessibilityConsentActivity::class.java))
    }

    fun acceptAccessibility(context: Context) {
        consent(context).edit().putBoolean(ACCEPTED, true).apply()
        openAccessibilitySettings(context)
    }

    private fun consent(context: Context) = context.getSharedPreferences("consent", Context.MODE_PRIVATE)

    private const val ACCEPTED = "accessibility_accepted"

    /** Protección Avanzada (Android 16+). En Android 17 impide usar la accesibilidad a apps como Step0. */
    fun advancedProtectionOn(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA && runCatching {
            context.getSystemService(AdvancedProtectionManager::class.java).isAdvancedProtectionEnabled
        }.getOrDefault(false)

    /** Intenta abrir los ajustes de accesibilidad con Step0 resaltado. */
    private fun openAccessibilitySettings(context: Context) {
        val component = ComponentName(context, VerticalContentBlockerService::class.java).flattenToString()
        val intent = Intent(AndroidSettings.ACTION_ACCESSIBILITY_SETTINGS)
            .putExtra(":settings:fragment_args_key", component)
            .putExtra(":settings:show_fragment_args", Bundle().apply { putString(":settings:fragment_args_key", component) })
        context.open(intent)
    }

    fun openNotificationSettings(context: Context) = context.open(
        Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(AndroidSettings.EXTRA_APP_PACKAGE, context.packageName),
    )

    /** Abre la lista del sistema: pedirlo con un toque exige un permiso que Google Play restringe. */
    fun openBatteryList(context: Context) {
        if (!context.open(Intent(AndroidSettings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))) openAppDetails(context)
    }

    /** Ajuste extra de algunas marcas que cierran apps en segundo plano; null si no hace falta. */
    @StringRes
    fun vendorNote(): Int? = when (Build.MANUFACTURER.lowercase()) {
        "huawei", "honor" -> R.string.onb_vendor_huawei
        "vivo" -> R.string.onb_vendor_vivo
        else -> null
    }

    private fun Context.openFirst(vararg intents: Intent): Boolean = intents.any { open(it) }

    private fun Context.open(intent: Intent): Boolean = runCatching {
        startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess
}

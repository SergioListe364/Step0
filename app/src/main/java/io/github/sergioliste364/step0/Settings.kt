package io.github.sergioliste364.step0

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings.Secure
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.sergioliste364.step0.limits.DailyUsage
import io.github.sergioliste364.step0.vertical.BlockedApp
import io.github.sergioliste364.step0.vertical.VerticalContentBlockerService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

private val Context.dataStore by preferencesDataStore("settings")

private const val RULE = "rule_"
private const val USED = "used_"
private val USED_DAY = longPreferencesKey("used_day")

fun today(): Long = LocalDate.now().toEpochDay()

/** Configuración y uso, solo en el dispositivo. */
object Settings {
    private fun key(app: BlockedApp) = booleanPreferencesKey("vertical_${app.key}")

    /** Claves de las apps con el bloqueo de contenido vertical activo (por defecto, todas). */
    fun verticalBlocked(context: Context): Flow<Set<String>> =
        context.dataStore.data.map { prefs ->
            BlockedApp.entries.filter { prefs[key(it)] ?: true }.map { it.key }.toSet()
        }

    suspend fun setVerticalBlocked(context: Context, app: BlockedApp, on: Boolean) {
        context.dataStore.edit { it[key(app)] = on }
    }

    /** Paquete -> regla (0 = bloqueada, >0 = minutos al día). */
    fun rules(context: Context): Flow<Map<String, Int>> =
        context.dataStore.data.map { prefs ->
            prefs.asMap().entries
                .filter { it.key.name.startsWith(RULE) }
                .associate { it.key.name.removePrefix(RULE) to it.value as Int }
        }

    /** null = sin límite. */
    suspend fun setRule(context: Context, pkg: String, rule: Int?) {
        context.dataStore.edit {
            val k = intPreferencesKey(RULE + pkg)
            if (rule == null) it.remove(k) else it[k] = rule
        }
    }

    fun usage(context: Context): Flow<DailyUsage> =
        context.dataStore.data.map { prefs ->
            val used = prefs.asMap().entries
                .filter { it.key.name.startsWith(USED) && it.key != USED_DAY }
                .associate { it.key.name.removePrefix(USED) to it.value as Long }
            DailyUsage(prefs[USED_DAY] ?: today(), used)
        }

    suspend fun saveUsage(context: Context, usage: DailyUsage) {
        val snapshot = usage.snapshot()
        context.dataStore.edit { prefs ->
            prefs.asMap().keys.filter { it.name.startsWith(USED) }.forEach { prefs.remove(it) }
            prefs[USED_DAY] = usage.day
            snapshot.forEach { (pkg, ms) -> prefs[longPreferencesKey(USED + pkg)] = ms }
        }
    }

    /** Marcas del onboarding: "welcome_seen", "restricted_confirmed". */
    fun flag(context: Context, name: String): Flow<Boolean> =
        context.dataStore.data.map { it[booleanPreferencesKey(name)] ?: false }

    suspend fun setFlag(context: Context, name: String) {
        context.dataStore.edit { it[booleanPreferencesKey(name)] = true }
    }

    fun isServiceEnabled(context: Context): Boolean {
        val me = ComponentName(context, VerticalContentBlockerService::class.java)
        val list = Secure.getString(context.contentResolver, Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        return list.split(':').any { ComponentName.unflattenFromString(it) == me }
    }
}

data class AppInfo(val pkg: String, val label: String)

/** Apps con icono en el launcher, sin Step0, Ajustes ni el propio launcher. */
fun launchableApps(context: Context): List<AppInfo> {
    val pm = context.packageManager
    val home = pm.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
        ?.activityInfo?.packageName
    val excluded = setOf(context.packageName, "com.android.settings", home)
    return pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        .map { AppInfo(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
        .filter { it.pkg !in excluded }
        .distinctBy { it.pkg }
        .sortedBy { it.label.lowercase() }
}

fun appLabel(context: Context, pkg: String): String = runCatching {
    val pm = context.packageManager
    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
}.getOrDefault(pkg)

fun ruleText(rule: Int?): String = when (rule) {
    null -> "Sin límite"
    io.github.sergioliste364.step0.limits.BLOCKED -> "Bloqueada"
    else -> "$rule min al día"
}

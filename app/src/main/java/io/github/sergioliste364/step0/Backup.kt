package io.github.sergioliste364.step0

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import io.github.sergioliste364.step0.focus.Scope
import io.github.sergioliste364.step0.focus.decodePomodoro
import io.github.sergioliste364.step0.focus.decodeSchedule
import io.github.sergioliste364.step0.limits.decodeGroup
import io.github.sergioliste364.step0.vertical.BlockedApp
import io.github.sergioliste364.step0.vertical.ReelsMode
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

/*
 * Copia de la configuración en un archivo local. Solo entra lo que está en [rule]:
 * ni uso, ni contadores, ni historial, ni sesión en curso, ni modo estricto, ni marcas internas.
 */

const val BACKUP_MAX_BYTES = 1_000_000

private const val VERSION = 1
private val PACKAGE = Regex("[A-Za-z0-9_.]+")
private val MINUTES = 0..1440

/** Cómo tiene que ser el valor de cada clave; null si la clave no entra en la copia. */
private fun rule(key: String): ((Any) -> Boolean)? = when {
    isApp(key, "rule_") -> { v -> v is Int && v in MINUTES }
    isApp(key, "weekend_") -> { v -> v is Int && v in 1..1440 }
    isApp(key, "openmax_") -> { v -> v is Int && v in 1..50 }
    BlockedApp.entries.any { key == "vertical_${it.key}" } -> { v -> v is Boolean }
    else -> when (key) {
        "pause_apps", "focus_allowed", "focus_blocked", "focus_rest_apps" -> { v -> isSet(v) { PACKAGE.matches(it) } }
        "groups" -> { v -> isSet(v) { s -> decodeGroup(s).let { it != null && it.minutes in 1..1440 && (it.weekend ?: 1) in 1..1440 } } }
        "focus_schedules" -> { v ->
            // Una hora fuera del día haría fallar el cálculo de horarios.
            isSet(v) { s -> decodeSchedule(s).let { it != null && it.start in 0..1439 && it.end in 0..1439 } }
        }
        "daily_screen_min", "stretch_min" -> { v -> v is Int && v in MINUTES }
        "focus_minutes" -> { v -> v is Int && v in 1..1440 }
        "focus_pomodoro" -> { v ->
            v is String && decodePomodoro(v).let {
                it != null && maxOf(it.work, it.rest, it.longRest) <= 1440 && it.rounds <= 50
            }
        }
        "focus_scope" -> { v -> Scope.entries.any { it.name == v } }
        "reels_mode" -> { v -> ReelsMode.entries.any { it.name == v } }
        "focus_use_pomodoro", "focus_strict", "counter_on", "explore_blocked" -> { v -> v is Boolean }
        else -> null
    }
}

private fun isApp(key: String, prefix: String) = key.startsWith(prefix) && PACKAGE.matches(key.removePrefix(prefix))

private fun isSet(value: Any, item: (String) -> Boolean) = value is Set<*> && value.all { it is String && item(it) }

fun isBackupKey(key: String): Boolean = rule(key) != null

fun isBackupValue(key: String, value: Any): Boolean = rule(key)?.invoke(value) == true

fun encodeBackup(values: Map<String, Any>): String {
    val settings = JSONObject()
    values.filter { isBackupValue(it.key, it.value) }.toSortedMap().forEach { (key, value) ->
        val (type, json) = when (value) {
            is Int -> "int" to value
            is Boolean -> "bool" to value
            is Set<*> -> "set" to JSONArray(value.map { it as String }.sorted())
            else -> "string" to value
        }
        settings.put(key, JSONObject().put("type", type).put("value", json))
    }
    return JSONObject().put("app", "step0").put("version", VERSION).put("settings", settings).toString(2)
}

/** null si no es una copia de Step0 o está estropeada. Las claves desconocidas se ignoran. */
fun decode(text: String): Map<String, Any>? = runCatching {
    require(text.toByteArray().size <= BACKUP_MAX_BYTES)
    val root = JSONObject(text)
    require(root.get("app") == "step0" && root.get("version") == VERSION)
    val settings = root.getJSONObject("settings")
    buildMap<String, Any> {
        for (key in settings.keys()) {
            if (!isBackupKey(key)) continue
            val entry = settings.getJSONObject(key)
            val raw = entry.get("value")
            val value: Any = when (entry.get("type")) {
                "int" -> raw as Int
                "bool" -> raw as Boolean
                "string" -> raw as String
                "set" -> (raw as JSONArray).let { a -> (0 until a.length()).map { a.get(it) as String }.toSet() }
                else -> error("tipo")
            }
            require(isBackupValue(key, value))
            put(key, value)
        }
    }
}.getOrNull()

suspend fun exportBackup(context: Context): String =
    encodeBackup(context.dataStore.data.first().asMap().entries.associate { it.key.name to it.value })

/** Sustituye toda la configuración copiable de una vez; lo demás no se toca. [values] viene de [decode]. */
suspend fun importBackup(context: Context, values: Map<String, Any>) {
    context.dataStore.edit { prefs ->
        prefs.asMap().keys.filter { isBackupKey(it.name) }.forEach { prefs.remove(it) }
        values.forEach { (key, value) ->
            when (value) {
                is Int -> prefs[intPreferencesKey(key)] = value
                is Boolean -> prefs[booleanPreferencesKey(key)] = value
                is String -> prefs[stringPreferencesKey(key)] = value
                is Set<*> -> prefs[stringSetPreferencesKey(key)] = value.map { it as String }.toSet()
            }
        }
    }
}

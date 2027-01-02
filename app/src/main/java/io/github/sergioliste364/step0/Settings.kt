package io.github.sergioliste364.step0

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings.Secure
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.sergioliste364.step0.limits.DailyUsage
import io.github.sergioliste364.step0.limits.Group
import io.github.sergioliste364.step0.limits.Strict
import io.github.sergioliste364.step0.limits.decodeGroup
import io.github.sergioliste364.step0.vertical.BlockedApp
import io.github.sergioliste364.step0.vertical.ReelsMode
import io.github.sergioliste364.step0.vertical.VerticalContentBlockerService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.text.Normalizer
import java.time.LocalDate

/** Un único archivo para toda la configuración (también la de concentración). */
internal val Context.dataStore by preferencesDataStore("settings")

private const val RULE = "rule_"
private const val WEEKEND = "weekend_"
private const val USED = "used_"
private const val OPENED = "opened_"
private const val MAX_OPENS = "openmax_"
private val GROUPS = stringSetPreferencesKey("groups")
private const val STOPS = "stops_"
private val DAILY_SCREEN = intPreferencesKey("daily_screen_min")
private val REELS_MODE = stringPreferencesKey("reels_mode")
private val STRETCH = intPreferencesKey("stretch_min")
private val COUNTER = booleanPreferencesKey("counter_on")
private val EXPLORE_BLOCKED = booleanPreferencesKey("explore_blocked")
private val PAUSED = stringSetPreferencesKey("pause_apps")
private val STRICT_ON = booleanPreferencesKey("strict_on")
private val STRICT_OPENS = longPreferencesKey("strict_opens_at")
private val STRICT_EMERGENCY = longPreferencesKey("strict_emergency_at")
private val REPORT_WEEK = longPreferencesKey("report_week")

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

    /** Qué reels de Instagram se cierran (cuando su filtro está activo). */
    fun reelsMode(context: Context): Flow<ReelsMode> =
        context.dataStore.data.map { prefs ->
            ReelsMode.entries.firstOrNull { it.name == prefs[REELS_MODE] } ?: ReelsMode.ALL
        }

    suspend fun setReelsMode(context: Context, mode: ReelsMode) {
        context.dataStore.edit { it[REELS_MODE] = mode.name }
    }

    /** En una instalación nueva se empieza viendo los de quien se sigue, salvo que ya se haya elegido otra cosa. */
    suspend fun startReelsMode(context: Context) {
        context.dataStore.edit { if (REELS_MODE !in it) it[REELS_MODE] = ReelsMode.FOLLOWED.name }
    }

    /** Cambiar la cuadrícula de Explorar por el buscador (cuando el filtro de Instagram está activo). */
    fun exploreBlocked(context: Context): Flow<Boolean> =
        context.dataStore.data.map { it[EXPLORE_BLOCKED] ?: false }.distinctUntilChanged()

    suspend fun setExploreBlocked(context: Context, on: Boolean) {
        context.dataStore.edit { it[EXPLORE_BLOCKED] = on }
    }

    /** Paquete -> regla (0 = bloqueada, >0 = minutos al día). */
    fun rules(context: Context): Flow<Map<String, Int>> = ints(context, RULE)

    private fun ints(context: Context, prefix: String): Flow<Map<String, Int>> =
        context.dataStore.data.map { prefs ->
            prefs.asMap().entries
                .filter { it.key.name.startsWith(prefix) }
                .associate { it.key.name.removePrefix(prefix) to it.value as Int }
        }.distinctUntilChanged()

    /** Paquete -> minutos al día en sábado y domingo, si son otros. */
    fun weekend(context: Context): Flow<Map<String, Int>> = ints(context, WEEKEND)

    /** null = sin límite. */
    suspend fun setRule(context: Context, pkg: String, rule: Int?, weekend: Int? = null) {
        context.dataStore.edit {
            it.put(RULE + pkg, rule)
            it.put(WEEKEND + pkg, weekend)
        }
    }

    private suspend fun setInt(context: Context, name: String, value: Int?) {
        context.dataStore.edit { it.put(name, value) }
    }

    private fun MutablePreferences.put(name: String, value: Int?) {
        val k = intPreferencesKey(name)
        if (value == null) remove(k) else this[k] = value
    }

    /** Paquete -> veces que se puede abrir al día. */
    fun maxOpens(context: Context): Flow<Map<String, Int>> = ints(context, MAX_OPENS)

    /** null = sin límite. */
    suspend fun setMaxOpens(context: Context, pkg: String, max: Int?) = setInt(context, MAX_OPENS + pkg, max)

    fun groups(context: Context): Flow<List<Group>> =
        context.dataStore.data.map { it[GROUPS].orEmpty() }.distinctUntilChanged()
            .map { groups -> groups.mapNotNull(::decodeGroup).sortedBy { it.id } }

    suspend fun editGroups(context: Context, change: (List<Group>) -> List<Group>) {
        context.dataStore.edit { prefs ->
            prefs[GROUPS] = change(prefs[GROUPS].orEmpty().mapNotNull(::decodeGroup)).map { it.encode() }.toSet()
        }
    }

    /** Cada cuántos minutos seguidos en una app se avisa (0 = nunca). */
    fun stretchMinutes(context: Context): Flow<Int> = context.dataStore.data.map { it[STRETCH] ?: 0 }.distinctUntilChanged()

    suspend fun setStretchMinutes(context: Context, minutes: Int) {
        context.dataStore.edit { it[STRETCH] = minutes }
    }

    /** Enseñar el tiempo gastado encima de las apps con límite. */
    fun counter(context: Context): Flow<Boolean> = context.dataStore.data.map { it[COUNTER] ?: false }.distinctUntilChanged()

    suspend fun setCounter(context: Context, on: Boolean) {
        context.dataStore.edit { it[COUNTER] = on }
    }

    /** Apps que piden una pausa antes de abrirse. */
    fun paused(context: Context): Flow<Set<String>> =
        context.dataStore.data.map { it[PAUSED].orEmpty() }.distinctUntilChanged()

    suspend fun setPaused(context: Context, pkg: String, on: Boolean) {
        context.dataStore.edit { it[PAUSED] = it[PAUSED].orEmpty().let { apps -> if (on) apps + pkg else apps - pkg } }
    }

    fun strict(context: Context): Flow<Strict> = context.dataStore.data.map { it.strict() }.distinctUntilChanged()

    suspend fun editStrict(context: Context, change: (Strict) -> Strict) {
        context.dataStore.edit {
            val new = change(it.strict())
            it[STRICT_ON] = new.on
            it[STRICT_OPENS] = new.opensAtMs
            it[STRICT_EMERGENCY] = new.emergencyMs
        }
    }

    private fun Preferences.strict() =
        Strict(this[STRICT_ON] ?: false, this[STRICT_OPENS] ?: 0, this[STRICT_EMERGENCY] ?: 0)

    fun usage(context: Context): Flow<DailyUsage> = daily(context, USED)

    suspend fun saveUsage(context: Context, usage: DailyUsage) = saveDaily(context, USED, usage)

    /** Veces que se ha abierto hoy cada app con máximo de aperturas. */
    fun opens(context: Context): Flow<DailyUsage> = daily(context, OPENED)

    suspend fun saveOpens(context: Context, opens: DailyUsage) = saveDaily(context, OPENED, opens)

    private fun daily(context: Context, prefix: String): Flow<DailyUsage> {
        val dayKey = longPreferencesKey(prefix + "day")
        return context.dataStore.data.map { prefs ->
            val used = prefs.asMap().entries
                .filter { it.key.name.startsWith(prefix) && it.key != dayKey }
                .associate { it.key.name.removePrefix(prefix) to it.value as Long }
            DailyUsage(prefs[dayKey] ?: today(), used)
        }
    }

    private suspend fun saveDaily(context: Context, prefix: String, usage: DailyUsage) {
        val snapshot = usage.snapshot()
        context.dataStore.edit { prefs ->
            prefs.asMap().keys.filter { it.name.startsWith(prefix) }.forEach { prefs.remove(it) }
            prefs[longPreferencesKey(prefix + "day")] = usage.day
            snapshot.forEach { (pkg, n) -> prefs[longPreferencesKey(prefix + pkg)] = n }
        }
    }

    /** Paradas por día (epochDay -> número): solo un contador, nada de lo que había en pantalla. */
    fun stops(context: Context): Flow<Map<Long, Int>> =
        context.dataStore.data.map { prefs ->
            prefs.asMap().entries
                .filter { it.key.name.startsWith(STOPS) }
                .associate { it.key.name.removePrefix(STOPS).toLong() to it.value as Int }
        }

    /** Suma una parada hoy y borra las de hace más de dos semanas. */
    suspend fun addStop(context: Context) {
        val day = today()
        context.dataStore.edit { prefs ->
            prefs.asMap().keys
                .filter { it.name.startsWith(STOPS) && (it.name.removePrefix(STOPS).toLongOrNull() ?: 0) < day - 14 }
                .forEach { prefs.remove(it) }
            val k = intPreferencesKey(STOPS + day)
            prefs[k] = (prefs[k] ?: 0) + 1
        }
    }

    /** Pone el contador de un día (solo lo usan las pruebas de depuración). */
    suspend fun setStops(context: Context, day: Long, count: Int) {
        context.dataStore.edit { it[intPreferencesKey(STOPS + day)] = count }
    }

    /** Media de pantalla al día que indicó el usuario (minutos); null si no lo hizo. */
    fun dailyScreenMinutes(context: Context): Flow<Int?> =
        context.dataStore.data.map { it[DAILY_SCREEN] }

    suspend fun setDailyScreenMinutes(context: Context, minutes: Int) {
        context.dataStore.edit { it[DAILY_SCREEN] = minutes }
    }

    /** Lunes (epochDay) de la última semana con informe enviado. */
    fun lastReportWeek(context: Context): Flow<Long?> = context.dataStore.data.map { it[REPORT_WEEK] }

    suspend fun setLastReportWeek(context: Context, monday: Long) {
        context.dataStore.edit { it[REPORT_WEEK] = monday }
    }

    /** Marcas del onboarding: "welcome_seen", "restricted_confirmed", "notifications_asked". */
    /** De [names], las que ya están puestas. */
    fun flags(context: Context, names: List<String>): Flow<Set<String>> = context.dataStore.data.map { prefs ->
        names.filterTo(mutableSetOf()) { prefs[booleanPreferencesKey(it)] == true }
    }.distinctUntilChanged()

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

/** ¿Coincide con lo buscado? Sin mirar mayúsculas ni tildes: "camara" encuentra "Cámara". */
fun matches(label: String, query: String): Boolean = plain(label).contains(plain(query.trim()))

private fun plain(text: String) =
    Normalizer.normalize(text, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase()

fun isInstalled(context: Context, pkg: String): Boolean =
    runCatching { context.packageManager.getApplicationInfo(pkg, 0) }.isSuccess

fun appLabel(context: Context, pkg: String): String = runCatching {
    val pm = context.packageManager
    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
}.getOrDefault(pkg)

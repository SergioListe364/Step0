package io.github.sergioliste364.step0.focus

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.telecom.TelecomManager
import android.view.inputmethod.InputMethodManager
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import io.github.sergioliste364.step0.dataStore
import io.github.sergioliste364.step0.today
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.ZoneId

private val SCOPE = stringPreferencesKey("focus_scope")
private val ALLOWED = stringSetPreferencesKey("focus_allowed")
private val BLOCKED = stringSetPreferencesKey("focus_blocked")
private val REST_APPS = stringSetPreferencesKey("focus_rest_apps")
private val MINUTES = intPreferencesKey("focus_minutes")
private val POMODORO = stringPreferencesKey("focus_pomodoro")
private val USE_POMODORO = booleanPreferencesKey("focus_use_pomodoro")
private val STRICT = booleanPreferencesKey("focus_strict")
private val SESSION = stringPreferencesKey("focus_session")
private val SCHEDULES = stringSetPreferencesKey("focus_schedules")
private val SKIP_UNTIL = longPreferencesKey("focus_skip_until")
/** Hasta qué momento está ya sumado el tiempo de trabajo. */
private val COUNTED_UNTIL = longPreferencesKey("focus_counted_until")
private const val WORKED = "worked_"

/** Configuración de la concentración, solo en el dispositivo. */
object FocusStore {
    fun data(context: Context): Flow<FocusData> = context.dataStore.data.map { p ->
        FocusData(
            config = FocusConfig(
                scope = Scope.entries.firstOrNull { it.name == p[SCOPE] } ?: Scope.ALL_EXCEPT,
                allowed = p[ALLOWED].orEmpty(),
                blocked = p[BLOCKED].orEmpty(),
                restApps = p[REST_APPS].orEmpty(),
                minutes = p[MINUTES] ?: FocusConfig().minutes,
                pomodoro = p[POMODORO]?.let(::decodePomodoro) ?: Pomodoro(),
                usePomodoro = p[USE_POMODORO] ?: false,
                strict = p[STRICT] ?: false,
            ),
            manual = p[SESSION]?.let(::decodeSession),
            schedules = p[SCHEDULES].orEmpty().mapNotNull(::decodeSchedule).sortedWith(compareBy({ it.start }, { it.id })),
            skipUntilMs = p[SKIP_UNTIL] ?: 0,
        )
    }.distinctUntilChanged() // el uso de las apps se guarda en el mismo archivo cada poco

    suspend fun saveConfig(context: Context, c: FocusConfig) {
        context.dataStore.edit {
            it[SCOPE] = c.scope.name
            it[ALLOWED] = c.allowed
            it[BLOCKED] = c.blocked
            it[REST_APPS] = c.restApps
            it[MINUTES] = c.minutes
            it[POMODORO] = c.pomodoro.encode()
            it[USE_POMODORO] = c.usePomodoro
            it[STRICT] = c.strict
        }
    }

    suspend fun start(context: Context, session: Session) {
        context.dataStore.edit { it[SESSION] = session.encode() }
    }

    /** Termina antes de tiempo la sesión en marcha y, si coincide con un horario, también esa vez del horario. */
    suspend fun stop(context: Context, data: FocusData, nowMs: Long) {
        val zone = ZoneId.systemDefault()
        val active = data.active(nowMs, zone) ?: return
        context.dataStore.edit { p ->
            p.addWork(active, nowMs)
            p.remove(SESSION)
            data.scheduled(nowMs, zone)?.let { p[SKIP_UNTIL] = it.endMs }
        }
    }

    /** La sesión a mano ha llegado a su hora. */
    suspend fun finish(context: Context, session: Session) {
        context.dataStore.edit { p ->
            // Puede que mientras tanto se haya empezado otra.
            if (p[SESSION] != session.encode()) return@edit
            p.addWork(session, session.endMs)
            p.remove(SESSION)
        }
    }

    suspend fun addWork(context: Context, session: Session, untilMs: Long) {
        context.dataStore.edit { it.addWork(session, untilMs) }
    }

    private fun MutablePreferences.addWork(session: Session, untilMs: Long) {
        val from = maxOf(this[COUNTED_UNTIL] ?: 0, session.startMs)
        val until = minOf(untilMs, session.endMs)
        if (until <= from) return
        val day = today()
        session.workByDay(from, until, ZoneId.systemDefault()).forEach { (d, ms) ->
            val key = longPreferencesKey(WORKED + d)
            this[key] = (this[key] ?: 0) + ms
        }
        this[COUNTED_UNTIL] = until
        asMap().keys
            .filter { it.name.startsWith(WORKED) && (it.name.removePrefix(WORKED).toLongOrNull() ?: 0) < day - 14 }
            .forEach { remove(it) }
    }

    /** Tiempo concentrado por día (epochDay -> ms). */
    fun worked(context: Context): Flow<Map<Long, Long>> = context.dataStore.data.map { p ->
        p.asMap().entries
            .filter { it.key.name.startsWith(WORKED) }
            .associate { it.key.name.removePrefix(WORKED).toLong() to it.value as Long }
    }

    suspend fun saveSchedule(context: Context, schedule: Schedule) = editSchedules(context) { list ->
        list.filter { it.id != schedule.id } + schedule
    }

    suspend fun deleteSchedule(context: Context, id: Long) = editSchedules(context) { list -> list.filter { it.id != id } }

    private suspend fun editSchedules(context: Context, change: (List<Schedule>) -> List<Schedule>) {
        context.dataStore.edit { p ->
            p[SCHEDULES] = change(p[SCHEDULES].orEmpty().mapNotNull(::decodeSchedule)).map { it.encode() }.toSet()
        }
    }

    /** Lo que nunca se bloquea al concentrarse: llamar, el reloj (alarmas), los ajustes, el inicio y el teclado. */
    fun essentials(context: Context): Set<String> {
        val pm = context.packageManager
        fun handlers(intent: Intent) = pm.queryIntentActivities(intent, 0).map { it.activityInfo.packageName }
        val dialer = runCatching { context.getSystemService(TelecomManager::class.java).defaultDialerPackage }.getOrNull()
        val keyboards = runCatching {
            context.getSystemService(InputMethodManager::class.java).enabledInputMethodList.map { it.packageName }
        }.getOrDefault(emptyList())
        return buildSet {
            add(context.packageName)
            add("com.android.settings")
            dialer?.let(::add)
            addAll(keyboards)
            addAll(handlers(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)))
            addAll(handlers(Intent(AlarmClock.ACTION_SHOW_ALARMS)))
            // El selector de archivos: abierto desde Step0, bloquearlo taparía también Step0.
            addAll(handlers(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")))
        }
    }

    /** Solo se bloquean apps con icono: así el sistema (permisos, llamadas de emergencia...) queda siempre fuera. */
    fun canBlock(context: Context, pkg: String): Boolean =
        context.packageManager.getLaunchIntentForPackage(pkg) != null && pkg !in essentials(context)
}

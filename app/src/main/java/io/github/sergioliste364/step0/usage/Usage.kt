package io.github.sergioliste364.step0.usage

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import io.github.sergioliste364.step0.AppInfo
import io.github.sergioliste364.step0.launchableApps
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class UsageEvent(val pkg: String, val type: Type, val atMs: Long) {
    /** SCREEN_OFF incluye apagado de pantalla, bloqueo y apagado del móvil. */
    enum class Type { RESUMED, PAUSED, SCREEN_OFF }
}

/** Tiempo en primer plano por día y app (en ms). [events] van en orden de hora. */
fun usageByDay(events: List<UsageEvent>, fromMs: Long, toMs: Long, zone: ZoneId): Map<LocalDate, Map<String, Long>> {
    val days = mutableMapOf<LocalDate, MutableMap<String, Long>>()

    fun add(pkg: String, start: Long, end: Long) {
        var t = start.coerceAtLeast(fromMs)
        val stop = end.coerceAtMost(toMs)
        while (t < stop) {
            val day = Instant.ofEpochMilli(t).atZone(zone).toLocalDate()
            val next = minOf(stop, day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli())
            days.getOrPut(day) { mutableMapOf() }.merge(pkg, next - t, Long::plus)
            t = next
        }
    }

    var current: String? = null
    var since = 0L
    var activities = 0 // actividades de la app actual que siguen abiertas

    fun close(at: Long) {
        current?.let { add(it, since, at) }
        current = null
    }

    events.forEachIndexed { i, e ->
        when (e.type) {
            UsageEvent.Type.RESUMED -> if (e.pkg == current) {
                activities++
            } else {
                close(e.atMs)
                current = e.pkg
                since = e.atMs
                activities = 1
            }
            UsageEvent.Type.PAUSED -> if (e.pkg == current) {
                if (--activities == 0) close(e.atMs)
            } else if (i == 0) {
                add(e.pkg, fromMs, e.atMs) // ya estaba abierta al empezar
            }
            UsageEvent.Type.SCREEN_OFF -> close(e.atMs)
        }
    }
    close(toMs)
    return days
}

fun hasUsageAccess(context: Context): Boolean {
    val ops = context.getSystemService(AppOpsManager::class.java)
    val mode = if (Build.VERSION.SDK_INT >= 29) {
        ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
    } else {
        @Suppress("DEPRECATION")
        ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
    }
    return mode == AppOpsManager.MODE_ALLOWED
}

fun openUsageAccess(context: Context) {
    val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(Intent(intent).setData(Uri.parse("package:${context.packageName}"))) }
        .onFailure { runCatching { context.startActivity(intent) } }
}

/** Lee el uso de los últimos [days] días. No se guarda nada. Solo apps con icono en el launcher. */
suspend fun readUsage(context: Context, days: Int = 7): Map<LocalDate, Map<AppInfo, Long>> = withContext(Dispatchers.IO) {
    val zone = ZoneId.systemDefault()
    val now = System.currentTimeMillis()
    val from = LocalDate.now(zone).minusDays(days - 1L).atStartOfDay(zone).toInstant().toEpochMilli()
    val raw = context.getSystemService(UsageStatsManager::class.java).queryEvents(from, now)
    val events = mutableListOf<UsageEvent>()
    val event = UsageEvents.Event()
    while (raw != null && raw.getNextEvent(event)) {
        @Suppress("DEPRECATION")
        val type = when (event.eventType) {
            UsageEvents.Event.MOVE_TO_FOREGROUND -> UsageEvent.Type.RESUMED
            UsageEvents.Event.MOVE_TO_BACKGROUND -> UsageEvent.Type.PAUSED
            UsageEvents.Event.SCREEN_NON_INTERACTIVE,
            UsageEvents.Event.KEYGUARD_SHOWN,
            UsageEvents.Event.DEVICE_SHUTDOWN,
            -> UsageEvent.Type.SCREEN_OFF
            else -> continue
        }
        events += UsageEvent(event.packageName.orEmpty(), type, event.timeStamp)
    }
    // launchableApps ya excluye Step0, Ajustes y el launcher.
    val apps = launchableApps(context).associateBy { it.pkg }
    usageByDay(events, from, now, zone).mapValues { (_, byPkg) ->
        byPkg.mapNotNull { (pkg, ms) -> apps[pkg]?.let { it to ms } }.toMap()
    }
}

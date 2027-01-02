package io.github.sergioliste364.step0

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.text.format.DateFormat
import android.widget.RemoteViews
import io.github.sergioliste364.step0.focus.FocusStore
import io.github.sergioliste364.step0.focus.durationText
import io.github.sergioliste364.step0.focus.withArticle
import io.github.sergioliste364.step0.limits.ruleOn
import io.github.sergioliste364.step0.usage.hasUsageAccess
import io.github.sergioliste364.step0.usage.readUsage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.util.Date

/** Widget de inicio: estado, paradas de hoy y los límites más gastados. */
class Step0Widget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = update(context, ids)

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        update(context, intArrayOf(id))

    private fun update(context: Context, ids: IntArray) {
        val pending = goAsync()
        scope.launch {
            try {
                render(context.applicationContext, ids)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private val scope = CoroutineScope(Dispatchers.IO)

        /** Repinta los widgets puestos. Sin ninguno, no lee nada. */
        fun refresh(context: Context) {
            val app = context.applicationContext
            val ids = AppWidgetManager.getInstance(app)?.getAppWidgetIds(ComponentName(app, Step0Widget::class.java))
            if (ids == null || ids.isEmpty()) return
            scope.launch { render(app, ids) }
        }

        /** Total del móvil hoy. Leerlo recorre todo el uso del día y el widget se repinta cada 30 s: vale unos minutos. */
        private var total: Triple<Long, Long, Long>? = null

        private suspend fun totalToday(context: Context, day: Long): Long {
            val now = SystemClock.elapsedRealtime()
            total?.let { (d, at, ms) -> if (d == day && now - at < TOTAL_MS) return ms }
            return readUsage(context, days = 1).values.sumOf { it.values.sum() }.also { total = Triple(day, now, it) }
        }

        private const val TOTAL_MS = 5 * 60_000L

        private class Limit(val name: String, val usedMin: Int, val maxMin: Int)

        // Un fallo aquí no puede tirar el proceso: es el mismo del servicio de accesibilidad.
        private suspend fun render(context: Context, ids: IntArray) {
            runCatching {
                val now = System.currentTimeMillis()
                val day = today()
                val session = FocusStore.data(context).first().active(now, ZoneId.systemDefault())
                val stops = Settings.stops(context).first()[day] ?: 0
                val usage = Settings.usage(context).first()
                val weekend = Settings.weekend(context).first()
                val apps = Settings.rules(context).first()
                    .mapValues { (pkg, max) -> ruleOn(max, weekend[pkg], day) ?: max }
                    .filter { (pkg, max) -> max > 0 && isInstalled(context, pkg) }
                    .map { (pkg, max) -> Limit(appLabel(context, pkg), (usage.usedMs(pkg, day) / 60_000).toInt(), max) }
                val groups = Settings.groups(context).first()
                    .filter { g -> g.apps.any { isInstalled(context, it) } }
                    .map { Limit(it.name, (it.usedMs(usage, day) / 60_000).toInt(), it.minutesOn(day)) }
                val limits = (apps + groups).sortedByDescending { it.usedMin.toFloat() / it.maxMin }.take(3)

                val title = context.getString(
                    when {
                        session != null -> R.string.widget_focus
                        Settings.isServiceEnabled(context) -> R.string.widget_protected
                        else -> R.string.widget_stopped
                    },
                )
                val stopsText = context.resources.getQuantityString(R.plurals.widget_stops, stops, stops)
                val subtitle = if (session == null) {
                    // El total del móvil, solo si el usuario dio el permiso de uso para ver sus gráficas.
                    if (!hasUsageAccess(context)) stopsText
                    else {
                        context.getString(R.string.widget_total, durationText((totalToday(context, day) / 60_000).toInt()), stopsText)
                    }
                } else {
                    val end = withArticle(DateFormat.getTimeFormat(context).format(Date(session.endMs)))
                    context.getString(R.string.widget_until, end, stopsText)
                }
                val open = PendingIntent.getActivity(
                    context, 0, Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )

                val manager = AppWidgetManager.getInstance(context)
                ids.forEach { id ->
                    // En vertical el alto real es MAX_HEIGHT; caben las filas que caben.
                    val height = manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
                    val room = if (height == 0) 3 else ((height - 64) / 26).coerceIn(0, 3)
                    val views = RemoteViews(context.packageName, R.layout.widget)
                    views.setTextViewText(R.id.widget_title, title)
                    views.setTextViewText(R.id.widget_subtitle, subtitle)
                    views.setOnClickPendingIntent(R.id.widget_root, open)
                    views.removeAllViews(R.id.widget_limits)
                    limits.take(room).forEach {
                        val row = RemoteViews(context.packageName, R.layout.widget_row)
                        row.setTextViewText(R.id.widget_row_name, it.name)
                        row.setTextViewText(R.id.widget_row_time, context.getString(R.string.widget_used, it.usedMin, it.maxMin))
                        row.setProgressBar(R.id.widget_row_bar, it.maxMin, minOf(it.usedMin, it.maxMin), false)
                        views.addView(R.id.widget_limits, row)
                    }
                    manager.updateAppWidget(id, views)
                }
            }
        }
    }
}

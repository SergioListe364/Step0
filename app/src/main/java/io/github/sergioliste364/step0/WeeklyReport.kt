package io.github.sergioliste364.step0

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import io.github.sergioliste364.step0.life.weekReport
import io.github.sergioliste364.step0.life.weeklyMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/**
 * Notificación de cada lunes con el tiempo recuperado la semana anterior.
 * Alarma no exacta (no pide permisos de alarma); el servicio la vuelve a programar al arrancar.
 */
object WeeklyReport {
    private const val CHANNEL = "weekly_report"
    private val AT = LocalTime.of(10, 0)

    fun schedule(context: Context) {
        val now = LocalDateTime.now()
        var next = now.toLocalDate().with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY)).atTime(AT)
        if (!next.isAfter(now)) next = next.plusWeeks(1)
        val at = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val alarms = context.getSystemService(AlarmManager::class.java)
        runCatching { alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending(context)) }
    }

    private fun pending(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context, 0, Intent(context, WeeklyReportReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** Enseña el informe de la semana pasada, una sola vez por semana. */
    suspend fun show(context: Context) {
        val monday = LocalDate.now().with(DayOfWeek.MONDAY).toEpochDay()
        if (Settings.lastReportWeek(context).first() == monday) return
        val manager = context.getSystemService(NotificationManager::class.java)
        if (!manager.areNotificationsEnabled()) return

        val stops = Settings.stops(context).first()
        // Recién instalada: aún no hay una semana que contar.
        if (stops.keys.none { it < monday }) {
            Settings.setLastReportWeek(context, monday)
            return
        }
        val report = weekReport(stops, monday - 1)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, context.getString(R.string.life_channel), NotificationManager.IMPORTANCE_DEFAULT),
            )
        }
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val (message, args) = weeklyMessage(report)
        val text = context.getString(message, *args.toTypedArray())
        @Suppress("DEPRECATION")
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            android.app.Notification.Builder(context, CHANNEL)
        } else {
            android.app.Notification.Builder(context)
        }
        val notification = builder
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.life_notification_title))
            .setContentText(text)
            .setStyle(android.app.Notification.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        manager.notify(1, notification)
        Settings.setLastReportWeek(context, monday)
    }
}

class WeeklyReportReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val result = goAsync()
        val app = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                WeeklyReport.show(app)
            } catch (_: Exception) {
            } finally {
                WeeklyReport.schedule(app)
                result.finish()
            }
        }
    }
}

package io.github.sergioliste364.step0.focus

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import io.github.sergioliste364.step0.MainActivity
import io.github.sergioliste364.step0.R

/** Aviso fijo con la cuenta atrás de la fase. Suena al cambiar de fase, para no tener que mirar el móvil. */
object FocusNotification {
    private const val CHANNEL = "focus"
    private const val ID = 2

    fun show(context: Context, session: Session, phase: Phase) {
        val title = when {
            phase.kind == PhaseKind.REST -> "Descanso"
            session.pomodoro != null -> "Concentración, ronda ${phase.round}"
            else -> "Concentración"
        }
        val text = when {
            phase.kind == PhaseKind.REST -> "Levántate y descansa la vista."
            phase.endMs == session.endMs -> "Es el último tramo."
            else -> "Después, un descanso."
        }
        post(context, title, text) {
            setOngoing(true)
            setWhen(phase.endMs)
            setShowWhen(true)
            setUsesChronometer(true)
            setChronometerCountDown(true)
        }
    }

    /** [completed]: la sesión ha llegado a su hora. Si se ha cortado antes, el aviso solo desaparece. */
    fun end(context: Context, completed: Boolean) {
        if (completed) post(context, "Sesión terminada", "Buen trabajo. Ya puedes usar el móvil.") { setAutoCancel(true) }
        else context.getSystemService(NotificationManager::class.java).cancel(ID)
    }

    private fun post(context: Context, title: String, text: String, extra: Notification.Builder.() -> Unit) {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (!manager.areNotificationsEnabled()) return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Concentración", NotificationManager.IMPORTANCE_DEFAULT),
        )
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
        manager.notify(ID, builder.apply(extra).build())
    }
}

package io.github.sergioliste364.step0

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.text.format.DateFormat
import io.github.sergioliste364.step0.focus.FocusData
import io.github.sergioliste364.step0.focus.FocusStore
import io.github.sergioliste364.step0.focus.Scope
import io.github.sergioliste364.step0.focus.Session
import io.github.sergioliste364.step0.focus.withArticle
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.util.Date

/** Botón de ajustes rápidos para empezar y terminar una sesión de concentración. */
class FocusTile : TileService() {
    // No se cancela: guardar tiene que acabar aunque se cierre el panel.
    private val scope = MainScope()

    override fun onStartListening() {
        scope.launch { show(active(read())) }
    }

    override fun onClick() {
        scope.launch {
            val data = read()
            val session = active(data)
            val nothing = data.config.scope == Scope.ONLY && data.config.blocked.isEmpty()
            when {
                session == null && Settings.isServiceEnabled(this@FocusTile) && !nothing -> {
                    val new = data.config.newSession(System.currentTimeMillis())
                    FocusStore.start(this@FocusTile, new)
                    changed(new)
                }
                session == null || session.strict -> unlocked(::openApp)
                else -> unlocked {
                    scope.launch {
                        // Se vuelve a leer: desbloquear puede haber tardado.
                        FocusStore.stop(this@FocusTile, read(), System.currentTimeMillis())
                        changed(active(read()))
                    }
                }
            }
        }
    }

    private suspend fun read() = FocusStore.data(this).first()

    private fun active(data: FocusData) = data.active(System.currentTimeMillis(), ZoneId.systemDefault())

    private fun unlocked(action: () -> Unit) = if (isLocked) unlockAndRun(action) else action()

    private fun changed(session: Session?) {
        show(session)
        Step0Widget.refresh(this)
    }

    private fun show(session: Session?) {
        val tile = qsTile ?: return
        tile.state = if (session != null) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = session?.let {
                val end = withArticle(DateFormat.getTimeFormat(this).format(Date(it.endMs)))
                getString(R.string.tile_until, end)
            }
        }
        tile.updateTile()
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    @Suppress("DEPRECATION")
    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE))
        } else {
            startActivityAndCollapse(intent)
        }
    }
}

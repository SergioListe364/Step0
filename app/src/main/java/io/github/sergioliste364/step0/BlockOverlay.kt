package io.github.sergioliste364.step0

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.media.AudioManager
import android.os.Build
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

/**
 * La pantalla de bloqueo la dibuja el propio servicio de accesibilidad, encima de todo.
 * No abre ninguna actividad: así no depende de que el sistema deje abrir pantallas desde
 * segundo plano (Xiaomi/HyperOS lo bloquea sin avisar) y no deja nada en recientes.
 */
class BlockOverlay(private val service: AccessibilityService) {
    private val windows = service.getSystemService(WindowManager::class.java)
    private var root: FrameLayout? = null
    private var owner: OverlayOwner? = null

    val isShowing get() = root != null

    private var shownFor: Pair<String, BlockKind>? = null

    private var onClose: (() -> Unit)? = null

    /** [note] explica hasta cuándo dura el bloqueo. [onOpen] se llama al elegir abrir la app en una pausa. [onClose] se llama al cerrarla con el botón o con "atrás". */
    fun show(
        pkg: String,
        kind: BlockKind,
        usedMs: Long = 0,
        note: String? = null,
        onOpen: () -> Unit = {},
        onClose: (() -> Unit)? = null,
    ) {
        // Ya está en pantalla por lo mismo: no la vuelvas a crear (evita parpadeos).
        if (isShowing && shownFor == pkg to kind) {
            root?.requestFocus()
            return
        }
        hide()
        shownFor = pkg to kind
        this.onClose = onClose
        val label = appLabel(service, pkg)
        val owner = OverlayOwner().also { it.start() }
        val compose = ComposeView(service).apply {
            setContent { Step0Theme { BlockScreen(pkg, label, kind, usedMs, note, onOpen = { hide(); runCatching(onOpen) }, onLeave = ::close) } }
        }
        val frame = object : FrameLayout(service) {
            // "Atrás" cierra la pantalla, igual que el botón.
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                    if (event.action == KeyEvent.ACTION_UP) close()
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
        }
        frame.setViewTreeLifecycleOwner(owner)
        frame.setViewTreeSavedStateRegistryOwner(owner)
        frame.addView(compose)
        // Que reciba las teclas (para "atrás") aunque el inicio acabe de abrirse debajo.
        frame.isFocusable = true
        frame.isFocusableInTouchMode = true

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            title = WINDOW_TITLE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        runCatching {
            windows.addView(frame, params)
            root = frame
            this.owner = owner
            frame.post { frame.requestFocus() }
            frame.postDelayed({ frame.requestFocus() }, 400)
            closeOnCall(frame)
        }.onFailure { owner.stop() }
    }

    /** Si entra una llamada, la pantalla se quita: taparía el aviso para contestar. */
    private fun closeOnCall(frame: View) {
        if (root !== frame) return
        if (service.getSystemService(AudioManager::class.java).mode == AudioManager.MODE_RINGTONE) close()
        else frame.postDelayed({ closeOnCall(frame) }, 500)
    }

    private fun close() {
        val callback = onClose
        hide()
        runCatching { callback?.invoke() }
    }

    fun hide() {
        val r = root ?: return
        root = null
        shownFor = null
        onClose = null
        runCatching { windows.removeView(r) }
        owner?.stop()
        owner = null
    }

    companion object {
        /** Nombre de la ventana (lo busca la prueba del emulador). */
        const val WINDOW_TITLE = "Step0Block"
    }
}

/** Ciclo de vida mínimo para poder usar Compose en una ventana que no es de una actividad. */
private class OverlayOwner : SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val controller = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry get() = controller.savedStateRegistry

    fun start() {
        controller.performAttach()
        controller.performRestore(null)
        registry.currentState = Lifecycle.State.RESUMED
    }

    fun stop() {
        registry.currentState = Lifecycle.State.DESTROYED
    }
}


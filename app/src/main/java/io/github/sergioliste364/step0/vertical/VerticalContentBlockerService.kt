package io.github.sergioliste364.step0.vertical

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import io.github.sergioliste364.step0.BlockKind
import io.github.sergioliste364.step0.BlockOverlay
import io.github.sergioliste364.step0.WeeklyReport
import io.github.sergioliste364.step0.Settings
import io.github.sergioliste364.step0.appLabel
import io.github.sergioliste364.step0.limits.DailyUsage
import io.github.sergioliste364.step0.limits.Verdict
import io.github.sergioliste364.step0.limits.shouldWarn
import io.github.sergioliste364.step0.limits.verdict
import io.github.sergioliste364.step0.today
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Único servicio de Step0:
 * - Saca al usuario de Reels, Shorts, TikTok y Facebook Reels y le enseña "Enfócate".
 * - Bloquea apps y cuenta su tiempo de uso diario.
 * No guarda ni envía nada de lo que ve en pantalla; solo el tiempo de uso por app, en el móvil.
 */
class VerticalContentBlockerService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main + CoroutineExceptionHandler { _, _ -> })
    private val handler = Handler(Looper.getMainLooper())

    @Volatile private var verticalOn: Set<String> = emptySet()
    @Volatile private var reelsMode = ReelsMode.ALL
    /** Solo se toca desde [detectThread]. */
    private val reelsGuard = InstagramReelsGuard()
    private var rules: Map<String, Int> = emptyMap()
    private var usage = DailyUsage(today())
    private var lastBackMs = 0L

    /** App con regla que está en primer plano, y cuándo se contó por última vez. */
    private var current: String? = null
    private var lastTick = 0L
    private var lastSave = 0L
    private val warned = mutableSetOf<String>()

    /** Hilo aparte para leer la pantalla: si una app tiene mucha interfaz, no bloquea el servicio. */
    private val detectThread = HandlerThread("step0-detect").apply { start() }
    private val detectHandler = Handler(detectThread.looper)
    private val detecting = AtomicBoolean(false)
    @Volatile private var lastFocusMs = 0L
    private val overlay by lazy { BlockOverlay(this) }
    private var lastClosedPkg: String? = null
    private var lastClosedAt = 0L

    override fun onServiceConnected() {
        running = true
        WeeklyReport.schedule(this)
        // Si el móvil estaba apagado el lunes, el informe sale ahora.
        if (LocalDate.now().dayOfWeek != DayOfWeek.MONDAY || LocalTime.now().hour >= 10) {
            scope.launch { WeeklyReport.show(this@VerticalContentBlockerService) }
        }
        scope.launch {
            usage = Settings.usage(this@VerticalContentBlockerService).first()
            Settings.verticalBlocked(this@VerticalContentBlockerService).collect { verticalOn = it }
        }
        scope.launch {
            Settings.reelsMode(this@VerticalContentBlockerService).collect { reelsMode = it }
        }
        scope.launch {
            Settings.rules(this@VerticalContentBlockerService).collect {
                rules = it
                listenTo(detectors.keys + it.keys)
            }
        }
    }

    /** Solo recibimos eventos de las apps que importan. */
    private fun listenTo(packages: Set<String>) {
        serviceInfo = serviceInfo.apply { packageNames = packages.toTypedArray() }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        // Un fallo aquí haría que Android pare el servicio para siempre: nunca dejamos que escape.
        try {
            val pkg = event.packageName?.toString() ?: return
            // Cualquier evento de una app con regla cuenta como "en uso": así se vuelve a contar
            // tras bajar la cortina de notificaciones, que no genera un cambio de ventana.
            if (pkg != current && pkg in rules &&
                (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
                    rootInActiveWindow?.packageName?.toString() == pkg)
            ) {
                onForeground(pkg)
            }
            if (event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED && pkg == INSTAGRAM) onInstagramScroll(event)
            val app = detectors[pkg]
            if (app != null && app.first in verticalOn && detecting.compareAndSet(false, true)) {
                detectHandler.post {
                    try {
                        blockVertical(pkg)
                    } catch (_: Exception) {
                    } finally {
                        detecting.set(false)
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    // --- Bloqueo y temporizador de apps ---

    private fun onForeground(pkg: String) {
        if (pkg == current) return
        stopCounting()
        if (pkg !in rules) return
        current = pkg
        lastTick = SystemClock.elapsedRealtime()
        if (enforce(pkg)) handler.postDelayed(tick, TICK_MS)
    }

    private val tick = object : Runnable {
        override fun run() = try { step() } catch (_: Exception) { Unit }

        private fun step() {
            val pkg = current ?: return
            val now = SystemClock.elapsedRealtime()
            val interactive = getSystemService(PowerManager::class.java).isInteractive
            if (interactive && rootInActiveWindow?.packageName?.toString() != pkg) {
                stopCounting()
                return
            }
            if (interactive) usage.add(pkg, now - lastTick, today())
            lastTick = now
            if (now - lastSave > SAVE_MS) save()
            if (enforce(pkg)) handler.postDelayed(this, TICK_MS)
        }
    }

    /** Devuelve false si la app ha quedado bloqueada. */
    private fun enforce(pkg: String): Boolean {
        val rule = rules[pkg]
        val used = usage.usedMs(pkg, today())
        val v = verdict(rule, used)
        if (v == Verdict.ALLOWED) {
            val warnKey = "${usage.day}:$pkg"
            if (shouldWarn(rule, used) && warned.add(warnKey)) {
                Toast.makeText(this, "Queda 1 minuto de ${appLabel(this, pkg)} por hoy", Toast.LENGTH_LONG).show()
            }
            return true
        }
        stopCounting()
        countStop()
        // Primero al inicio (siempre funciona), y encima la pantalla de Step0.
        goHome()
        // Recién cerrada la pantalla, a la app aún le pueden llegar eventos mientras se va al inicio:
        // basta con volver al inicio, sin abrirla otra vez encima del escritorio.
        if (pkg == lastClosedPkg && SystemClock.uptimeMillis() - lastClosedAt < REOPEN_GAP_MS) return false
        // Al cerrarla, otra vez al inicio: si la app aún se estaba abriendo, no queda debajo.
        overlay.show(pkg, if (v == Verdict.LIMIT_REACHED) BlockKind.LIMIT else BlockKind.BLOCKED, used) {
            lastClosedPkg = pkg
            lastClosedAt = SystemClock.uptimeMillis()
            goHome()
        }
        return false
    }

    /**
     * Al inicio. Se repite pasado un momento: si la app bloqueada aún estaba con la animación
     * de apertura, el primer "inicio" a veces no llega a sacarla.
     */
    private fun goHome() {
        performGlobalAction(GLOBAL_ACTION_HOME)
        handler.postDelayed({ performGlobalAction(GLOBAL_ACTION_HOME) }, 600)
    }

    private fun stopCounting() {
        if (current == null) return
        handler.removeCallbacks(tick)
        current = null
        save()
    }

    private fun save() {
        lastSave = SystemClock.elapsedRealtime()
        val snapshot = DailyUsage(usage.day, usage.snapshot())
        scope.launch { Settings.saveUsage(this@VerticalContentBlockerService, snapshot) }
    }

    // --- Contenido vertical ---

    private fun blockVertical(pkg: String) {
        val (key, detector) = detectors[pkg] ?: return
        if (key !in verticalOn) return
        val root = rootInActiveWindow ?: return
        if (root.packageName?.toString() != pkg) return
        val screen = NodeAdapter(root, Rect().also(root::getBoundsInScreen))
        val instagram = if (pkg == INSTAGRAM) instagramScreen(screen) else null
        val close = if (instagram != null) reelsGuard.shouldClose(instagram, reelsMode, SystemClock.uptimeMillis())
        else detector.isVertical(screen)
        if (!close) return

        val now = System.currentTimeMillis()
        when (chooseAction(now, lastBackMs)) {
            Exit.BACK -> {
                // En la pestaña Reels, "atrás" puede cerrar Instagram: mejor pasar a la de inicio.
                if (instagram != InstagramScreen.REELS_TAB || !openFeedTab(root)) performGlobalAction(GLOBAL_ACTION_BACK)
                lastBackMs = now
                showFocus(pkg)
            }
            Exit.HOME -> { performGlobalAction(GLOBAL_ACTION_HOME); lastBackMs = 0L; showFocus(pkg) }
            Exit.WAIT -> Unit
        }
    }

    private fun openFeedTab(root: AccessibilityNodeInfo): Boolean =
        root.findAccessibilityNodeInfosByViewId(FEED_TAB_ID)
            .any { it.isVisibleToUser && it.performAction(AccessibilityNodeInfo.ACTION_CLICK) }

    /** Deslizar dentro del visor de reels. El que se desplaza puede ser el visor o la lista que lleva dentro. */
    private fun onInstagramScroll(event: AccessibilityEvent) {
        val source = event.source ?: return
        val index = event.fromIndex
        detectHandler.post {
            runCatching {
                if (source.viewIdResourceName == REELS_PAGER_ID || source.parent?.viewIdResourceName == REELS_PAGER_ID) {
                    reelsGuard.onPagerScrolled(index, SystemClock.uptimeMillis())
                }
            }
        }
    }

    private var lastStopMs = 0L

    /** Para el informe semanal. Una parada cada pocos segundos como mucho, para no contar dos veces. */
    private fun countStop() {
        handler.post {
            val now = SystemClock.elapsedRealtime()
            if (now - lastStopMs < FOCUS_GAP_MS) return@post
            lastStopMs = now
            scope.launch { Settings.addStop(this@VerticalContentBlockerService) }
        }
    }

    /** Tras salir del vídeo, una pantalla breve de "Enfócate" en vez de sacarte sin más. */
    private fun showFocus(pkg: String) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastFocusMs < FOCUS_GAP_MS) return
        lastFocusMs = now
        countStop()
        // Con un pequeño margen, para que el "atrás" llegue a la app y no a esta pantalla.
        handler.postDelayed({
            runCatching { overlay.show(pkg, BlockKind.VERTICAL) }
        }, 350)
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        running = false
        runCatching { overlay.hide() }
        runCatching { stopCounting() }
        scope.cancel()
        detectThread.quitSafely()
        super.onDestroy()
    }

    companion object {
        /** El servicio está conectado y funcionando (para avisar si Android lo ha parado). */
        @Volatile var running = false
            private set

        private const val TICK_MS = 1_000L
        private const val SAVE_MS = 30_000L
        private const val FOCUS_GAP_MS = 3_000L
        private const val REOPEN_GAP_MS = 1_500L
        private const val INSTAGRAM = "com.instagram.android"
    }
}

/** Adapta AccessibilityNodeInfo a ScreenNode; los hijos se leen solo si hacen falta. */
private class NodeAdapter(private val node: AccessibilityNodeInfo, private val screen: Rect) : ScreenNode {
    private val bounds by lazy { Rect().also(node::getBoundsInScreen) }
    override val viewId get() = node.viewIdResourceName
    override val className get() = node.className?.toString()
    override val contentDescription get() = node.contentDescription?.toString()
    override val isSelected get() = node.isSelected
    override val isScrollable get() = node.isScrollable
    override val isLongClickable get() = node.isLongClickable
    override val widthFraction get() = bounds.width().toFloat() / screen.width().coerceAtLeast(1)
    override val heightFraction get() = bounds.height().toFloat() / screen.height().coerceAtLeast(1)
    override val children get() = (0 until node.childCount).asSequence()
        .mapNotNull { node.getChild(it) }
        .filter { it.isVisibleToUser }
        .map { NodeAdapter(it, screen) }

    override fun visibleByViewId(fullId: String) =
        node.findAccessibilityNodeInfosByViewId(fullId).asSequence()
            .filter { it.isVisibleToUser }
            .map { NodeAdapter(it, screen) }
}

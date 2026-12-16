package io.github.sergioliste364.step0.vertical

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import io.github.sergioliste364.step0.BlockActivity
import io.github.sergioliste364.step0.Settings
import io.github.sergioliste364.step0.appLabel
import io.github.sergioliste364.step0.limits.DailyUsage
import io.github.sergioliste364.step0.limits.Verdict
import io.github.sergioliste364.step0.limits.shouldWarn
import io.github.sergioliste364.step0.limits.verdict
import io.github.sergioliste364.step0.today
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Único servicio de Step0:
 * - Saca al usuario de Reels, Shorts, TikTok y Facebook Reels.
 * - Bloquea apps y cuenta su tiempo de uso diario.
 * No guarda ni envía nada de lo que ve en pantalla; solo el tiempo de uso por app, en el móvil.
 */
class VerticalContentBlockerService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val handler = Handler(Looper.getMainLooper())

    @Volatile private var verticalOn: Set<String> = emptySet()
    private var rules: Map<String, Int> = emptyMap()
    private var usage = DailyUsage(today())
    private var lastBackMs = 0L

    /** App con regla que está en primer plano, y cuándo se contó por última vez. */
    private var current: String? = null
    private var lastTick = 0L
    private var lastSave = 0L
    private val warned = mutableSetOf<String>()

    override fun onServiceConnected() {
        scope.launch {
            usage = Settings.usage(this@VerticalContentBlockerService).first()
            Settings.verticalBlocked(this@VerticalContentBlockerService).collect { verticalOn = it }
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
        val pkg = event.packageName?.toString() ?: return
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) onForeground(pkg)
        blockVertical(pkg)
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
        override fun run() {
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
        startActivity(
            Intent(this, BlockActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .putExtra(BlockActivity.EXTRA_PKG, pkg)
                .putExtra(BlockActivity.EXTRA_LIMIT_REACHED, v == Verdict.LIMIT_REACHED)
                .putExtra(BlockActivity.EXTRA_USED_MS, used),
        )
        return false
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
        if (!detector.isVertical(NodeAdapter(root, Rect().also(root::getBoundsInScreen)))) return

        val now = System.currentTimeMillis()
        when (chooseAction(now, lastBackMs)) {
            Exit.BACK -> { performGlobalAction(GLOBAL_ACTION_BACK); lastBackMs = now }
            Exit.HOME -> { performGlobalAction(GLOBAL_ACTION_HOME); lastBackMs = 0L }
            Exit.WAIT -> Unit
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        stopCounting()
        scope.cancel()
        super.onDestroy()
    }

    private companion object {
        const val TICK_MS = 1_000L
        const val SAVE_MS = 30_000L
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

    override fun hasVisibleViewId(fullId: String) =
        node.findAccessibilityNodeInfosByViewId(fullId).any { it.isVisibleToUser }
}

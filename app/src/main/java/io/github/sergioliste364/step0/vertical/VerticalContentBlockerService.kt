package io.github.sergioliste364.step0.vertical

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import io.github.sergioliste364.step0.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Saca al usuario de Reels, Shorts, TikTok y Facebook Reels.
 * No guarda ni envía nada de lo que ve: solo decide si pulsar "atrás".
 * La frecuencia de eventos la limita notificationTimeout en accessibility_config.xml.
 */
class VerticalContentBlockerService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    @Volatile private var enabled: Set<String> = emptySet()
    private var lastBackMs = 0L

    override fun onServiceConnected() {
        scope.launch { Settings.verticalBlocked(this@VerticalContentBlockerService).collect { enabled = it } }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val (key, detector) = detectors[event.packageName?.toString()] ?: return
        if (key !in enabled) return
        val root = rootInActiveWindow ?: return
        if (root.packageName?.toString() != event.packageName?.toString()) return
        if (!detector.isVertical(NodeAdapter(root, screenBounds(root)))) return

        val now = System.currentTimeMillis()
        when (chooseAction(now, lastBackMs)) {
            Exit.BACK -> { performGlobalAction(GLOBAL_ACTION_BACK); lastBackMs = now }
            Exit.HOME -> { performGlobalAction(GLOBAL_ACTION_HOME); lastBackMs = 0L }
            Exit.WAIT -> Unit
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun screenBounds(root: AccessibilityNodeInfo) = Rect().also(root::getBoundsInScreen)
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

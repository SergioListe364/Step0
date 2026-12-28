package io.github.sergioliste364.step0.vertical

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Para arreglar un detector cuando una app cambia por dentro. Solo si el usuario lo empieza, y durante
 * dos minutos, apunta cómo está hecha la última pantalla. Vive en memoria: no se guarda ni se envía.
 */
object Diagnosis {
    private const val WINDOW_MS = 2 * 60_000L
    private const val GAP_MS = 1_000L

    var report by mutableStateOf<String?>(null)
        private set
    @Volatile private var untilMs = 0L
    @Volatile private var lastMs = 0L

    fun start() {
        report = null
        lastMs = 0
        untilMs = SystemClock.elapsedRealtime() + WINDOW_MS
    }

    fun clear() {
        untilMs = 0
        report = null
    }

    /** [closed]: Step0 va a cerrar esta pantalla. Es la que interesa, así que ahí se para. */
    fun capture(screen: ScreenNode, closed: Boolean, app: () -> String) {
        val now = SystemClock.elapsedRealtime()
        if (now >= untilMs || !closed && now - lastMs < GAP_MS) return
        lastMs = now
        val text = "${app()}\n${if (closed) "Cerrada por Step0" else "No cerrada"}\n${describe(screen)}"
        // Puede que se haya borrado mientras se leía la pantalla.
        if (untilMs == 0L) return
        report = text
        if (closed) untilMs = 0
    }
}

/** Nombres internos, tipos y tamaños. Nunca textos ni descripciones: ahí está lo que lee o escribe el usuario. */
fun describe(root: ScreenNode, maxNodes: Int = 400): String {
    val lines = mutableListOf<String>()
    fun add(node: ScreenNode, depth: Int) {
        if (lines.size >= maxNodes || depth > 40) return
        lines += buildString {
            append(" ".repeat(depth))
            append(node.className?.substringAfterLast('.') ?: "?")
            node.viewId?.takeIf { ":id/" in it }?.let { append(" #").append(it.substringAfter(":id/")) }
            append(" ${(node.widthFraction * 100).toInt()}x${(node.heightFraction * 100).toInt()}")
            if (node.isSelected) append(" sel")
            if (node.isScrollable) append(" scroll")
            if (node.isLongClickable) append(" long")
        }
        // Dentro de una web los nombres los pone la página, no la app: podrían llevar datos.
        if (node.className?.endsWith("WebView") == true) return
        node.children.forEach { add(it, depth + 1) }
    }
    add(root, 0)
    return lines.joinToString("\n")
}

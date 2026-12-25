package io.github.sergioliste364.step0

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.os.Build
import android.view.View
import android.view.WindowManager
import io.github.sergioliste364.step0.vertical.Box

/**
 * Tapa en negro los reels del inicio de Instagram. Es una sola ventana transparente que deja
 * pasar los toques: se puede seguir deslizando por encima.
 */
class FeedCover(private val service: AccessibilityService) {
    private val windows = service.getSystemService(WindowManager::class.java)
    private var view: CoverView? = null

    fun show(boxes: List<Box>) {
        if (boxes.isEmpty()) return hide()
        val v = view ?: CoverView(service).also { new ->
            if (runCatching { windows.addView(new, params()) }.isFailure) return
            view = new
        }
        v.boxes = boxes
    }

    fun hide() {
        val v = view ?: return
        view = null
        runCatching { windows.removeView(v) }
    }

    private fun params() = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT,
    ).apply {
        title = WINDOW_TITLE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

    companion object {
        /** Nombre de la ventana (lo busca la prueba del emulador). */
        const val WINDOW_TITLE = "Step0Cover"
    }
}

private class CoverView(context: Context) : View(context) {
    var boxes: List<Box> = emptyList()
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    private val black = Paint().apply { color = Color.BLACK }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.GRAY
        textAlign = Paint.Align.CENTER
        textSize = 14 * resources.displayMetrics.scaledDensity
        typeface = resources.getFont(R.font.manrope_semibold)
    }
    private val origin = IntArray(2)

    override fun onDraw(canvas: Canvas) {
        getLocationOnScreen(origin)
        boxes.forEach { b ->
            val left = (b.left - origin[0]).toFloat()
            val top = (b.top - origin[1]).toFloat()
            val right = (b.right - origin[0]).toFloat()
            val bottom = (b.bottom - origin[1]).toFloat()
            canvas.drawRect(left, top, right, bottom, black)
            if (bottom - top > text.textSize * 3) canvas.drawText("Reel oculto", (left + right) / 2, (top + bottom) / 2, text)
        }
    }
}

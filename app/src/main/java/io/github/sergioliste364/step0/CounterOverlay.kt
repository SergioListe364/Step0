package io.github.sergioliste364.step0

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.TextView

/** El tiempo gastado, en pequeño y arriba, encima de la app. Los toques pasan a la app. */
class CounterOverlay(private val service: AccessibilityService) {
    private val windows = service.getSystemService(WindowManager::class.java)
    private var view: TextView? = null

    fun show(text: String) {
        view?.let {
            if (it.text != text) it.text = text
            return
        }
        val density = service.resources.displayMetrics.density
        val pill = TextView(service).apply {
            this.text = text
            textSize = 12f
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(0xB3000000.toInt())
                cornerRadius = 100 * density
            }
            setPadding((10 * density).toInt(), (4 * density).toInt(), (10 * density).toInt(), (4 * density).toInt())
            // Cambia cada minuto: un lector de pantalla no tiene que tropezarse con él.
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            // Debajo de la barra de estado: en muchos móviles la cámara está justo en ese hueco.
            // A mano, porque Android no aplica sus márgenes a una ventana que va por encima de la barra.
            y = statusBarHeight() + (4 * density).toInt()
            title = "Step0Counter"
        }
        runCatching {
            windows.addView(pill, params)
            view = pill
        }
    }

    @SuppressLint("InternalInsetResource", "DiscouragedApi")
    private fun statusBarHeight(): Int {
        val id = service.resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) service.resources.getDimensionPixelSize(id) else 0
    }

    fun hide() {
        val v = view ?: return
        view = null
        runCatching { windows.removeView(v) }
    }
}

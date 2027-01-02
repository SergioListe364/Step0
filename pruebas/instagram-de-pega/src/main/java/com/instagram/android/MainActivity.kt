package com.instagram.android

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.AbsListView
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView

/**
 * Imita la estructura de Instagram que mira Step0. La pantalla se elige desde adb:
 * am start -n com.instagram.android/.MainActivity --es pantalla inicio|chat|visor|ajeno|pestana|explorar|buscador
 */
class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        show(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        show(intent)
    }

    private var screen = ""

    /** "Atrás" vuelve al inicio, y desde el buscador a Explorar, como en Instagram. */
    @Deprecated("Basta para la prueba")
    override fun onBackPressed() = show(Intent().putExtra("pantalla", if (screen == "buscador") "explorar" else "inicio"))

    private fun show(intent: Intent) {
        screen = intent.getStringExtra("pantalla") ?: "inicio"
        val content = when (screen) {
            "chat" -> TextView(this).apply { id = R.id.message_composer_bar; text = "Escribe un mensaje" }
            "explorar" -> LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                addView(FrameLayout(context).apply {
                    id = R.id.explore_action_bar
                    addView(TextView(context).apply {
                        id = R.id.action_bar_search_edit_text
                        text = "Buscar"
                        textSize = 24f
                        setOnClickListener { show(Intent().putExtra("pantalla", "buscador")) }
                    })
                })
                addView(block(R.id.grid_card_layout_container, Color.GREEN, 700))
            }
            "buscador" -> EditText(this).apply { id = R.id.action_bar_search_edit_text }
            // Un reel de una cuenta que no se sigue.
            "ajeno" -> FrameLayout(this).apply {
                id = R.id.clips_viewer_view_pager
                setBackgroundColor(Color.RED)
                addView(TextView(context).apply { id = R.id.inline_follow_button; text = "Seguir"; textSize = 24f })
            }
            "visor", "pestana" -> list(R.id.clips_viewer_view_pager) {
                block(null, Color.RED, resources.displayMetrics.heightPixels)
            }.apply { setOnScrollListener(Snap) }
            // Las publicaciones alternan foto (azul) y reel (rojo), cada una con su cabecera.
            else -> list(View.NO_ID) { i ->
                LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(TextView(context).apply { text = "Publicación $i"; textSize = 24f })
                    addView(FrameLayout(context).apply {
                        id = R.id.video_container
                        addView(
                            if (i % 2 == 0) block(R.id.row_feed_photo_imageview, Color.BLUE, 700)
                            else block(R.id.video_states, Color.RED, 700),
                        )
                    })
                }
            }
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            addView(content, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
            if (screen !in listOf("visor", "ajeno", "chat", "buscador")) addView(LinearLayout(context).apply {
                addView(tab(R.id.feed_tab, "Inicio", screen == "inicio"))
                addView(tab(R.id.search_tab, "Explorar", screen == "explorar"))
                addView(tab(R.id.clips_tab, "Reels", screen == "pestana"))
            })
        })
    }

    private fun tab(tabId: Int, label: String, on: Boolean) = TextView(this).apply {
        id = tabId
        text = label
        isSelected = on
        setPadding(60, 40, 60, 40)
        setOnClickListener { show(Intent().putExtra("pantalla", when (tabId) {
            R.id.feed_tab -> "inicio"
            R.id.search_tab -> "explorar"
            else -> "pestana"
        })) }
    }

    private fun block(blockId: Int?, color: Int, height: Int) = FrameLayout(this).apply {
        if (blockId != null) id = blockId
        setBackgroundColor(color)
        minimumHeight = height
    }

    private fun list(listId: Int, item: (Int) -> View) = ListView(this).apply {
        id = listId
        dividerHeight = 0
        adapter = object : BaseAdapter() {
            override fun getCount() = 50
            override fun getItem(position: Int) = position
            override fun getItemId(position: Int) = position.toLong()
            override fun getView(position: Int, old: View?, parent: ViewGroup) = item(position)
        }
    }
}

/**
 * Al soltar, el visor se queda en el reel que más se ve, como el de Instagram.
 * Dos píxeles pasado, para que ListView deje de contar el anterior.
 */
private object Snap : AbsListView.OnScrollListener {
    override fun onScroll(view: AbsListView, first: Int, visible: Int, total: Int) = Unit

    override fun onScrollStateChanged(view: AbsListView, state: Int) {
        if (state != AbsListView.OnScrollListener.SCROLL_STATE_IDLE) return
        val top = view.getChildAt(0) ?: return
        if (top.top in -2..0) return
        val next = if (-top.top > top.height / 2) 1 else 0
        view.post { view.smoothScrollToPositionFromTop(view.firstVisiblePosition + next, -2, 200) }
    }
}

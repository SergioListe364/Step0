package io.github.sergioliste364.step0.vertical

import androidx.annotation.StringRes
import io.github.sergioliste364.step0.R

/** Qué reels de Instagram se cierran. Las publicaciones, historias y mensajes nunca se tocan. */
enum class ReelsMode(@StringRes val label: Int, @StringRes val explain: Int) {
    ALL(R.string.block_reels_all, R.string.block_reels_all_explain),
    FRIENDS(R.string.block_reels_friends, R.string.block_reels_friends_explain),
    FOLLOWED(R.string.block_reels_followed, R.string.block_reels_followed_explain),
    SECTION(R.string.block_reels_section, R.string.block_reels_section_explain),
}

/** Pantalla de Instagram, lo justo para saber desde dónde se abre un reel. */
enum class InstagramScreen { REELS_TAB, VIEWER, MESSAGES, EXPLORE, OTHER, UNKNOWN }

private const val IG = "com.instagram.android:id/"
const val REELS_PAGER_ID = IG + "clips_viewer_view_pager"
const val FEED_TAB_ID = IG + "feed_tab"
const val SEARCH_BOX_ID = IG + "action_bar_search_edit_text"

/** Partes de un chat abierto o de la bandeja de mensajes. */
private val messageIds = listOf(
    "direct_thread_header", "message_composer_bar", "row_thread_composer_edittext", "direct_inbox_action_bar",
).map { IG + it }

fun instagramScreen(root: ScreenNode): InstagramScreen {
    fun selected(tab: String) = root.visibleByViewId(IG + tab)
        .any { n -> n.isSelected || n.children.any { it.isSelected } }
    return when {
        root.hasVisibleViewId(REELS_PAGER_ID) ->
            if (selected("clips_tab")) InstagramScreen.REELS_TAB else InstagramScreen.VIEWER
        messageIds.any(root::hasVisibleViewId) || selected("direct_tab") -> InstagramScreen.MESSAGES
        selected("search_tab") -> InstagramScreen.EXPLORE
        selected("feed_tab") || selected("profile_tab") -> InstagramScreen.OTHER
        else -> InstagramScreen.UNKNOWN
    }
}

/** El visor solo enseña "Seguir" junto al autor si no se sigue a esa cuenta. */
fun showsFollowButton(root: ScreenNode): Boolean = root.hasVisibleViewId(IG + "inline_follow_button")

/** La cuadrícula de Explorar. Con el buscador abierto, su barra desaparece. */
fun isExploreGrid(root: ScreenNode): Boolean =
    root.hasVisibleViewId(IG + "explore_action_bar") && root.hasVisibleViewId(IG + "grid_card_layout_container")

/**
 * Cambia la cuadrícula de Explorar por el buscador. Al volver atrás desde él se pasa al inicio:
 * si se abriera otra vez, no habría forma de salir.
 */
class ExploreGuard {
    private var openedAt: Long? = null
    private var searched = false

    /** El ID de lo que hay que pulsar, o null si no hay que hacer nada. */
    fun tap(screen: InstagramScreen, grid: Boolean, nowMs: Long): String? {
        val opened = openedAt
        if (!grid) {
            when (screen) {
                InstagramScreen.OTHER, InstagramScreen.MESSAGES, InstagramScreen.REELS_TAB -> {
                    openedAt = null
                    searched = false
                }
                else -> if (opened != null) searched = true
            }
            return null
        }
        if (opened == null) {
            openedAt = nowMs
            return SEARCH_BOX_ID
        }
        // Si el buscador no se ha abierto en un rato, también al inicio.
        return if (searched || nowMs - opened > OPENING_MS) FEED_TAB_ID else null
    }

    private companion object {
        const val OPENING_MS = 1_500L
    }
}

/**
 * Recuerda desde qué pantalla se abrió el visor de reels y si se ha deslizado a otro.
 * Solo vive en memoria.
 */
class InstagramReelsGuard {
    private var origin = InstagramScreen.UNKNOWN
    private var openedAt: Long? = null
    private var firstIndex = -1
    private var swiped = false

    /** Devuelve true si hay que cerrar lo que se ve. [notFollowed]: el reel es de una cuenta que no se sigue. */
    fun shouldClose(screen: InstagramScreen, mode: ReelsMode, nowMs: Long, notFollowed: Boolean = false): Boolean = when (screen) {
        InstagramScreen.REELS_TAB -> true
        InstagramScreen.VIEWER -> {
            if (openedAt == null) openedAt = nowMs
            swiped || !allowed(mode, notFollowed)
        }
        // Un menú o un diálogo encima del reel: no se sabe dónde estamos, todo sigue igual.
        InstagramScreen.UNKNOWN -> false
        else -> {
            origin = screen
            openedAt = null
            firstIndex = -1
            swiped = false
            false
        }
    }

    /** El visor se ha desplazado. [index] es la posición del reel, o -1 si Android no la da. */
    fun onPagerScrolled(index: Int, nowMs: Long) {
        val opened = openedAt ?: return
        val settling = nowMs - opened <= SETTLE_MS
        when {
            index < 0 -> if (!settling) swiped = true
            settling && firstIndex < 0 -> firstIndex = index
            // Sin aviso al colocarse, el visor se abrió por el primero. Android agrupa los avisos:
            // el primero que llega puede ser ya el del reel siguiente.
            index != firstIndex.coerceAtLeast(0) -> swiped = true
        }
    }

    private fun allowed(mode: ReelsMode, notFollowed: Boolean) = when (mode) {
        ReelsMode.ALL -> false
        ReelsMode.FRIENDS -> origin == InstagramScreen.MESSAGES
        ReelsMode.FOLLOWED -> origin == InstagramScreen.MESSAGES || (origin == InstagramScreen.OTHER && !notFollowed)
        ReelsMode.SECTION -> origin == InstagramScreen.MESSAGES || origin == InstagramScreen.OTHER
    }

    private companion object {
        /** Al abrirse, el visor se coloca solo y eso también cuenta como desplazamiento. */
        const val SETTLE_MS = 1_200L
    }
}

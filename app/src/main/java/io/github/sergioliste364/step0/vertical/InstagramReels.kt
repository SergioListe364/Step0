package io.github.sergioliste364.step0.vertical

/** Qué reels de Instagram se cierran. Las publicaciones, historias y mensajes nunca se tocan. */
enum class ReelsMode(val label: String, val explain: String) {
    ALL("Bloquear todos", "Ningún reel se abre. Las publicaciones se siguen viendo."),
    FRIENDS("Permitir los que te mandan", "Se abren los que te llegan por mensaje. Al deslizar al siguiente, se cierra."),
    SECTION("Bloquear solo la sección", "Cierra la pestaña Reels y los de Explorar. Los del inicio, perfiles y mensajes se abren de uno en uno."),
}

/** Pantalla de Instagram, lo justo para saber desde dónde se abre un reel. */
enum class InstagramScreen { REELS_TAB, VIEWER, MESSAGES, EXPLORE, OTHER, UNKNOWN }

private const val IG = "com.instagram.android:id/"
const val REELS_PAGER_ID = IG + "clips_viewer_view_pager"
const val FEED_TAB_ID = IG + "feed_tab"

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

/**
 * Recuerda desde qué pantalla se abrió el visor de reels y si se ha deslizado a otro.
 * Solo vive en memoria.
 */
class InstagramReelsGuard {
    private var origin = InstagramScreen.UNKNOWN
    private var openedAt: Long? = null
    private var firstIndex = -1
    private var swiped = false

    /** Devuelve true si hay que cerrar lo que se ve. */
    fun shouldClose(screen: InstagramScreen, mode: ReelsMode, nowMs: Long): Boolean = when (screen) {
        InstagramScreen.REELS_TAB -> true
        InstagramScreen.VIEWER -> {
            if (openedAt == null) openedAt = nowMs
            swiped || !allowed(mode)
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

    private fun allowed(mode: ReelsMode) = when (mode) {
        ReelsMode.ALL -> false
        ReelsMode.FRIENDS -> origin == InstagramScreen.MESSAGES
        ReelsMode.SECTION -> origin == InstagramScreen.MESSAGES || origin == InstagramScreen.OTHER
    }

    private companion object {
        /** Al abrirse, el visor se coloca solo y eso también cuenta como desplazamiento. */
        const val SETTLE_MS = 1_200L
    }
}

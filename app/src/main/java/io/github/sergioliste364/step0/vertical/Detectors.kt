package io.github.sergioliste364.step0.vertical

/** Vista mínima de un nodo de pantalla, para poder probar los detectores sin Android. */
interface ScreenNode {
    val viewId: String?
    val className: String?
    val contentDescription: String?
    val isSelected: Boolean
    val isScrollable: Boolean
    val isLongClickable: Boolean
    /** Ancho y alto del nodo respecto a la pantalla (0..1). */
    val widthFraction: Float
    val heightFraction: Float
    val children: Sequence<ScreenNode>

    /** Busca por view ID completo ("paquete:id/nombre"). Android lo resuelve con un índice. */
    fun visibleByViewId(fullId: String): Sequence<ScreenNode> =
        walk().filter { it.viewId == fullId }

    fun hasVisibleViewId(fullId: String): Boolean = visibleByViewId(fullId).any()
}

fun ScreenNode.walk(): Sequence<ScreenNode> = sequence {
    yield(this@walk)
    children.forEach { yieldAll(it.walk()) }
}

/** Un detector por app. Los IDs cambian con las actualizaciones: mantenerlos aquí. */
fun interface VerticalContentDetector {
    fun isVertical(root: ScreenNode): Boolean
}

/** Reels: el visor de Reels (pestaña o abierto desde el feed). */
val instagramReels = VerticalContentDetector {
    it.hasVisibleViewId(REELS_PAGER_ID)
}

/** Shorts: el contenedor del reproductor de Shorts. */
val youtubeShorts = VerticalContentDetector {
    it.hasVisibleViewId("com.google.android.youtube:id/reel_player_page_container") ||
        it.hasVisibleViewId("com.google.android.youtube:id/reel_recycler")
}

/** TikTok es todo contenido vertical. */
val tiktok = VerticalContentDetector { true }

private val facebookReelsDescriptions = setOf(
    "FbShortsComposerAttachmentComponentSpec_STICKER",
    "FbShortsComposerAttachmentComponentSpec_GIF",
)

/** Facebook no expone IDs: etiquetas internas, la pestaña "Reels" seleccionada o la forma del visor. */
val facebookReels = VerticalContentDetector { root ->
    // Con un tope de nodos: el feed de Facebook es enorme y leerlo entero cuesta.
    root.walk().take(MAX_NODES).any { n ->
        val desc = n.contentDescription
        desc in facebookReelsDescriptions ||
            (n.isSelected && desc?.startsWith("Reels,") == true) ||
            n.isFullScreen(RECYCLER) && n.isScrollable && n.children.any { item ->
                item.isFullScreen(BUTTON) && item.isLongClickable &&
                    item.walk().any { it.isFullScreen(SURFACE) }
            }
    }
}

/** Nodos que se leen como mucho en Facebook. */
private const val MAX_NODES = 1_500

private const val RECYCLER = "androidx.recyclerview.widget.RecyclerView"
private const val BUTTON = "android.widget.Button"
private const val SURFACE = "android.view.SurfaceView"

private fun ScreenNode.isFullScreen(cls: String) =
    className == cls && widthFraction >= 0.9f && heightFraction >= 0.75f

/** Spotlight, la pestaña de vídeos verticales de Snapchat. */
val snapchatSpotlight = VerticalContentDetector {
    it.hasVisibleViewId("com.snapchat.android:id/spotlight_container")
}

/** Paquete -> (clave del interruptor, detector). */
val detectors: Map<String, Pair<String, VerticalContentDetector>> = mapOf(
    "com.instagram.android" to (BlockedApp.INSTAGRAM.key to instagramReels),
    "com.google.android.youtube" to (BlockedApp.YOUTUBE.key to youtubeShorts),
    "com.zhiliaoapp.musically" to (BlockedApp.TIKTOK.key to tiktok),
    "com.ss.android.ugc.trill" to (BlockedApp.TIKTOK.key to tiktok),
    "com.facebook.katana" to (BlockedApp.FACEBOOK.key to facebookReels),
    "com.snapchat.android" to (BlockedApp.SNAPCHAT.key to snapchatSpotlight),
)

enum class BlockedApp(val key: String, val label: String) {
    INSTAGRAM("instagram", "Instagram Reels"),
    YOUTUBE("youtube", "YouTube Shorts"),
    TIKTOK("tiktok", "TikTok"),
    FACEBOOK("facebook", "Facebook Reels"),
    SNAPCHAT("snapchat", "Snapchat Spotlight"),
}

/** Navegador -> view IDs de su barra de direcciones. */
val browsers: Map<String, List<String>> = mapOf(
    "com.android.chrome" to listOf("com.android.chrome:id/url_bar"),
    "com.brave.browser" to listOf("com.brave.browser:id/url_bar"),
    "com.microsoft.emmx" to listOf("com.microsoft.emmx:id/url_bar"),
    "com.sec.android.app.sbrowser" to listOf("com.sec.android.app.sbrowser:id/location_bar_edit_text"),
    "org.mozilla.firefox" to listOf("org.mozilla.firefox:id/mozac_browser_toolbar_url_view", "org.mozilla.firefox:id/composable_toolbar"),
)

/** La dirección dentro de la barra nueva de Firefox: "dominio/ruta. Buscar o introducir dirección". */
const val FIREFOX_URL = "ADDRESSBAR_URL_BOX"

/** El reproductor de Shorts en la página de YouTube: hace falta cuando el navegador esconde la barra. */
const val WEB_SHORTS = "player-shorts-container"

private val reelPath = Regex("/reels?(/|$)")

/** Qué filtro cierra esta dirección, o null si no es de vídeos verticales. */
fun verticalSite(address: String): BlockedApp? {
    val url = address.dropWhile { !it.isLetterOrDigit() }.substringBefore(' ').trimEnd('.').lowercase().substringAfter("://")
    val host = url.substringBefore('/').substringBefore('?')
    val path = url.removePrefix(host).substringBefore('?').substringBefore('#')
    fun on(site: String) = host == site || host.endsWith(".$site")
    return when {
        on("tiktok.com") -> BlockedApp.TIKTOK
        on("youtube.com") && (path == "/shorts" || path.startsWith("/shorts/")) -> BlockedApp.YOUTUBE
        on("instagram.com") && reelPath.containsMatchIn(path) -> BlockedApp.INSTAGRAM
        on("facebook.com") && reelPath.containsMatchIn(path) -> BlockedApp.FACEBOOK
        on("snapchat.com") && "/spotlight" in path -> BlockedApp.SNAPCHAT
        else -> null
    }
}

/**
 * Primero atrás. Durante 600 ms se espera a que el "atrás" haga efecto;
 * si después (hasta 2 s) seguimos en contenido vertical, se va al inicio.
 */
fun chooseAction(nowMs: Long, lastBackMs: Long): Exit {
    val since = nowMs - lastBackMs
    return when {
        since < 600 -> Exit.WAIT
        since < 2_000 -> Exit.HOME
        else -> Exit.BACK
    }
}

enum class Exit { BACK, HOME, WAIT }

package io.github.sergioliste364.step0.vertical

/** Rectángulo en píxeles de pantalla. */
data class Box(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    fun contains(o: Box) = left <= o.left && top <= o.top && right >= o.right && bottom >= o.bottom
    val isEmpty get() = right <= left || bottom <= top
}

private const val IG = "com.instagram.android:id/"

/** Un vídeo suelto del inicio: en Instagram, un reel. Solo existe cuando el vídeo ya está cargado. */
private const val VIDEO = IG + "video_states"

/** Publicaciones con varias fotos o vídeos: no son reels. */
private val carousels = listOf(
    "carousel_media_group", "carousel_image_media_group", "carousel_video_media_group", "carousel_viewpager",
).map { IG + it }

/** Algo se ha abierto encima del inicio (comentarios, compartir, una historia): no hay que tapar nada. */
private val onTop = listOf("bottom_sheet_container", "bottom_sheet_container_view", "reel_viewer_root").map { IG + it }

/** Dónde están los reels que Instagram mezcla con las publicaciones. */
fun feedReels(root: ScreenNode): List<Box> {
    val videos = root.visibleByViewId(VIDEO).map { it.box }.filterNot { it.isEmpty }.distinct().toList()
    if (videos.isEmpty() || onTop.any(root::hasVisibleViewId)) return emptyList()
    if (instagramScreen(root) !in setOf(InstagramScreen.OTHER, InstagramScreen.UNKNOWN)) return emptyList()
    val posts = carousels.flatMap { id -> root.visibleByViewId(id).map { it.box } }
    return videos.filter { video -> posts.none { it.contains(video) } }
}

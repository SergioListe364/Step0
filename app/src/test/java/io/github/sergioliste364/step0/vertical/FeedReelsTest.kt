package io.github.sergioliste364.step0.vertical

import org.junit.Assert.assertEquals
import org.junit.Test

class FeedReelsTest {
    private fun node(id: String, box: Box = Box(0, 0, 1, 1), selected: Boolean = false) =
        FakeNode(viewId = "com.instagram.android:id/$id", box = box, isSelected = selected)

    private val feed = node("feed_tab", selected = true)
    private val reel = Box(0, 758, 1080, 2211)
    private val none = emptyList<Box>()

    @Test fun coversEachReelInTheFeed() {
        val other = Box(0, 63, 1080, 425)
        assertEquals(
            listOf(other, reel),
            feedReels(root(feed, node("video_states", other), node("video_states", reel), node("row_feed_photo_imageview", Box(0, 430, 1080, 700)))),
        )
    }

    @Test fun postsWithSeveralMediaAreNotReels() {
        assertEquals(none, feedReels(root(feed, node("carousel_video_media_group", reel), node("video_states", reel))))
        // Una publicación con varias fotos en pantalla no impide tapar el reel de debajo.
        val above = node("carousel_image_media_group", Box(0, 63, 1080, 700))
        assertEquals(listOf(reel), feedReels(root(feed, above, node("video_states", reel))))
    }

    @Test fun nothingIsCoveredUnderCommentsOrStories() {
        assertEquals(none, feedReels(root(feed, node("video_states", reel), node("bottom_sheet_container"))))
        assertEquals(none, feedReels(root(node("video_states", reel), node("reel_viewer_root"))))
    }

    @Test fun nothingIsCoveredInTheViewerOrMessages() {
        assertEquals(none, feedReels(root(node("video_states", reel), node("clips_viewer_view_pager"))))
        assertEquals(none, feedReels(root(node("video_states", reel), node("message_composer_bar"))))
    }

    @Test fun ignoresVideosWithoutVisibleArea() {
        assertEquals(none, feedReels(root(feed, node("video_states", Box(0, 2211, 1080, 2211)))))
    }
}

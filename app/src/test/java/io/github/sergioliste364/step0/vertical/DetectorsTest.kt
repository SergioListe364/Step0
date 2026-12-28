package io.github.sergioliste364.step0.vertical

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

internal data class FakeNode(
    override val viewId: String? = null,
    override val className: String? = null,
    override val contentDescription: String? = null,
    override val isSelected: Boolean = false,
    override val isScrollable: Boolean = false,
    override val isLongClickable: Boolean = false,
    override val widthFraction: Float = 0.5f,
    override val heightFraction: Float = 0.1f,
    val kids: List<FakeNode> = emptyList(),
) : ScreenNode {
    override val children get() = kids.asSequence()
}

internal fun root(vararg kids: FakeNode) = FakeNode(kids = kids.toList())

class DetectorsTest {

    @Test fun instagramReelsViewerIsBlocked() {
        assertTrue(instagramReels.isVertical(root(FakeNode(viewId = "com.instagram.android:id/clips_viewer_view_pager"))))
    }

    @Test fun instagramFeedIsAllowed() {
        assertFalse(instagramReels.isVertical(root(FakeNode(viewId = "com.instagram.android:id/feed_tab"))))
    }

    @Test fun youtubeShortsIsBlocked() {
        assertTrue(youtubeShorts.isVertical(root(FakeNode(viewId = "com.google.android.youtube:id/reel_player_page_container"))))
        assertTrue(youtubeShorts.isVertical(root(FakeNode(viewId = "com.google.android.youtube:id/reel_recycler"))))
    }

    @Test fun youtubeNormalVideoIsAllowed() {
        assertFalse(youtubeShorts.isVertical(root(FakeNode(viewId = "com.google.android.youtube:id/watch_player"))))
    }

    @Test fun tiktokIsAlwaysBlocked() {
        assertTrue(tiktok.isVertical(root()))
    }

    @Test fun facebookSelectedReelsTabIsBlocked() {
        assertTrue(facebookReels.isVertical(root(FakeNode(contentDescription = "Reels, pestaña 3 de 6", isSelected = true))))
    }

    @Test fun facebookUnselectedReelsTabIsAllowed() {
        assertFalse(facebookReels.isVertical(root(FakeNode(contentDescription = "Reels, pestaña 3 de 6"))))
    }

    @Test fun facebookInternalReelsLabelIsBlocked() {
        assertTrue(facebookReels.isVertical(root(FakeNode(contentDescription = "FbShortsComposerAttachmentComponentSpec_GIF"))))
    }

    @Test fun facebookFullScreenVideoViewerIsBlocked() {
        val surface = FakeNode(className = "android.view.SurfaceView", widthFraction = 1f, heightFraction = 0.9f)
        val item = FakeNode(
            className = "android.widget.Button", isLongClickable = true,
            widthFraction = 1f, heightFraction = 0.9f, kids = listOf(FakeNode(kids = listOf(surface))),
        )
        val pager = FakeNode(
            className = "androidx.recyclerview.widget.RecyclerView", isScrollable = true,
            widthFraction = 1f, heightFraction = 0.95f, kids = listOf(item),
        )
        assertTrue(facebookReels.isVertical(root(pager)))
    }

    @Test fun facebookFeedIsAllowed() {
        val smallVideo = FakeNode(className = "android.view.SurfaceView", widthFraction = 1f, heightFraction = 0.3f)
        val feed = FakeNode(
            className = "androidx.recyclerview.widget.RecyclerView", isScrollable = true,
            widthFraction = 1f, heightFraction = 0.9f, kids = listOf(FakeNode(kids = listOf(smallVideo))),
        )
        assertFalse(facebookReels.isVertical(root(feed)))
    }

    @Test fun backFirstThenWaitThenHome() {
        assertEquals(Exit.BACK, chooseAction(nowMs = 10_000, lastBackMs = 0))
        assertEquals(Exit.WAIT, chooseAction(nowMs = 10_300, lastBackMs = 10_000))
        assertEquals(Exit.HOME, chooseAction(nowMs = 11_000, lastBackMs = 10_000))
        assertEquals(Exit.BACK, chooseAction(nowMs = 13_000, lastBackMs = 10_000))
    }

    @Test fun everyTrackedPackageHasADetector() {
        listOf(
            "com.instagram.android", "com.google.android.youtube",
            "com.zhiliaoapp.musically", "com.ss.android.ugc.trill", "com.facebook.katana",
        ).forEach { assertTrue(it, it in detectors) }
    }

    @Test fun verticalSites() {
        assertEquals(BlockedApp.YOUTUBE, verticalSite("m.youtube.com/shorts/abc?x=1"))
        assertEquals(BlockedApp.YOUTUBE, verticalSite("https://www.youtube.com/shorts"))
        assertEquals(BlockedApp.INSTAGRAM, verticalSite("instagram.com/reels/"))
        assertEquals(BlockedApp.INSTAGRAM, verticalSite("https://www.instagram.com/alguien/reel/XYZ/"))
        assertEquals(BlockedApp.FACEBOOK, verticalSite("m.facebook.com/reel/123"))
        assertEquals(BlockedApp.TIKTOK, verticalSite("TikTok.com"))
        // Firefox: marca invisible delante y la ayuda detrás.
        assertEquals(BlockedApp.YOUTUBE, verticalSite("\u200em.youtube.com/shorts/abc. Search or enter address"))
        assertEquals(BlockedApp.TIKTOK, verticalSite(" tiktok.com. Buscar o introducir dirección"))
        assertEquals(BlockedApp.SNAPCHAT, verticalSite("www.snapchat.com/spotlight/abc"))
        listOf(
            "", "youtube.com", "youtube.com/watch?v=shorts", "youtube.com/@canal/shorts", "youtube.com/shortsfan",
            "instagram.com/p/abc", "instagram.com/reelers", "notiktok.com", "example.com/tiktok.com",
            "google.com/search?q=youtube.com/shorts",
        ).forEach { assertEquals(it, null, verticalSite(it)) }
    }
}

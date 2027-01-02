package io.github.sergioliste364.step0.vertical

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InstagramReelsTest {
    private fun node(id: String, selected: Boolean = false, vararg kids: FakeNode) =
        FakeNode(viewId = "com.instagram.android:id/$id", isSelected = selected, kids = kids.toList())

    private val pager = node("clips_viewer_view_pager")

    @Test fun recognisesScreens() {
        assertEquals(InstagramScreen.REELS_TAB, instagramScreen(root(pager, node("clips_tab", true))))
        // En algunas versiones lo marcado es el icono de dentro de la pestaña.
        assertEquals(
            InstagramScreen.REELS_TAB,
            instagramScreen(root(pager, node("clips_tab", false, node("tab_icon", true)))),
        )
        assertEquals(InstagramScreen.VIEWER, instagramScreen(root(pager, node("clips_tab"))))
        assertEquals(InstagramScreen.MESSAGES, instagramScreen(root(node("message_composer_bar"))))
        assertEquals(InstagramScreen.MESSAGES, instagramScreen(root(node("direct_tab", true))))
        assertEquals(InstagramScreen.EXPLORE, instagramScreen(root(node("search_tab", true))))
        assertEquals(InstagramScreen.OTHER, instagramScreen(root(node("feed_tab", true))))
        assertEquals(InstagramScreen.UNKNOWN, instagramScreen(root(node("feed_tab"))))
    }

    /** Abre un reel desde [from] y dice si se cierra. */
    private fun closes(from: InstagramScreen, mode: ReelsMode): Boolean {
        val g = InstagramReelsGuard()
        assertFalse(g.shouldClose(from, mode, 0))
        return g.shouldClose(InstagramScreen.VIEWER, mode, 100)
    }

    @Test fun allClosesEverything() {
        InstagramScreen.entries.filter { it != InstagramScreen.REELS_TAB && it != InstagramScreen.VIEWER }
            .forEach { assertTrue("$it", closes(it, ReelsMode.ALL)) }
    }

    @Test fun friendsOnlyOpensFromMessages() {
        assertFalse(closes(InstagramScreen.MESSAGES, ReelsMode.FRIENDS))
        assertTrue(closes(InstagramScreen.OTHER, ReelsMode.FRIENDS))
        assertTrue(closes(InstagramScreen.EXPLORE, ReelsMode.FRIENDS))
        assertTrue(closes(InstagramScreen.UNKNOWN, ReelsMode.FRIENDS))
    }

    @Test fun sectionAllowsFeedAndMessages() {
        assertFalse(closes(InstagramScreen.OTHER, ReelsMode.SECTION))
        assertFalse(closes(InstagramScreen.MESSAGES, ReelsMode.SECTION))
        assertTrue(closes(InstagramScreen.EXPLORE, ReelsMode.SECTION))
    }

    @Test fun followedClosesAccountsYouDoNotFollow() {
        assertTrue(showsFollowButton(root(pager, node("inline_follow_button"))))
        assertFalse(showsFollowButton(root(pager)))
        fun closes(from: InstagramScreen, notFollowed: Boolean): Boolean {
            val g = InstagramReelsGuard()
            g.shouldClose(from, ReelsMode.FOLLOWED, 0)
            return g.shouldClose(InstagramScreen.VIEWER, ReelsMode.FOLLOWED, 100, notFollowed)
        }
        assertFalse(closes(InstagramScreen.OTHER, notFollowed = false))
        assertTrue(closes(InstagramScreen.OTHER, notFollowed = true))
        assertFalse(closes(InstagramScreen.MESSAGES, notFollowed = true))
        assertTrue(closes(InstagramScreen.EXPLORE, notFollowed = false))
    }

    @Test fun exploreGridIsNotTheSearch() {
        val box = node("action_bar_search_edit_text")
        assertTrue(isExploreGrid(root(node("explore_action_bar", false, box), node("grid_card_layout_container"))))
        assertFalse(isExploreGrid(root(box, node("row_search_user_container"))))
    }

    @Test fun exploreOpensSearchAndThenGoesToTheFeed() {
        val g = ExploreGuard()
        assertEquals(SEARCH_BOX_ID, g.tap(InstagramScreen.EXPLORE, true, 0))
        assertEquals(null, g.tap(InstagramScreen.EXPLORE, true, 300)) // todavía se está abriendo
        assertEquals(null, g.tap(InstagramScreen.UNKNOWN, false, 600)) // buscador
        assertEquals(FEED_TAB_ID, g.tap(InstagramScreen.EXPLORE, true, 900)) // atrás
        assertEquals(null, g.tap(InstagramScreen.OTHER, false, 1_200))
        assertEquals(SEARCH_BOX_ID, g.tap(InstagramScreen.EXPLORE, true, 1_500))
        assertEquals(FEED_TAB_ID, g.tap(InstagramScreen.EXPLORE, true, 5_000)) // no se abrió
    }

    @Test fun reelsTabAlwaysCloses() {
        ReelsMode.entries.forEach {
            assertTrue(InstagramReelsGuard().shouldClose(InstagramScreen.REELS_TAB, it, 0))
        }
    }

    @Test fun swipingToAnotherReelCloses() {
        val g = InstagramReelsGuard()
        g.shouldClose(InstagramScreen.MESSAGES, ReelsMode.FRIENDS, 0)
        assertFalse(g.shouldClose(InstagramScreen.VIEWER, ReelsMode.FRIENDS, 100))
        g.onPagerScrolled(0, 150)
        g.onPagerScrolled(0, 5_000) // asomarse sin pasar al siguiente
        assertFalse(g.shouldClose(InstagramScreen.VIEWER, ReelsMode.FRIENDS, 5_000))
        g.onPagerScrolled(1, 6_000)
        assertTrue(g.shouldClose(InstagramScreen.VIEWER, ReelsMode.FRIENDS, 6_000))
        // De vuelta en el chat, otro reel se puede volver a abrir.
        g.shouldClose(InstagramScreen.MESSAGES, ReelsMode.FRIENDS, 7_000)
        assertFalse(g.shouldClose(InstagramScreen.VIEWER, ReelsMode.FRIENDS, 7_100))
    }

    @Test fun firstEventCanAlreadyBeTheNextReel() {
        val g = InstagramReelsGuard()
        g.shouldClose(InstagramScreen.MESSAGES, ReelsMode.FRIENDS, 0)
        g.shouldClose(InstagramScreen.VIEWER, ReelsMode.FRIENDS, 100)
        g.onPagerScrolled(0, 4_000) // asomarse
        assertFalse(g.shouldClose(InstagramScreen.VIEWER, ReelsMode.FRIENDS, 4_000))
        val h = InstagramReelsGuard()
        h.shouldClose(InstagramScreen.MESSAGES, ReelsMode.FRIENDS, 0)
        h.shouldClose(InstagramScreen.VIEWER, ReelsMode.FRIENDS, 100)
        h.onPagerScrolled(1, 4_000)
        assertTrue(h.shouldClose(InstagramScreen.VIEWER, ReelsMode.FRIENDS, 4_000))
    }

    @Test fun withoutIndexOnlyLateScrollsCount() {
        val g = InstagramReelsGuard()
        g.shouldClose(InstagramScreen.MESSAGES, ReelsMode.FRIENDS, 0)
        g.shouldClose(InstagramScreen.VIEWER, ReelsMode.FRIENDS, 100)
        g.onPagerScrolled(-1, 300)
        assertFalse(g.shouldClose(InstagramScreen.VIEWER, ReelsMode.FRIENDS, 400))
        g.onPagerScrolled(-1, 3_000)
        assertTrue(g.shouldClose(InstagramScreen.VIEWER, ReelsMode.FRIENDS, 3_000))
    }

    @Test fun aDialogOverTheReelKeepsTheOrigin() {
        val g = InstagramReelsGuard()
        g.shouldClose(InstagramScreen.MESSAGES, ReelsMode.FRIENDS, 0)
        g.shouldClose(InstagramScreen.VIEWER, ReelsMode.FRIENDS, 100)
        g.shouldClose(InstagramScreen.UNKNOWN, ReelsMode.FRIENDS, 500)
        assertFalse(g.shouldClose(InstagramScreen.VIEWER, ReelsMode.FRIENDS, 900))
    }
}

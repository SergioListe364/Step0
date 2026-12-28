package io.github.sergioliste364.step0.vertical

import org.junit.Assert.assertEquals
import org.junit.Test

class DiagnosisTest {
    @Test fun describesStructureWithoutTexts() {
        val screen = FakeNode(
            className = "android.widget.FrameLayout", widthFraction = 1f, heightFraction = 1f,
            kids = listOf(FakeNode(viewId = "com.app:id/pager", contentDescription = "Mensaje de Ana", isSelected = true, isScrollable = true)),
        )
        assertEquals("FrameLayout 100x100\n ? #pager 50x10 sel scroll", describe(screen))
    }

    @Test fun webPagesCanNotLeakTheirIds() {
        val page = FakeNode(viewId = "user-ana@example.com", kids = listOf(FakeNode(viewId = "a:id/dentro")))
        val web = FakeNode(className = "android.webkit.WebView", kids = listOf(page))
        assertEquals("? 50x10\n WebView 50x10", describe(root(web)).lines().take(2).joinToString("\n"))
        assertEquals("? 50x10", describe(page).lines().first())
        assertEquals(2, describe(root(web)).lines().size)
    }

    @Test fun stopsAtTheNodeLimit() {
        val screen = root(*Array(50) { FakeNode() })
        assertEquals(10, describe(screen, maxNodes = 10).lines().size)
    }
}

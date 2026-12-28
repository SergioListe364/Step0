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

    @Test fun stopsAtTheNodeLimit() {
        val screen = root(*Array(50) { FakeNode() })
        assertEquals(10, describe(screen, maxNodes = 10).lines().size)
    }
}

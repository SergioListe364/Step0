package io.github.sergioliste364.step0

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTest {
    @Test fun ignoresCaseAndAccents() {
        assertTrue(matches("Cámara", "camara "))
        assertTrue(matches("Musica", "Música"))
        assertTrue(matches("Instagram", ""))
        assertFalse(matches("Instagram", "tiktok"))
    }
}

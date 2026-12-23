package dev.lanthoor.spendly.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SemanticColorsTest {
    private val paleYellow = Color(0xFFFFF59D)
    private val darkBlue = Color(0xFF1A237E)
    private val midGreen = Color(0xFF66BB6A)

    @Test
    fun `a pale colour is darkened on a light background only`() {
        assertTrue(paleYellow.adjustForTheme(isDark = false).luminance() < paleYellow.luminance())
        assertEquals(paleYellow, paleYellow.adjustForTheme(isDark = true))
    }

    @Test
    fun `a dark colour is lightened on a dark background only`() {
        assertTrue(darkBlue.adjustForTheme(isDark = true).luminance() > darkBlue.luminance())
        assertEquals(darkBlue, darkBlue.adjustForTheme(isDark = false))
    }

    @Test
    fun `a colour in between is kept`() {
        assertEquals(midGreen, midGreen.adjustForTheme(isDark = false))
        assertEquals(midGreen, midGreen.adjustForTheme(isDark = true))
    }
}

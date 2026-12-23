package dev.lanthoor.spendly.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorTest {
    @Test
    fun `contrast goes from 1 to 21 and does not depend on the order`() {
        assertEquals(1f, contrastRatio(Color.Red, Color.Red), 0.001f)
        assertEquals(21f, contrastRatio(Color.Black, Color.White), 0.01f)
        assertEquals(contrastRatio(Color.Blue, Color.White), contrastRatio(Color.White, Color.Blue), 0f)
    }

    @Test
    fun `a colour that can be read stays as it is`() {
        assertEquals(Color.Black, Color.Black.readableOn(Color.White))
        assertEquals(Color.White, Color.White.readableOn(Color.Black))
    }

    @Test
    fun `any colour becomes readable on light and dark`() {
        val colours = listOf(Color.Yellow, Color.Cyan, Color.Blue, Color.Red, Color.Gray, Color.White, Color.Black)
        for (background in listOf(Color(0xFFF6F6FB), Color(0xFF14131C))) {
            colours.forEach { assertTrue("$it", contrastRatio(it.readableOn(background), background) >= 3f) }
        }
    }

    @Test
    fun `a tile is a solid colour close to the surface`() {
        for (surface in listOf(Color.White, Color.Black)) {
            val tile = Color.Blue.tileOn(surface)
            assertEquals(1f, tile.alpha, 0f)
            assertTrue(tile != surface)
            assertEquals(surface.luminance(), tile.luminance(), 0.3f)
        }
    }
}

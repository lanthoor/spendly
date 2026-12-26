package dev.lanthoor.spendly.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class TileColumnsTest {
    @Test
    fun `four tiles fit across a phone at normal text`() {
        assertEquals(4, tileColumns(328f, 1f))
        assertEquals(4, tileColumns(288f, 1f))
    }

    @Test
    fun `larger text and narrower room take fewer`() {
        assertEquals(3, tileColumns(328f, 1.5f))
        assertEquals(2, tileColumns(288f, 2f))
        assertEquals(2, tileColumns(100f, 2f))
    }
}

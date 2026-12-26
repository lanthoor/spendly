package dev.lanthoor.spendly.ui.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomForTest {
    @Test
    fun `a short amount sits beside its words`() {
        assertTrue(fitsBeside(amount = 200, row = 800, gap = 36))
    }

    @Test
    fun `an amount that would leave the words too little room goes under them`() {
        assertFalse(fitsBeside(amount = 500, row = 800, gap = 36))
        assertFalse(fitsBeside(amount = 800, row = 800, gap = 36))
    }

    @Test
    fun `an amount goes under words whose longest one needs the room`() {
        assertTrue(fitsBeside(amount = 200, row = 800, gap = 36, longestWord = 564))
        assertFalse(fitsBeside(amount = 200, row = 800, gap = 36, longestWord = 565))
    }

    @Test
    fun `two cards share a row only when the wider one fits in half of it`() {
        assertTrue(fitSideBySide(widest = 390, row = 800, gap = 20))
        assertFalse(fitSideBySide(widest = 391, row = 800, gap = 20))
    }
}

package dev.lanthoor.spendly.ui.screens.editor

import org.junit.Assert.assertEquals
import org.junit.Test

class AddLayoutTest {
    @Test
    fun `a phone held upright keeps the keypad at the bottom`() {
        assertEquals(AddLayout.KEYPAD_AT_BOTTOM, addLayout(360f, 592f, 1f))
        assertEquals(AddLayout.KEYPAD_AT_BOTTOM, addLayout(360f, 592f, 1.3f))
        assertEquals(AddLayout.KEYPAD_AT_BOTTOM, addLayout(320f, 660f, 2f))
    }

    @Test
    fun `very large text on a small phone lets the keypad scroll`() {
        assertEquals(AddLayout.KEYPAD_SCROLLS, addLayout(320f, 517f, 2f))
        assertEquals(AddLayout.KEYPAD_SCROLLS, addLayout(360f, 420f, 1f))
    }

    @Test
    fun `a phone on its side puts the keypad beside the form`() {
        assertEquals(AddLayout.SIDE_BY_SIDE, addLayout(640f, 312f, 1f))
        assertEquals(AddLayout.SIDE_BY_SIDE, addLayout(569f, 270f, 2f))
    }

    @Test
    fun `a narrow window goes side by side only when it is wider than tall`() {
        assertEquals(AddLayout.SIDE_BY_SIDE, addLayout(411f, 390f, 1f))
        assertEquals(AddLayout.KEYPAD_AT_BOTTOM, addLayout(411f, 460f, 1f))
    }

    @Test
    fun `an unfolded phone held upright puts the keypad beside the form, a tablet does not`() {
        assertEquals(AddLayout.SIDE_BY_SIDE, addLayout(701f, 790f, 1f))
        assertEquals(AddLayout.SIDE_BY_SIDE, addLayout(960f, 750f, 1f))
        assertEquals(AddLayout.KEYPAD_AT_BOTTOM, addLayout(800f, 1230f, 1f))
    }
}

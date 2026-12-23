package dev.lanthoor.spendly.ui.screens.editor

import org.junit.Assert.assertEquals
import org.junit.Test

class AmountKeypadTest {
    private fun type(keys: String) = keys.fold("", ::pressKey)

    @Test
    fun `digits build an amount with at most two decimals`() {
        assertEquals("420", type("420"))
        assertEquals("420.55", type("420.559"))
        assertEquals("4.5", type("4.5."))
    }

    @Test
    fun `leading zeros are replaced and a point gets a zero in front`() {
        assertEquals("7", type("007"))
        assertEquals("0.5", type(".5"))
    }

    @Test
    fun `delete removes the last key and stops at nothing`() {
        assertEquals("4", type("42<"))
        assertEquals("", type("4<<"))
    }

    @Test
    fun `rupees stop at nine digits but paise still fit`() {
        assertEquals("123456789", type("1234567890"))
        assertEquals("123456789.12", type("123456789.12"))
    }

    @Test
    fun `the typed amount shows Indian commas and an unfinished decimal`() {
        assertEquals("₹0", typedAmount(""))
        assertEquals("₹1,23,456.", typedAmount("123456."))
        assertEquals("₹1,234.5", typedAmount("1234.5"))
    }
}

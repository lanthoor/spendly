package dev.lanthoor.spendly.core.ui.format

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyFormatTest {

    @Test
    fun `paise show only when there are any`() {
        assertEquals("₹1,23,456", formatRupees(1_23_456_00))
        assertEquals("₹1,340.50", formatRupees(1_340_50))
        assertEquals("\u2212₹500", formatRupees(-500_00))
        assertEquals("₹0", formatRupees(0))
    }

    @Test
    fun `an amount survives going into a form and back`() {
        listOf(5L, 50L, 100L, 1_340_50L, 12_34_567_00L).forEach {
            assertEquals(it, parseAmountInput(amountInputText(it)))
        }
        assertEquals("1340.50", amountInputText(1_340_50))
    }

    @Test
    fun `text that is not a positive amount gives nothing`() {
        listOf("", ".", "0", "abc").forEach { assertNull(it, parseAmountInput(it)) }
        assertEquals(50L, parseAmountInput(".5"))
    }
}

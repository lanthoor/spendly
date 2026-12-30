package dev.lanthoor.spendly.ui.components

import androidx.compose.foundation.text.input.TextFieldState
import org.junit.Assert.assertEquals
import org.junit.Test

class RupeeOutputTransformationTest {

    private fun shown(text: String): String {
        val state = TextFieldState(text)
        state.edit { with(RupeeOutputTransformation("₹")) { transformOutput() } }
        return state.text.toString()
    }

    @Test
    fun amountsAreGroupedTheIndianWay() {
        mapOf(
            "1" to "₹1",
            "123" to "₹123",
            "1234" to "₹1,234",
            "12345" to "₹12,345",
            "123456" to "₹1,23,456",
            "1234567" to "₹12,34,567",
            "12345678" to "₹1,23,45,678"
        ).forEach { (typed, expected) -> assertEquals(expected, shown(typed)) }
    }

    @Test
    fun onlyTheWholePartIsGrouped() {
        assertEquals("₹1,23,456.78", shown("123456.78"))
        assertEquals("₹1,234.", shown("1234."))
        assertEquals("₹.50", shown(".50"))
    }

    @Test
    fun anEmptyFieldShowsNought() {
        assertEquals("₹0", shown(""))
    }
}

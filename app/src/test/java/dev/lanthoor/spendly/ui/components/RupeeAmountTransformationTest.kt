package dev.lanthoor.spendly.ui.components

import androidx.compose.ui.text.AnnotatedString
import org.junit.Assert.assertEquals
import org.junit.Test

class RupeeAmountTransformationTest {
    private fun show(text: String) = RupeeAmountTransformation("₹").filter(AnnotatedString(text))

    @Test
    fun `an empty field shows zero with the cursor before it`() {
        val shown = show("")
        assertEquals("₹0", shown.text.text)
        assertEquals(1, shown.offsetMapping.originalToTransformed(0))
        assertEquals(listOf(0, 0, 0), (0..2).map { shown.offsetMapping.transformedToOriginal(it) })
    }

    @Test
    fun `an amount gets the symbol and Indian commas`() {
        assertEquals("₹1,23,456.5", show("123456.5").text.text)
    }

    @Test
    fun `the cursor stays next to the digit it was next to`() {
        val shown = show("123456")
        val typed = "123456"
        for (cursor in 0..typed.length) {
            val place = shown.offsetMapping.originalToTransformed(cursor)
            assertEquals(typed.take(cursor), shown.text.text.take(place).filter(Char::isDigit))
            assertEquals(cursor, shown.offsetMapping.transformedToOriginal(place))
        }
        assertEquals("Before the symbol counts as the start", 0, shown.offsetMapping.transformedToOriginal(0))
    }
}

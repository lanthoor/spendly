package dev.lanthoor.spendly.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ReceiptTest {
    private fun isImage(type: String) = Receipt(1, 1, "receipts/bill", type, 10, false).isImage()

    @Test
    fun `every picture type is shown as a picture, however it was written`() {
        val types = listOf("JPG", "JPEG", "PNG", "WEBP", "WebP", "webp")
        assertEquals(types, types.filter(::isImage))
    }

    @Test
    fun `a PDF or an unknown file is not shown as a picture`() {
        assertEquals(emptyList<String>(), listOf("PDF", "pdf", "UNKNOWN", "").filter(::isImage))
    }
}

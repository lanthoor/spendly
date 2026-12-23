package dev.lanthoor.spendly.utils

import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.model.finance.TransactionType.EXPENSE
import dev.lanthoor.spendly.core.model.finance.TransactionType.INCOME
import org.junit.Assert.assertEquals
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** Uses the real strings, trimmed the way Android trims them. */
class SmsNotificationTextTest {
    private val strings: Map<String, String> = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        .parse(File("src/main/res/values/strings.xml"))
        .getElementsByTagName("string")
        .let { nodes -> (0 until nodes.length).map { nodes.item(it) as Element } }
        .associate { it.getAttribute("name") to it.textContent }

    private fun getString(id: Int, args: Array<Any>): String {
        val name = R.string::class.java.fields.first { it.getInt(null) == id }.name
        return strings.getValue(name).trim().format(*args)
    }

    @Test
    fun `an expense says where it was spent`() {
        assertEquals("₹199 spent at quickrecharge", smsNotificationText(EXPENSE, 199_00L, "quickrecharge", ::getString))
    }

    @Test
    fun `an income says who it came from`() {
        assertEquals("₹500 received from Myntra", smsNotificationText(INCOME, 500_00L, " Myntra ", ::getString))
    }

    @Test
    fun `without a merchant only the amount is named`() {
        assertEquals("₹199.50 spent", smsNotificationText(EXPENSE, 199_50L, null, ::getString))
        assertEquals("₹500 received", smsNotificationText(INCOME, 500_00L, " ", ::getString))
    }

    @Test
    fun `the title names the kind of transaction`() {
        assertEquals("Expense added", getString(smsNotificationTitle(EXPENSE), emptyArray()))
        assertEquals("Income added", getString(smsNotificationTitle(INCOME), emptyArray()))
    }

    @Test
    fun `no string relies on a space at either end`() {
        assertEquals(emptyList<String>(), strings.filterValues { it != it.trim() }.keys.toList())
    }
}

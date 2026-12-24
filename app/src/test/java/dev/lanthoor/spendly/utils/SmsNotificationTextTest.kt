package dev.lanthoor.spendly.utils

import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.model.finance.TransactionType.EXPENSE
import dev.lanthoor.spendly.core.model.finance.TransactionType.INCOME
import dev.lanthoor.spendly.testing.RealStrings
import org.junit.Assert.assertEquals
import org.junit.Test

class SmsNotificationTextTest {
    @Test
    fun `an expense says where it was spent`() {
        assertEquals("₹199 spent at quickrecharge", smsNotificationText(EXPENSE, 199_00L, "quickrecharge", RealStrings::get))
    }

    @Test
    fun `an income says who it came from`() {
        assertEquals("₹500 received from Myntra", smsNotificationText(INCOME, 500_00L, " Myntra ", RealStrings::get))
    }

    @Test
    fun `without a merchant only the amount is named`() {
        assertEquals("₹199.50 spent", smsNotificationText(EXPENSE, 199_50L, null, RealStrings::get))
        assertEquals("₹500 received", smsNotificationText(INCOME, 500_00L, " ", RealStrings::get))
    }

    @Test
    fun `the title names the kind of transaction`() {
        assertEquals("Expense added", RealStrings.get(smsNotificationTitle(EXPENSE), emptyArray()))
        assertEquals("Income added", RealStrings.get(smsNotificationTitle(INCOME), emptyArray()))
    }

    @Test
    fun `no string relies on a space at either end`() {
        assertEquals(emptyList<String>(), RealStrings.all.filterValues { it != it.trim() }.keys.toList())
    }
}

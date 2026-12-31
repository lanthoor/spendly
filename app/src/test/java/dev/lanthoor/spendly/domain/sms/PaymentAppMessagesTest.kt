package dev.lanthoor.spendly.domain.sms

import dev.lanthoor.spendly.core.model.finance.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Every name and number here is made up. */
class PaymentAppMessagesTest {
    private val time = 1_797_000_000_000L

    private fun check(
        sender: String,
        body: String,
        amount: Long,
        merchant: String?,
        type: TransactionType = TransactionType.EXPENSE
    ) {
        val parsed = checkNotNull(SmsParser.parseBankSms(body, sender, time)) { body }
        assertEquals(body, amount, parsed.amount)
        assertEquals(body, type, parsed.transactionType)
        assertEquals(body, merchant, parsed.merchantName)
    }

    @Test
    fun `a PhonePe wallet payment names the shop`() {
        check(
            "JD-PHONPE-S",
            "You've paid Rs.14.36 via PhonePe wallet for TEST KIRANA STORE. Not you? Call us on 022-00000000. " +
                "Remaining balance: Rs.0.",
            1_436, "TEST KIRANA STORE"
        )
    }

    @Test
    fun `a payment names who was paid`() {
        val bodies = listOf(
            "Rs.80.00 paid to Test Cafe via Paytm on 20-12-26. Txn successful.",
            "Paytm: You paid Rs.80.00 to Test Cafe on 20-12-26.",
            "You paid Rs.80.00 to Test Cafe from Paytm Wallet.",
            "Paytm payment of Rs.80.00 to Test Cafe successful on 20-12-26.",
            "Paytm payment of Rs.80.00 to Test Cafe was successful."
        )
        for (body in bodies) check("VM-PAYTMB-S", body, 8_000, "Test Cafe")
    }

    @Test
    fun `money received in an app names who sent it`() {
        check(
            "VM-PHONPE-S",
            "You received Rs.250.00 from Test Person via PhonePe on 20-12-26.",
            25_000, "Test Person", TransactionType.INCOME
        )
    }

    @Test
    fun `a payment that was not successful is not recorded`() {
        val body = "Paytm payment of Rs.80.00 to Test Cafe was not successful."
        assertNull(SmsParser.parseBankSms(body, "VM-PAYTMB-S", time))
    }
}

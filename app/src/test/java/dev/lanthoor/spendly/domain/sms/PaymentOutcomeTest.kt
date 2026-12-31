package dev.lanthoor.spendly.domain.sms

import dev.lanthoor.spendly.core.model.finance.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Every name and number here is made up. */
class PaymentOutcomeTest {
    private val time = 1_797_000_000_000L

    private fun read(body: String, sender: String = "VM-HDFCBK-S") = SmsParser.parseBankSms(body, sender, time)

    private fun assertSkipped(vararg bodies: String) {
        for (body in bodies) assertNull(body, read(body))
    }

    private fun assertRead(type: TransactionType, vararg bodies: String) {
        for (body in bodies) assertEquals(body, type, read(body)?.transactionType)
    }

    @Test
    fun `failed and declined payments are skipped`() = assertSkipped(
        "UPI payment of Rs.200.00 DECLINED by bank. Sent from A/c XX1234",
        "Txn of Rs. 1500.00 using card XX1234 failed due to insufficient funds.",
        "Payment of INR 199.00 via e-mandate declined for ID: AB12 on Debit Card 3456.",
        "Your transaction of Rs.500.00 has failed. Amount debited from A/c XX1234 will be reversed.",
        "Declined! Rs.900 spent attempt on your card XX1234.",
        "Rs.500 sent from A/c XX1234 could not be processed.",
        "Your IMPS transfer of Rs.500 from A/c XX1234 is unsuccessful.",
        "Transaction failed. Rs.500 debited from A/c XX1234 will be refunded in 3 days."
    )

    @Test
    fun `those words elsewhere do not stop a payment being read`() = assertRead(
        TransactionType.EXPENSE,
        "Rs.500.00 debited from A/c XX1234. If this transaction has failed, call 1800000000.",
        "Rs.500.00 debited from A/c XX1234. In case of a failed transaction, visit your branch.",
        "Rs.500.00 spent on card XX1234 at FAILED CAFE. Not done by you? Call 1800000000.",
        "Rs.500.00 spent on card XX1234 at THE DECLINED BAR on 20-Dec-26",
        "Rs.500.00 debited from A/c XX1234. If not done by you, SMS BLOCK to report.",
        "Rs.500.00 debited from A/c XX1234 for a collect request from TEST SHOP.",
        "As requested by you, Rs.500.00 has been debited from A/c XX1234.",
        "Rs.2.00 debited from A/c XX1234 to verify your card. It will be refunded.",
        "Rs.500.00 spent on card XX1234 at TEST SHOP. Cashback of Rs.5 credited back to your card."
    )

    @Test
    fun `an app payment that answered a request is read`() {
        val body = "You've paid Rs.80 to TEST SHOP against their payment request."
        assertEquals(TransactionType.EXPENSE, read(body, "VM-PHONPE-S")?.transactionType)
    }

    @Test
    fun `requests for payment are skipped`() = assertSkipped(
        "TEST PERSON has requested Rs.500.00 from you. Amount sent only after you approve.",
        "You have received a payment request of Rs.500 from TEST PERSON.",
        "Collect request of INR 500 received from test@upi. It will be debited from A/c XX1234 once approved.",
        "We have received your request for Rs.500 cash pickup from A/c XX1234."
    )

    @Test
    fun `a mandate taken in for processing is not money received`() = assertSkipped(
        "Auto Pay HDFC Bank NACH Mandate : Rs. 1000.00 UMRN:HDFC0000000000000000 To:TestClearing " +
            "Freq ADHO received today for processing."
    )

    @Test
    fun `money that comes back is money received`() = assertRead(
        TransactionType.INCOME,
        "Your txn failed. Rs.500.00 debited from A/c XX1234 has been reversed.",
        "Rs.500.00 debited on 20-Dec-26 has been refunded to your A/c XX1234.",
        "Failed transaction: Rs.500 credited back to A/c XX1234.",
        "Transaction Reversed! On HDFC Bank Card xx1234 Amt: Rs.862.16 By TEST STORE",
        "Request money: Rs.500 received from TEST PERSON in A/c XX1234."
    )

    @Test
    fun `money only promised back is not received`() = assertSkipped(
        "Payment of Rs.500 failed. If debited, it will be credited back to A/c XX1234.",
        "Payment of Rs.500 from A/c XX1234 was declined and any amount debited shall be reversed to your account."
    )
}

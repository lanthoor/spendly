package dev.lanthoor.spendly.domain.sms

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** Every name, number and code here is made up. */
class CodeMessageTest {
    private val time = 1_797_000_000_000L

    private fun read(body: String) = SmsParser.parseBankSms(body, "VM-HDFCBK-S", time)

    @Test
    fun `an alert that only warns about codes is recorded`() {
        val footers = listOf(
            "Never share your OTP with anyone.",
            "Do not share OTP/PIN/CVV.",
            "Never share Card no./CVV/OTP with anyone.",
            "Don't disclose your One Time Password to callers.",
            "The bank never asks for your OTP.",
            "Never share your verification code.",
            "Never share OTP. Not you? Call 18000000000."
        )
        for (footer in footers) {
            val body = "Rs.500.00 debited from A/c XX1234 on 20-Dec-26. $footer"
            assertNotNull(body, read(body))
        }
    }

    @Test
    fun `a shop whose name contains the letters is not a code`() {
        assertEquals(50_000L, read("Rs.500.00 spent on card XX1234 at HOTPOINT on 20-Dec-26")?.amount)
    }

    @Test
    fun `a message carrying a code is dropped`() {
        val bodies = listOf(
            "123456 is the OTP for your txn of Rs.500.00 on card XX1234. Do not share it.",
            "OTP for your payment of Rs.500.00 sent to TEST SHOP is 123456. Never share OTP.",
            "OTP123456 for Rs.500.00 debited from A/c XX1234",
            "Your One-Time Password for Rs.500 to be debited from A/c XX1234 is 123456",
            "Use 123456 to complete your payment of Rs.500.00 sent from A/c XX1234. Never share OTP.",
            "Rs.500.00 spent on card XX1234? Do not share OTP 123456 with anyone.",
            "Do not share your OTP. Enter it to pay Rs.500.00 from A/c XX1234.",
            "Your verification code: 123456. Rs.500.00 sent from A/c XX1234"
        )
        for (body in bodies) {
            assertNull(body, read(body))
            assertEquals(body, true, CodeMessage.carriesCode(body))
        }
    }
}

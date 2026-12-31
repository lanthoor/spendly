package dev.lanthoor.spendly.domain.sms

import dev.lanthoor.spendly.core.model.finance.AccountType
import dev.lanthoor.spendly.domain.model.Account
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Every name and number here is made up. */
class ThreeDigitAccountTest {
    private val time = 1_797_000_000_000L

    private fun read(sender: String, body: String) = checkNotNull(SmsParser.parseBankSms(body, sender, time)) { body }

    private fun account(id: Long, name: String) =
        Account(
            id = id, name = name, type = AccountType.BANK, icon = "icon", color = 0,
            isCustom = true, sortOrder = id.toInt(), createdAt = 0L, modifiedAt = 0L
        )

    private fun match(body: String, vararg names: String): Long? {
        val accounts = names.mapIndexed { index, name -> account(index + 1L, name) }
        return SmsAccountMatcher.resolveAccountId(accounts, read("VM-ICICIB-S", body), "XX", body)
    }

    @Test
    fun `three-digit endings are read from the ways banks mask them`() {
        val messages = listOf(
            "VM-ICICIB-S" to "ICICI Bank Acct XX280 debited for Rs 80.00 on 20-Dec-26; Test Shop credited.",
            "VM-CANBNK-S" to "Dear Customer, Acct XXX280 Dr. INR 80.00 on 20/12/26 to TEST SHOP; UPI: 1",
            "VM-HDFCBK-S" to "Rs.80.00 debited from A/c **280 on 20-Dec-26",
            "VM-HDFCBK-S" to "Rs.80.00 spent on HDFC Bank Card ending 280 at TEST SHOP.",
            "VM-KOTAKB-S" to "Sent Rs.80.00 from Kotak Bank A/c X280 to TEST SHOP on 20-12-26",
            "VM-UNIONB-S" to "Union Bank of India A/c*280 Dr Rs80.00 on 20-12-26 by MB 1 TEST SHOP, Bal Rs1",
            "VM-AUBANK-S" to "INR 80.00 spent at TEST SHOP on AU Bank Credit Card x280 20-12-26",
            "VM-SBICRD-S" to "Rs.80.00 spent on your SBI Credit Card ending with 280 at TEST SHOP on 20/12/26."
        )
        for ((sender, body) in messages) assertEquals(body, "280", read(sender, body).accountHint)
    }

    @Test
    fun `a three-digit ending picks the one account ending in it`() {
        val body = "Rs.80.00 debited from Acct XX280 on 20-Dec-26"
        assertEquals(2L, match(body, "Salary 2801", "Savings XX280"))
        assertEquals(2L, match(body, "Salary 9999", "Savings 50100 4280"))
    }

    @Test
    fun `a three-digit ending that fits two accounts picks neither`() {
        val body = "Rs.80.00 debited from Acct XX280 on 20-Dec-26"
        val first = "First 1280"
        // The same choice as with no ending at all, here by account type and order
        assertEquals(1L, match(body, "Cash", first, "Second 9280"))
    }

    @Test
    fun `a number that only contains the three digits does not match`() {
        val accounts = listOf(account(1, "Wallet 2809").copy(type = AccountType.CASH))
        val parsed = read("VM-ICICIB-S", "Rs.80.00 debited from XX280")

        assertNull(SmsAccountMatcher.resolveAccountId(accounts, parsed.copy(accountHint = "280"), "XX", "debited"))
    }

    @Test
    fun `three digits do not make two payments look like one`() {
        val parsed = read("VM-ICICIB-S", "Rs.80.00 debited from Acct XX280 on 20-Dec-26")
        val detector = SmsDuplicateDetector()
        detector.markSeen(SmsFingerprintFactory.create("ICICIB", "first", time, parsed))

        assertNull(detector.findDuplicateReason(SmsFingerprintFactory.create("ICICIB", "second", time, parsed)))
    }
}

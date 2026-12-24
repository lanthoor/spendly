package dev.lanthoor.spendly.utils

import dev.lanthoor.spendly.core.model.finance.TransactionType
import dev.lanthoor.spendly.testing.income
import dev.lanthoor.spendly.testing.smsExpense
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.GregorianCalendar

/** The layouts follow published parsers. Every name and number here is made up. */
class BankFormatsTest {
    private val received = GregorianCalendar(2026, Calendar.DECEMBER, 22, 10, 30).timeInMillis
    private val sent = GregorianCalendar(2026, Calendar.DECEMBER, 20, 10, 30).timeInMillis

    private fun check(
        sender: String,
        body: String,
        amount: Long,
        account: String?,
        merchant: String?,
        type: TransactionType = TransactionType.EXPENSE,
        date: Long = sent
    ) {
        val parsed = checkNotNull(SmsParser.parseBankSms(body, sender, received)) { body }
        assertEquals(body, amount, parsed.amount)
        assertEquals(body, type, parsed.transactionType)
        assertEquals(body, account, parsed.accountHint)
        assertEquals(body, merchant, parsed.merchantName)
        assertEquals(body, date, parsed.date)
    }

    @Test
    fun `an SBI UPI payment is read, with or without Rs before the amount`() {
        for (amount in listOf("750.0", "Rs.750.0", "INR 750.0")) {
            check(
                "VM-SBIUPI-S",
                "Dear UPI user A/C X1234 debited by $amount on date 20Dec26 trf to TEST SHOP Refno 111122223333. -SBI",
                75_000, "1234", "TEST SHOP"
            )
        }
    }

    @Test
    fun `an SBI Card spend is read`() {
        check(
            "VM-SBICRD-S",
            "Rs.470.00 spent on your SBI Credit Card ending 1234 at TEST-MART 24 on 20/12/26.",
            47_000, "1234", "TEST-MART 24"
        )
        check(
            "VM-SBICRD-S",
            "Rs.470.00 spent on your SBI Credit Card ending with 1234 on 20/12/26.",
            47_000, "1234", null
        )
    }

    @Test
    fun `ICICI UPI messages name who was paid and who paid`() {
        check(
            "VM-ICICIB-S",
            "ICICI Bank Acct XX280 debited for Rs 598.10 on 20-Dec-26; Test Pizza credited. UPI:111122223333.",
            59_810, null, "Test Pizza"
        )
        check(
            "VM-ICICIB-S",
            "Dear Customer, Acct XX280 is credited with Rs 2100.00 on 20-Dec-26 from ASHA TEST. UPI:111122223333-ICICI Bank.",
            210_000, null, "ASHA TEST", TransactionType.INCOME
        )
    }

    @Test
    fun `an Axis card spend names the shop, on one line or several`() {
        val words = "Spent INR 500 using Axis Bank Credit Card no. XX1234 on 20-12-26 10:30:00 IST at TEST CAFE 9."
        for (body in listOf("$words Avl limit INR 1000", words.replace(" on ", "\non ").replace(" at ", "\nat "))) {
            check("VM-AXSBKT-S", body, 50_000, "1234", "TEST CAFE 9")
        }
    }

    @Test
    fun `a Kotak UPI payment is read`() {
        check(
            "VM-KOTAKB-S",
            "Sent Rs.750 from Kotak Bank A/c X1234 to testshop@upi on 20-12-26.",
            75_000, "1234", "testshop@upi"
        )
        check(
            "VM-KOTAKB-S",
            "Sent Rs. 750.50 from Kotak Bank A/c XX1234 to Mr Test Person on 20-12-26.",
            75_050, "1234", "Mr Test Person"
        )
    }

    @Test
    fun `PNB UPI payments and receipts are read`() {
        check(
            "VM-PNBSMS-S",
            "A/c X0298 debited INR 141.50 Dt 20-12-26 10:30:00 to TEST PERSON thru UPI:111122223333.Bal INR 263.50 -PNB",
            14_150, "0298", "TEST PERSON"
        )
        check(
            "VM-PNBSMS-S",
            "A/c X0298 credited for INR 593.00 on 20-12-26 10:30:00 by TEST PERSON thru UPI.AvlBal INR 856.50 -PNB",
            59_300, "0298", "TEST PERSON", TransactionType.INCOME
        )
    }

    @Test
    fun `an AU card spend is read`() {
        check(
            "VM-AUBANK-S",
            "INR 250.00 spent at TEST STORE on AU Bank Credit Card x1234 20-12-26 10:30:00.",
            25_000, "1234", "TEST STORE"
        )
    }

    @Test
    fun `messages without these layouts are read as before`() {
        for (sender in listOf("VM-PNBSMS-S", "VM-AUBANK-S", "VM-KOTAKB-S", "VM-SBICRD-S")) {
            check(sender, "Rs.300.00 debited from A/c XX1234 at CORNER on 20-Dec-26", 30_000, "1234", "CORNER")
        }
    }

    @Test
    fun `a saved message matches the same message found again, whichever bank read it`() {
        val body = "ICICI Bank Acct XX280 debited for Rs 598.10 on 20-Dec-26; Test Pizza credited. UPI:111122223333."
        val detector = SmsDuplicateDetector()
        detector.preload(
            SmsFingerprintPreload.fromExpenses(listOf(smsExpense(1).copy(smsBody = body, smsTimestamp = sent)))
        )
        val found = SmsFingerprintFactory.create(
            sender = "VM-ICICIB-S",
            body = body,
            timestamp = sent + 2_000,
            parsed = SmsParser.parseBankSms(body, "VM-ICICIB-S", sent + 2_000)
        )
        assertTrue(detector.findDuplicateReason(found) != null)
        assertTrue(SmsParser.readings("Your OTP is 123456", sent).isEmpty())
    }

    @Test
    fun `a saved income matches too, and records without a message are left out`() {
        val body = "A/c X0298 credited for INR 593.00 on 20-12-26 10:30:00 by TEST PERSON thru UPI."
        val saved = income(1, 59_300).copy(smsBody = body, smsTimestamp = sent)
        val without = listOf(saved.copy(smsBody = null), saved.copy(smsTimestamp = null))
        assertTrue(SmsFingerprintPreload.fromIncome(without).isEmpty())
        val expense = smsExpense(1).copy(smsBody = body, smsTimestamp = sent)
        assertTrue(
            SmsFingerprintPreload.fromExpenses(
                listOf(expense.copy(smsBody = null), expense.copy(smsTimestamp = null))
            ).isEmpty()
        )
        assertTrue(SmsFingerprintPreload.fromIncome(listOf(saved)).isNotEmpty())
        // A message nothing can read is still remembered
        assertEquals(1, SmsFingerprintPreload.fromIncome(listOf(saved.copy(smsBody = "Hello"))).size)
    }

    @Test
    fun `a plain message gets the bank's own description`() {
        val names = mapOf(
            "VM-PNBSMS-S" to "PNB", "VM-AUBANK-S" to "AU", "VM-AXSBKT-S" to "Axis",
            "VM-KOTAKB-S" to "Kotak", "VM-SBICRD-S" to "SBI", "VM-ICICIB-S" to "ICICI"
        )
        for ((sender, name) in names) {
            val debit = SmsParser.parseBankSms("Rs.300.00 debited", sender, received)
            val credit = SmsParser.parseBankSms("Rs.300.00 credited", sender, received)
            assertEquals("$name Debit Transaction", debit?.description)
            assertEquals("$name Credit Transaction", credit?.description)
            assertEquals(received, debit?.date)
        }
    }
}

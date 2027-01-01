package dev.lanthoor.spendly.domain.sms

import dev.lanthoor.spendly.core.model.finance.TransactionType
import dev.lanthoor.spendly.testing.income
import dev.lanthoor.spendly.testing.smsExpense
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.OffsetDateTime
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
            59_810, "280", "Test Pizza"
        )
        check(
            "VM-ICICIB-S",
            "Dear Customer, Acct XX280 is credited with Rs 2100.00 on 20-Dec-26 from ASHA TEST. UPI:111122223333-ICICI Bank.",
            210_000, "280", "ASHA TEST", TransactionType.INCOME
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

    @Test
    fun `an HDFC transfer names who was paid, on one line or several`() {
        for (gap in listOf(" ", "\n")) {
            check(
                "VM-HDFCBK-S",
                listOf("Sent Rs.450.00", "From HDFC Bank A/C *1234", "To TEST CAFE", "On 20/12/26", "Ref 111122223333")
                    .joinToString(gap),
                45_000, "1234", "TEST CAFE"
            )
        }
    }

    @Test
    fun `an HDFC card spend is read with its card digits`() {
        check(
            "VM-HDFCBK-S",
            "Spent Rs.572.25 On HDFC Bank Card 1234 At ..TEST STORE On 2026-12-20:08:26:20.Not You?",
            57_225, "1234", "TEST STORE", date = OffsetDateTime.parse("2026-12-20T08:26:20+05:30").toInstant().toEpochMilli()
        )
    }

    @Test
    fun `an HDFC card date that does not exist leaves the time the message came`() {
        check(
            "VM-HDFCBK-S",
            "Spent Rs.572.25 On HDFC Bank Card 1234 At ..TEST STORE On 2026-13-20:08:26:20.Not You?",
            57_225, "1234", "TEST STORE", date = received
        )
    }

    @Test
    fun `an HDFC deduction is read, but not one still to come`() {
        check(
            "VM-HDFCBK-S",
            "Rs.199.00 deducted from HDFC Bank A/C x1234 towards Test Streaming UMRN HDFC0000000000000000",
            19_900, "1234", "Test Streaming", date = received
        )
        for (notice in listOf("will be deducted", "will be auto-deducted", "is to be deducted")) {
            val body = "Rs.199.00 $notice from A/C x1234 towards Test Streaming"
            assertNull(body, SmsParser.parseBankSms(body, "VM-HDFCBK-S", received))
        }
    }

    @Test
    fun `an HDFC debit is still read when it mentions a deduction to come`() {
        check(
            "VM-HDFCBK-S",
            "Rs.500.00 debited from A/c **1234 to save, interest will be deducted later",
            50_000, "1234", null, date = received
        )
    }

    @Test
    fun `money received at Federal Bank is income`() {
        check(
            "VM-FEDBNK-S",
            "Asha, you've received INR 10,509.09 in your Account XXXXXXXX1234. Woohoo! " +
                "It was sent by TEST SENDER on December 20, 2026. -Federal Bank",
            1_050_909, "1234", "TEST SENDER", TransactionType.INCOME, date = received
        )
        check(
            "VM-FEDBNK-S",
            "Asha, you've received INR 80.00 in your Account XXXXXXXX1234. It was sent by 0000 on December 20, 2026.",
            8_000, "1234", null, TransactionType.INCOME, date = received
        )
    }

    @Test
    fun `money someone else received from a Federal Bank account is an expense`() {
        check(
            "VM-FEDBNK-S",
            "Test Fund has received Rs 1000.00 from your A/c 1234 via NEFT on 20-12-2026 06:50:32. -Federal Bank",
            100_000, "1234", "Test Fund"
        )
    }

    @Test
    fun `Federal Bank debits name the payee and keep the year of the date`() {
        check(
            "VM-FEDBNK-S",
            "Rs 150.00 debited via UPI on 20-12-2026 10:30:25 to VPA test.shop@okbank.Ref No 111122223333.",
            15_000, null, "test.shop@okbank"
        )
        check(
            "VM-FEDBNK-S",
            "Debited Rs 99.00 from a/c X1234 on 20DEC2026 12:34 via UPI to sampleshop@o. Ref 111122223333.",
            9_900, "1234", "sampleshop@o"
        )
    }

    @Test
    fun `Canara Bank payments are read`() {
        check(
            "VM-CANBNK-S",
            "Rs.23.00 paid thru A/C XX1234 on 20-12-26 16:41:00 to TEST BUS, UPI Ref 111122223333.-Canara Bank",
            2_300, "1234", "TEST BUS"
        )
        check(
            "VM-CANBNK-S",
            "Dear Customer, Acct XXX123 Dr. INR 260.00 on 20/12/26 to M. K. STORES; UPI: 111122223333-CanaraBank",
            26_000, "123", "M. K. STORES"
        )
        check(
            "VM-CANBNK-S",
            "A/c XX1234 Cr INR 2,500.00 on 20/12/26 from TEST EMPLOYER; NEFT: N000000000000000-CanaraBank",
            250_000, "1234", "TEST EMPLOYER", TransactionType.INCOME
        )
        check(
            "VM-CANBNK-S",
            "An amount of INR 1,000.00 has been credited to XXXX1234 on 20/12/2026 towards RTGS by " +
                "Sender TEST TRADERS, IFSC TEST0000000- Canara Bank",
            100_000, "1234", "TEST TRADERS", TransactionType.INCOME
        )
    }

    @Test
    fun `a Canara Bank offer is not a transaction`() {
        val offer = "Get Cr INR 500.00 cashback on your first UPI payment. T&C apply.-Canara Bank"
        assertNull(SmsParser.parseBankSms(offer, "VM-CANBNK-S", received))
    }

    @Test
    fun `Bank of Baroda debits and transfers are read`() {
        check(
            "VM-BOBSMS-S",
            "Rs.80.00 Dr. from A/C XXXXXX1234 and Cr. to test@upi. Ref:111122223333 -Bank of Baroda",
            8_000, "1234", "test@upi", date = received
        )
        check(
            "VM-BOBSMS-S",
            "Rs.80.00 Dr. from A/c XX991234 on 20-12-2026. AvlBal:Rs1234.56. Ref:111122223333 -Bank of Baroda",
            8_000, "1234", null
        )
        check(
            "VM-BOBSMS-S",
            "Rs.29 transferred from A/c ...1234 to:Test Person. Total Bal:Rs.100.00CR. -Bank of Baroda",
            2_900, "1234", "Test Person", date = received
        )
    }

    @Test
    fun `a Bank of Baroda message that does not say which way the money went is left alone`() {
        val body = "Rs.500.00 Cr. to test@upi A/c XX1234 on 20-12-2026. Ref:111122223333 -Bank of Baroda"
        assertNull(SmsParser.parseBankSms(body, "VM-BOBSMS-S", received))
    }

    @Test
    fun `Union Bank debits and credits are read`() {
        check(
            "VM-UNIONB-S",
            "Union Bank of India A/c*1234 Dr Rs166.00 on 20-12-26 21:26 by MB 6600000000 TEST STORE, Bal Rs137.57",
            16_600, "1234", "TEST STORE"
        )
        check(
            "VM-UNIONB-S",
            "Union Bank of India A/c*1234 Cr Rs500.00 on 20-12-26 10:05 by MB 6600000001 TEST SENDER, Bal Rs637.57",
            50_000, "1234", "TEST SENDER", TransactionType.INCOME
        )
        check(
            "VM-UNIONB-S",
            "A/c *1234 Debited for Rs:750.00 on 20-12-2026 18:28:02 by Mob Bk Avl Bal Rs:12345.67",
            75_000, "1234", null
        )
    }

    @Test
    fun `IndusInd payments name who comes after towards`() {
        check(
            "VM-INDUSB-S",
            "A/c *XX1234 debited by Rs 1234.00 towards test.shop@icici. RRN: 111122223333. -IndusInd Bank",
            123_400, "1234", "test.shop@icici", date = received
        )
        check(
            "VM-INDUSB-S",
            "INR 101.53 debited from your A/C 201***991234 towards Debit Card Purchase. Avl BAL INR 400.20",
            10_153, "1234", "Debit Card Purchase", date = received
        )
        check(
            "VM-INDUSB-S",
            "Your IndusInd Account 20XXXXX1234 has been debited for INR 6440 towards IMPS/111122223333.",
            644_000, "1234", null, date = received
        )
    }

    @Test
    fun `IDFC FIRST payments name the payee`() {
        check(
            "VM-IDFCFB-S",
            "Your A/c XX1234 debited by Rs. 1,172.06 on 20/12/26; TEST TRAVELS credited. RRN 111122223333.",
            117_206, "1234", "TEST TRAVELS"
        )
        check(
            "VM-IDFCFB-S",
            "Your A/c XX1234 is debited by INR 68.00 on 20/12/26 towards Test Gas. New Bal :INR 5000.00",
            6_800, "1234", "Test Gas"
        )
    }

    @Test
    fun `an IDFC FIRST spend abroad is not recorded as the limit left`() {
        val body = "EUR 500.00 spent on your IDFC FIRST Bank Credit Card ending XX1234 at TEST SHOP " +
            "Avbl Limit: INR 4074.10"
        assertNull(SmsParser.parseBankSms(body, "VM-IDFCFB-S", received))
    }
}

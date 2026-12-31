package dev.lanthoor.spendly.domain.sms

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

import dev.lanthoor.spendly.core.model.finance.TransactionType

class SmsDuplicateDetectorTest {

    @Test
    fun `same sender body timestamp is strict duplicate`() {
        val detector = SmsDuplicateDetector()
        val timestamp = 1_700_000_000_000L
        val parsed = parsed(10000L, TransactionType.EXPENSE, "1234", "amazon")

        val first = SmsFingerprintFactory.create("HDFCBK", "Rs 100 debited", timestamp, parsed)
        val second = SmsFingerprintFactory.create("HDFCBK", "Rs 100 debited", timestamp, parsed)

        detector.markSeen(first)

        assertEquals(SmsDuplicateDetector.DuplicateReason.STRICT, detector.findDuplicateReason(second))
    }

    @Test
    fun `the same text sent again minutes later is a second payment`() {
        val detector = SmsDuplicateDetector()
        val firstTime = 1_700_000_000_000L
        val secondTime = firstTime + 2 * 60 * 1000L
        val parsed = parsed(10000L, TransactionType.EXPENSE, "1234", "amazon")

        val first = SmsFingerprintFactory.create("AXISBK", "Rs 100 debited", firstTime, parsed)
        val second = SmsFingerprintFactory.create("AXISBK", "Rs 100 debited", secondTime, parsed)

        detector.markSeen(first)

        assertNull(detector.findDuplicateReason(second))
    }

    @Test
    fun `same amount type but different merchant is not duplicate`() {
        val detector = SmsDuplicateDetector()
        val timestamp = 1_700_000_000_000L
        val parsedA = parsed(10000L, TransactionType.EXPENSE, "1234", "amazon")
        val parsedB = parsed(10000L, TransactionType.EXPENSE, "1234", "flipkart")

        val first = SmsFingerprintFactory.create("HDFCBK", "Rs 100 debited at AMAZON", timestamp, parsedA)
        val second = SmsFingerprintFactory.create("HDFCBK", "Rs 100 debited at FLIPKART", timestamp, parsedB)

        detector.markSeen(first)

        assertNull(detector.findDuplicateReason(second))
    }

    @Test
    fun `same semantic fields in window is semantic duplicate`() {
        val detector = SmsDuplicateDetector()
        val firstTime = 1_700_000_000_000L
        val secondTime = firstTime + 3 * 60 * 1000L
        val firstParsed = parsed(25000L, TransactionType.EXPENSE, "1234", "zomato")
        val secondParsed = parsed(25000L, TransactionType.EXPENSE, "1234", "zomato")

        val first = SmsFingerprintFactory.create("ICICIB", "UPI txn id 123", firstTime, firstParsed)
        val second = SmsFingerprintFactory.create("ICICIB", "Payment alert, txn 456", secondTime, secondParsed)

        detector.markSeen(first)

        assertEquals(SmsDuplicateDetector.DuplicateReason.SEMANTIC, detector.findDuplicateReason(second))
    }

    @Test
    fun `same semantic fields with different sender is not duplicate`() {
        val detector = SmsDuplicateDetector()
        val firstTime = 1_700_000_000_000L
        val secondTime = firstTime + 3 * 60 * 1000L
        val firstParsed = parsed(25000L, TransactionType.EXPENSE, "1234", "zomato")
        val secondParsed = parsed(25000L, TransactionType.EXPENSE, "1234", "zomato")

        val first = SmsFingerprintFactory.create("ICICIB", "UPI txn id 123", firstTime, firstParsed)
        val second = SmsFingerprintFactory.create("HDFCBK", "Payment alert, txn 456", secondTime, secondParsed)

        detector.markSeen(first)

        assertNull(detector.findDuplicateReason(second))
    }

    @Test
    fun `same merchant and amount far apart in time is not duplicate`() {
        val detector = SmsDuplicateDetector()
        val firstTime = 1_700_000_000_000L
        val secondTime = firstTime + 45 * 60 * 1000L
        val parsed = parsed(20000L, TransactionType.EXPENSE, "1234", "swiggy")

        val first = SmsFingerprintFactory.create("ICICIB", "Rs 200 debited", firstTime, parsed)
        val second = SmsFingerprintFactory.create("ICICIB", "Rs 200 debited", secondTime, parsed)

        detector.markSeen(first)

        assertNull(detector.findDuplicateReason(second))
    }

    @Test
    fun `body casing and spacing variations still dedup`() {
        val detector = SmsDuplicateDetector()
        val timestamp = 1_700_000_000_000L
        val parsed = parsed(10000L, TransactionType.EXPENSE, "1234", "amazon")

        val first = SmsFingerprintFactory.create("HDFCBK", "Rs 100    debited", timestamp, parsed)
        val second = SmsFingerprintFactory.create("hdfcbk", "  rs 100 debited  ", timestamp, parsed)

        detector.markSeen(first)

        assertEquals(SmsDuplicateDetector.DuplicateReason.STRICT, detector.findDuplicateReason(second))

    }

    @Test
    fun `senderless preload can still match semantic duplicate in window`() {
        val detector = SmsDuplicateDetector()
        val firstTime = 1_700_000_000_000L
        val secondTime = firstTime + 3 * 60 * 1000L
        val firstParsed = parsed(25000L, TransactionType.EXPENSE, "1234", "zomato")
        val secondParsed = parsed(25000L, TransactionType.EXPENSE, "1234", "zomato")

        val existingDbFingerprint = SmsFingerprintFactory.create(null, "UPI txn id 123", firstTime, firstParsed)
        val incoming = SmsFingerprintFactory.create("ICICIB", "Payment alert, txn 456", secondTime, secondParsed)

        detector.markSeen(existingDbFingerprint)

        assertEquals(SmsDuplicateDetector.DuplicateReason.SEMANTIC, detector.findDuplicateReason(incoming))
    }

    @Test
    fun `a payment the bank and the payment app both report is kept once`() {
        val detector = SmsDuplicateDetector()
        val time = 1_700_000_000_000L
        val bank = parsed(8000L, TransactionType.EXPENSE, "1234", null)
        val app = parsed(8000L, TransactionType.EXPENSE, null, "test cafe")

        detector.markSeen(
            SmsFingerprintFactory.create(
                "HDFCBK", "Rs 80 debited. UPI Ref No 111122223333", time, bank
            )
        )

        val again = SmsFingerprintFactory.create(
            "PHONPE", "Rs 80 paid to Test Cafe. UPI:111122223333", time + 60 * 60 * 1000L, app
        )
        assertEquals(SmsDuplicateDetector.DuplicateReason.SEMANTIC, detector.findDuplicateReason(again))
    }

    @Test
    fun `the same reference does not join two different transactions`() {
        val detector = SmsDuplicateDetector()
        val time = 1_700_000_000_000L
        val debit = parsed(8000L, TransactionType.EXPENSE, "1234", null)
        val credit = parsed(8000L, TransactionType.INCOME, "5678", null)
        detector.markSeen(SmsFingerprintFactory.create("HDFCBK", "debited Ref 111122223333", time, debit))

        val other = SmsFingerprintFactory.create("SBIUPI", "credited Ref 111122223333", time, credit)
        val muchLater = SmsFingerprintFactory.create(
            "PHONPE", "paid Ref 111122223333", time + 2 * SmsDuplicateDetector.REFERENCE_WINDOW_MS, debit
        )
        assertNull(detector.findDuplicateReason(other))
        assertNull(detector.findDuplicateReason(muchLater))
    }

    @Test
    fun `two payments a bank words alike are both kept`() {
        val detector = SmsDuplicateDetector()
        val time = 1_700_000_000_000L
        val parsed = parsed(2000L, TransactionType.EXPENSE, "1234", "test cafe")
        detector.markSeen(
            SmsFingerprintFactory.create("HDFCBK", "Rs 20 at Test Cafe. Bal Rs 980.00", time, parsed)
        )

        val second = SmsFingerprintFactory.create(
            "HDFCBK", "Rs 20 at Test Cafe. Bal Rs 960.00", time + 2 * 60 * 1000L, parsed
        )
        assertNull(detector.findDuplicateReason(second))
    }

    private fun parsed(
        amount: Long,
        type: TransactionType,
        accountHint: String?,
        merchant: String?
    ): ParsedTransaction {
        return ParsedTransaction(
            amount = amount,
            transactionType = type,
            date = 1_700_000_000_000L,
            description = merchant ?: "Bank Transaction (SMS)",
            accountHint = accountHint,
            merchantName = merchant,
            confidence = 1.0f
        )
    }
}

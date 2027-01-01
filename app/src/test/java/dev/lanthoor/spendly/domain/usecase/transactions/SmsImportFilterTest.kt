package dev.lanthoor.spendly.domain.usecase.transactions

import dev.lanthoor.spendly.data.local.dao.ImportedSmsDao
import dev.lanthoor.spendly.data.local.entities.ImportedSmsEntity
import dev.lanthoor.spendly.data.repository.ImportedSmsRepositoryImpl
import dev.lanthoor.spendly.domain.model.Expense
import dev.lanthoor.spendly.domain.model.Income
import dev.lanthoor.spendly.core.model.finance.IncomeSource
import dev.lanthoor.spendly.domain.sms.SmsParser
import dev.lanthoor.spendly.testing.unused
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which messages become transactions, across the live message and the inbox scan. */
class SmsImportFilterTest {
    private val records = mutableListOf<ImportedSmsEntity>()
    private val repository = ImportedSmsRepositoryImpl(
        object : ImportedSmsDao by unused() {
            override suspend fun insert(sms: ImportedSmsEntity): Long {
                records += sms
                return records.size.toLong()
            }
            override suspend fun getByBodyHash(bodyHash: String) = records.filter { it.bodyHash == bodyHash }
        }
    )

    private val sentAt = 1_790_000_000_000L
    private val payment = "Rs.50.00 debited from HDFC Bank A/c XX1234 on 25-12-26 to Test Cafe. UPI Ref 111122223333"
    private val plain = "Rs.20.00 debited from HDFC Bank A/c XX1234 to Test Tea Stall."

    /** One run of the worker or the scan: true when the message became a transaction. */
    private fun SmsImportFilter.read(
        body: String,
        sent: Long? = sentAt,
        received: Long? = null,
        sender: String = "VM-HDFCBK"
    ): Boolean = runBlocking {
        val parsed = checkNotNull(SmsParser.parseBankSms(body, sender, sent ?: received!!)) { body }
        var saved = false
        val result = import(sender, body, sent, received, parsed) { saved = true }
        assertEquals(result, saved)
        result
    }

    private fun run() = SmsImportFilter(repository)

    private fun saved(body: String, at: Long) = Expense(
        id = 1, amount = 5000, categoryId = null, accountId = 1, date = at, description = "Edited by hand",
        createdAt = at, modifiedAt = at, smsBody = body, smsTimestamp = at
    )

    @Test
    fun `scanning twice adds a message once`() {
        assertTrue(run().read(payment, received = sentAt + 3000))
        assertFalse(run().read(payment, received = sentAt + 3000))
    }

    @Test
    fun `a scan skips a message saved as it arrived, however late it reached the phone`() {
        assertTrue(run().read(payment))

        assertFalse(run().read(payment, received = sentAt + 3 * 60 * 60 * 1000L, sender = "AD-HDFCBK"))
    }

    @Test
    fun `a message whose transaction was deleted is not added again`() {
        assertTrue(run().read(plain))

        // Nothing is preloaded, as the transaction is gone
        assertFalse(run().read(plain, received = sentAt + 1000))
    }

    @Test
    fun `an edited transaction does not bring its message back`() {
        assertTrue(run().read(payment))
        val scan = run().apply { preload(listOf(saved(payment, sentAt).copy(amount = 1)), emptyList()) }

        assertFalse(scan.read(payment))
    }

    @Test
    fun `two payments of the same amount to the same place are both kept`() {
        val scan = run()

        assertTrue(scan.read(plain))
        assertTrue(scan.read(plain, sent = sentAt + 2 * 60 * 1000L))
        assertTrue(run().read(plain, sent = sentAt + 4 * 60 * 1000L))
        assertFalse(run().read(plain, sent = sentAt + 2 * 60 * 1000L))
    }

    @Test
    fun `a second payment is kept when the first was saved before the record of messages`() {
        val scan = run().apply { preload(listOf(saved(plain, sentAt)), emptyList()) }

        assertTrue(scan.read(plain, sent = sentAt + 2 * 60 * 1000L))
    }

    @Test
    fun `a record from before matches the time the message was sent or received`() {
        records += ImportedSmsEntity(bodyHash = hash(plain), sender = null, sentAt = sentAt)

        assertFalse(run().read(plain, sent = sentAt, received = sentAt + 90_000))
        assertFalse(run().read(plain, sent = sentAt - 90_000, received = sentAt))
        assertTrue(run().read(plain, sent = sentAt + 90_000, received = sentAt + 91_000))
    }

    @Test
    fun `without the sending time, a message received soon after it was sent is the same one`() {
        assertTrue(run().read(plain))

        assertFalse(run().read(plain, sent = null, received = sentAt + 20_000))
        assertTrue(run().read(plain, sent = null, received = sentAt + 5 * 60 * 1000L))
    }

    @Test
    fun `the same text from another sender is another message`() {
        assertTrue(run().read(plain))

        assertTrue(run().read(plain, sender = "VM-ICICIB"))
    }

    @Test
    fun `a second report of a payment is remembered, so deleting the payment does not bring it back`() {
        val other = "Sent Rs.50.00 From HDFC Bank A/C *1234 To Test Cafe On 25/12 Ref 111122223333"
        val scan = run()
        assertTrue(scan.read(payment))
        assertFalse(scan.read(other, sent = sentAt + 30_000))

        assertFalse(run().read(other, sent = sentAt + 30_000))
    }

    @Test
    fun `a saved income is preloaded too`() {
        val body = "Rs.500.00 credited to HDFC Bank A/c XX1234 from Test Payer. UPI Ref 444455556666"
        val income = Income(
            id = 1, amount = 50_000, categoryId = null, source = IncomeSource.OTHER, accountId = 1, date = sentAt,
            description = "Pay", isRecurring = false, linkedExpenseId = null, createdAt = 1, modifiedAt = 1,
            smsBody = body, smsTimestamp = sentAt
        )
        val scan = run().apply { preload(emptyList(), listOf(income)) }

        assertFalse(scan.read(body))
    }

    @Test
    fun `a card alert saved under the day it arrived is not added again now its date is read`() {
        val card = "Spent Rs.572.25 On HDFC Bank Card 1234 At ..TEST STORE On 2026-09-01:08:26:20.Not You?"
        // Saved before the record of messages, so only the transaction can stop it
        val scan = run().apply { preload(listOf(saved(card, sentAt)), emptyList()) }

        assertFalse(scan.read(card))
    }

    private fun hash(body: String) = dev.lanthoor.spendly.data.local.SmsBodyHash.of(body)
}

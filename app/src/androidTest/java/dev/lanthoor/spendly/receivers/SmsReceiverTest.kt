package dev.lanthoor.spendly.receivers

import android.content.Context
import android.content.Intent
import android.provider.Telephony
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.WorkManager
import dagger.hilt.android.EntryPointAccessors
import dev.lanthoor.spendly.workers.SmsTransactionCreationWorker
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SmsReceiverTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val preferences =
        EntryPointAccessors.fromApplication(context, SmsReceiver.Dependencies::class.java)
            .incomingSmsHandler()
            .preferences

    @Test
    fun onReceive_queuesOnlyBankTransactionsWhileReadingIsOn() = runBlocking {
        val wasReading = preferences.getSmsAutoDetectionEnabled().first()
        val before = queued()
        try {
            preferences.setSmsAutoDetectionEnabled(false)
            receive(TRANSACTION)
            Thread.sleep(SETTLE_MS)
            assertEquals(before, queued())

            preferences.setSmsAutoDetectionEnabled(true)
            receive("See you at dinner")
            Thread.sleep(SETTLE_MS)
            assertEquals(before, queued())

            receive(TRANSACTION, sender = "VM-SHOPPY-S")
            Thread.sleep(SETTLE_MS)
            assertEquals(before, queued())

            receive(TRANSACTION)
            Thread.sleep(SETTLE_MS)
            assertEquals(before + 1, queued())
        } finally {
            preferences.setSmsAutoDetectionEnabled(wasReading)
        }
    }

    private fun queued(): Int = WorkManager.getInstance(context)
        .getWorkInfosByTag(SmsTransactionCreationWorker::class.java.name)
        .get()
        .size

    private fun receive(body: String, sender: String = "VM-HDFCBK-S") {
        val intent = Intent(Telephony.Sms.Intents.SMS_RECEIVED_ACTION)
            .putExtra("pdus", arrayOf<Any>(deliverPdu(sender, body)))
            .putExtra("format", "3gpp")
        SmsReceiver().onReceive(context, intent)
    }

    /** A single-part SMS-DELIVER message with a UCS-2 body of up to 70 characters. */
    private fun deliverPdu(sender: String, body: String): ByteArray {
        val text = body.toByteArray(Charsets.UTF_16BE)
        return ByteArrayOutputStream().apply {
            // No service centre, SMS-DELIVER, then the sender as a name: its length in half bytes
            val name = packSevenBit(sender)
            write(byteArrayOf(0x00, 0x04, ((sender.length * 7 + 3) / 4).toByte(), 0xD0.toByte()))
            write(name)
            // Protocol, UCS-2 coding and the time it was sent
            write(byteArrayOf(0x00, 0x08, 0x62, 0x21, 0x42, 0x01, 0x00, 0x00, 0x00))
            write(text.size)
            write(text)
        }.toByteArray()
    }

    /** Letters, digits and hyphens have the same codes in the GSM alphabet as in ASCII. */
    private fun packSevenBit(text: String): ByteArray {
        val packed = ByteArray((text.length * 7 + 7) / 8)
        text.forEachIndexed { index, char ->
            val bit = index * 7
            val value = char.code shl (bit % 8)
            packed[bit / 8] = (packed[bit / 8].toInt() or value).toByte()
            if (bit % 8 > 1) packed[bit / 8 + 1] = (value shr 8).toByte()
        }
        return packed
    }

    private companion object {
        const val TRANSACTION = "Rs 500.00 debited from a/c XX1234 to Coffee House"
        const val SETTLE_MS = 2_000L
    }
}

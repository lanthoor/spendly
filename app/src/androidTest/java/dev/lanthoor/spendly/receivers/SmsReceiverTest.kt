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

    private fun receive(body: String) {
        val intent = Intent(Telephony.Sms.Intents.SMS_RECEIVED_ACTION)
            .putExtra("pdus", arrayOf<Any>(deliverPdu(body)))
            .putExtra("format", "3gpp")
        SmsReceiver().onReceive(context, intent)
    }

    /** A single-part SMS-DELIVER message from 5550100, with a UCS-2 body of up to 70 characters. */
    private fun deliverPdu(body: String): ByteArray {
        val text = body.toByteArray(Charsets.UTF_16BE)
        return ByteArrayOutputStream().apply {
            // No service centre, SMS-DELIVER, then the sender's 7 digits as an international number
            write(byteArrayOf(0x00, 0x04, 0x07, 0x91.toByte(), 0x55, 0x05, 0x01, 0xF0.toByte()))
            // Protocol, UCS-2 coding and the time it was sent
            write(byteArrayOf(0x00, 0x08, 0x62, 0x21, 0x42, 0x01, 0x00, 0x00, 0x00))
            write(text.size)
            write(text)
        }.toByteArray()
    }

    private companion object {
        const val TRANSACTION = "Rs 500.00 debited from a/c XX1234 to Coffee House"
        const val SETTLE_MS = 2_000L
    }
}

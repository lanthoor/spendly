package dev.lanthoor.spendly.receivers

import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.provider.Telephony
import androidx.work.WorkRequest
import dev.lanthoor.spendly.testing.FakePreferences
import dev.lanthoor.spendly.workers.SmsTransactionCreationWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmsReceiverTest {

    private val preferences = FakePreferences().apply { readsSms.value = true }
    private val queued = mutableListOf<WorkRequest>()

    @Test
    fun onReceive_bankTransactionInTwoParts_queuesTheWholeMessage() {
        receive(part("Rs 500.00 debited from a/c XX1234 "), part("to Coffee House"))

        val input = queued.single().workSpec.input
        assertEquals(SENDER, input.getString(SmsTransactionCreationWorker.KEY_SENDER))
        assertEquals(
            "Rs 500.00 debited from a/c XX1234 to Coffee House",
            input.getString(SmsTransactionCreationWorker.KEY_BODY)
        )
        assertEquals(TIME, input.getLong(SmsTransactionCreationWorker.KEY_TIMESTAMP, 0L))
    }

    @Test
    fun onReceive_personalMessage_queuesNothing() {
        receive(part("See you at dinner"))

        assertTrue(queued.isEmpty())
    }

    @Test
    fun onReceive_otherBroadcast_queuesNothing() {
        receive(part(TRANSACTION), action = "some.other.ACTION")

        assertTrue(queued.isEmpty())
    }

    @Test
    fun onReceive_nothingToRead_queuesNothing() {
        receive()
        receive(SmsPart(null, TRANSACTION, TIME))
        receive(SmsPart(SENDER, null, TIME))

        assertTrue(queued.isEmpty())
    }

    private fun part(body: String) = SmsPart(SENDER, body, TIME)

    private fun receive(vararg parts: SmsPart, action: String = Telephony.Sms.Intents.SMS_RECEIVED_ACTION) {
        val intent = object : Intent() {
            override fun getAction() = action
        }
        val context = object : ContextWrapper(null) {
            override fun getApplicationContext(): Context = this
        }
        SmsReceiver(
            readParts = { parts.toList() },
            handlerFor = { IncomingSmsHandler(preferences, CoroutineScope(Dispatchers.Unconfined)) },
            enqueue = { _, request -> queued += request }
        ).onReceive(context, intent)
    }

    private companion object {
        const val SENDER = "VM-HDFCBK"
        const val TIME = 1_000L
        const val TRANSACTION = "Rs 500.00 debited from a/c XX1234 to Coffee House"
    }
}

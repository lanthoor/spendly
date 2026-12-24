package dev.lanthoor.spendly.receivers

import dev.lanthoor.spendly.domain.repository.PreferencesRepository
import dev.lanthoor.spendly.testing.FakePreferences
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import org.junit.Assert.assertEquals
import org.junit.Test

class IncomingSmsHandlerTest {

    private val preferences = FakePreferences().apply { readsSms.value = true }

    @Test
    fun handle_bankTransaction_queuesIt() {
        assertEquals(Outcome(queued = 1, done = 1), handle(TRANSACTION))
    }

    @Test
    fun handle_readingOff_queuesNothing() {
        preferences.readsSms.value = false

        assertEquals(Outcome(queued = 0, done = 1), handle(TRANSACTION))
    }

    @Test
    fun handle_unknownSender_queuesNothing() {
        assertEquals(Outcome(queued = 0, done = 1), handle(TRANSACTION, sender = "VM-SHOPPY-S"))
    }

    @Test
    fun handle_personalMessage_queuesNothing() {
        assertEquals(Outcome(queued = 0, done = 1), handle("See you at dinner"))
    }

    @Test
    fun handle_oneTimeCode_queuesNothing() {
        val body = "482913 is your OTP for a payment of Rs 500 sent to a shop"

        assertEquals(Outcome(queued = 0, done = 1), handle(body))
    }

    @Test
    fun handle_settingCannotBeRead_queuesNothing() {
        val broken = object : PreferencesRepository by preferences {
            override fun getSmsAutoDetectionEnabled(): Flow<Boolean> = flow { throw IOException("unreadable") }
        }

        assertEquals(Outcome(queued = 0, done = 1), handle(TRANSACTION, broken))
    }

    @Test
    fun handle_cancelled_queuesNothing() {
        val cancelled = object : PreferencesRepository by preferences {
            override fun getSmsAutoDetectionEnabled(): Flow<Boolean> = flow { throw CancellationException() }
        }

        assertEquals(Outcome(queued = 0, done = 1), handle(TRANSACTION, cancelled))
    }

    private data class Outcome(val queued: Int, val done: Int)

    private fun handle(
        body: String,
        settings: PreferencesRepository = preferences,
        sender: String = "VM-HDFCBK-S"
    ): Outcome {
        var queued = 0
        var done = 0
        IncomingSmsHandler(settings, CoroutineScope(Dispatchers.Unconfined))
            .handle(sender, body, 0L, queue = { queued++ }, done = { done++ })
        return Outcome(queued, done)
    }

    private companion object {
        const val TRANSACTION = "Rs 500.00 debited from a/c XX1234 to Coffee House on 24-12-26"
    }
}

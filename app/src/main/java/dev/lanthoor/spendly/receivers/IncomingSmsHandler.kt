package dev.lanthoor.spendly.receivers

import android.util.Log
import dev.lanthoor.spendly.di.ApplicationScope
import dev.lanthoor.spendly.domain.repository.PreferencesRepository
import dev.lanthoor.spendly.domain.sms.SmsParser
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Decides what happens to an incoming SMS before anything about it is stored.
 *
 * Only a transaction from a sender on the bank list, arriving while "Read bank SMS" is on, goes
 * further. Everything else is dropped here, and nothing about it is saved or logged.
 */
class IncomingSmsHandler @Inject constructor(
    val preferences: PreferencesRepository,
    @param:ApplicationScope private val scope: CoroutineScope
) {

    /**
     * Calls [queue] if the message should become a transaction, and [done] once the decision is made.
     */
    fun handle(sender: String, body: String, timestamp: Long, queue: () -> Unit, done: () -> Unit) {
        scope.launch {
            try {
                if (preferences.getSmsAutoDetectionEnabled().first() &&
                    SmsParser.parseBankSms(body, sender, timestamp) != null
                ) {
                    queue()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Could not handle an incoming SMS", e)
            } finally {
                done()
            }
        }
    }

    private companion object {
        const val TAG = "IncomingSmsHandler"
    }
}

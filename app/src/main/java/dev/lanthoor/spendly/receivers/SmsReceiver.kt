package dev.lanthoor.spendly.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkRequest
import androidx.work.workDataOf
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import dev.lanthoor.spendly.workers.SmsTransactionCreationWorker

/** One part of an incoming SMS. A long message arrives in several. */
data class SmsPart(val sender: String?, val body: String?, val timestamp: Long)

/**
 * BroadcastReceiver that intercepts incoming SMS messages for transaction detection.
 *
 * [IncomingSmsHandler] decides what is kept: only a bank transaction that arrives while "Read bank
 * SMS" is on is handed to [SmsTransactionCreationWorker]. WorkManager writes a worker's input to
 * disk, so nothing may be enqueued before that decision.
 *
 * Android creates this with the default arguments. Unit tests pass their own, because reading the
 * message, Hilt and WorkManager only work on a device.
 */
class SmsReceiver(
    private val readParts: (Intent) -> List<SmsPart> = { intent ->
        Telephony.Sms.Intents.getMessagesFromIntent(intent).orEmpty()
            .map { SmsPart(it.originatingAddress, it.messageBody, it.timestampMillis) }
    },
    private val handlerFor: (Context) -> IncomingSmsHandler = { context ->
        EntryPointAccessors.fromApplication(context, Dependencies::class.java).incomingSmsHandler()
    },
    private val enqueue: (Context, WorkRequest) -> Unit = { context, request ->
        WorkManager.getInstance(context).enqueue(request)
    }
) : BroadcastReceiver() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    fun interface Dependencies {
        fun incomingSmsHandler(): IncomingSmsHandler
    }

    override fun onReceive(context: Context, intent: Intent) {
        // Check if this is an SMS_RECEIVED broadcast
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) {
            return
        }

        // A long SMS (>160 chars) is split into several parts by Android
        val parts = readParts(intent)
        val first = parts.firstOrNull() ?: return
        val sender = first.sender
        val timestamp = first.timestamp
        val fullBody = parts.joinToString("") { it.body ?: "" }

        if (sender == null || fullBody.isBlank()) {
            return
        }

        val appContext = context.applicationContext
        val handler = handlerFor(appContext)
        // Reading the setting takes a moment, so keep the process alive until it is done
        val broadcast = goAsync()

        handler.handle(
            sender = sender,
            body = fullBody,
            timestamp = timestamp,
            queue = {
                val workRequest = OneTimeWorkRequestBuilder<SmsTransactionCreationWorker>()
                    .setInputData(
                        workDataOf(
                            SmsTransactionCreationWorker.KEY_SENDER to sender,
                            SmsTransactionCreationWorker.KEY_BODY to fullBody,
                            SmsTransactionCreationWorker.KEY_TIMESTAMP to timestamp
                        )
                    )
                    .build()
                enqueue(appContext, workRequest)
            },
            // Null when a test calls onReceive itself
            done = { broadcast?.finish() }
        )
    }
}

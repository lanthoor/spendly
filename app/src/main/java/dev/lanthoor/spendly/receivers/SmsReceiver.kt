package dev.lanthoor.spendly.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import dev.lanthoor.spendly.workers.SmsTransactionCreationWorker

/**
 * BroadcastReceiver that intercepts incoming SMS messages for transaction detection.
 *
 * [IncomingSmsHandler] decides what is kept: only a bank transaction that arrives while "Read bank
 * SMS" is on is handed to [SmsTransactionCreationWorker]. WorkManager writes a worker's input to
 * disk, so nothing may be enqueued before that decision.
 */
class SmsReceiver : BroadcastReceiver() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Dependencies {
        fun incomingSmsHandler(): IncomingSmsHandler
    }

    override fun onReceive(context: Context, intent: Intent) {
        // Check if this is an SMS_RECEIVED broadcast
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) {
            return
        }

        // Extract SMS messages from intent (can be multiple parts for long SMS)
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isEmpty()) {
            return
        }

        // Concatenate all parts into a single message body
        // Long SMS (>160 chars) are split into multiple parts by Android
        val sender = messages[0].originatingAddress
        val timestamp = messages[0].timestampMillis
        val fullBody = messages.joinToString("") { it.messageBody ?: "" }

        if (sender == null || fullBody.isBlank()) {
            return
        }

        val appContext = context.applicationContext
        val handler = EntryPointAccessors.fromApplication(appContext, Dependencies::class.java)
            .incomingSmsHandler()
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
                WorkManager.getInstance(appContext).enqueue(workRequest)
            },
            // Null when a test calls onReceive itself
            done = { broadcast?.finish() }
        )
    }
}

package dev.lanthoor.spendly.utils

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.lanthoor.spendly.MainActivity
import dev.lanthoor.spendly.R
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Service for showing notifications when SMS transactions are detected.
 *
 * Reuses the existing "budget_alerts" notification channel created by BudgetNotificationService.
 */
@Singleton
class SmsNotificationService @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    companion object {
        private const val NOTIFICATION_CHANNEL_ID = "budget_alerts"  // Reuse existing channel
        private const val SMS_NOTIFICATION_ID_BASE = 2000
        private const val DEBOUNCE_MILLIS = 1000L
    }

    private val lastNotificationTimestamps = mutableMapOf<Int, Long>()

    /**
     * Shows a notification for a newly created SMS transaction.
     *
     * @param transactionId The created transaction ID (expense or income)
     * @param parsed The parsed transaction data
     */
    fun showTransactionCreatedNotification(
        transactionId: Long,
        parsed: ParsedTransaction
    ) {
        val notificationId = SMS_NOTIFICATION_ID_BASE + transactionId.toInt()
        val now = System.currentTimeMillis()
        val lastTime = lastNotificationTimestamps[notificationId] ?: 0L
        if (now - lastTime < DEBOUNCE_MILLIS) {
            return
        }
        lastNotificationTimestamps[notificationId] = now

        val notificationManager =
            this.context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Build notification text
        val title = this.context.getString(smsNotificationTitle(parsed.transactionType))
        val text = smsNotificationText(parsed.transactionType, parsed.amount, parsed.merchantName) { id, args ->
            this.context.getString(id, *args)
        }

        // Create intent to open main app
        val intent = Intent(this.context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val pendingIntent = PendingIntent.getActivity(
            this.context,
            transactionId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Build notification
        val notification = NotificationCompat.Builder(this.context, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        // Send notification
        notificationManager.notify(notificationId, notification)
    }
}

package dev.lanthoor.spendly.utils

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.annotation.StringRes
import dev.lanthoor.spendly.R

/**
 * The kinds of notification the app sends, each of which can be turned off on its own in the phone's
 * settings. (Backup and restore have their own channel, made when first needed.)
 */
object NotificationChannels {
    /** Keeps the id that every kind was sent under before, so what was chosen for it still holds. */
    const val BUDGET_ALERTS = "budget_alerts"
    const val BANK_SMS = "bank_sms"
    const val SMS_SCAN = "sms_scan"

    fun create(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        channels({ manager.getNotificationChannel(it)?.importance }) { id, name, description, importance ->
            val channel = NotificationChannel(id, context.getString(name), importance)
            channel.description = context.getString(description)
            manager.createNotificationChannel(channel)
        }
    }

    /**
     * Works out how to make each channel.
     *
     * A channel that is already there keeps its importance. A new one is never louder than the budget
     * channel already on the phone, so turning that one off doesn't bring the others back after an update.
     *
     * @param importanceOf the importance of a channel on the phone, or null if it isn't there
     */
    internal fun channels(
        importanceOf: (String) -> Int?,
        create: (id: String, name: Int, description: Int, importance: Int) -> Unit
    ) {
        val before = importanceOf(BUDGET_ALERTS) ?: NotificationManager.IMPORTANCE_HIGH
        fun channel(id: String, @StringRes name: Int, @StringRes description: Int, usual: Int) =
            create(id, name, description, importanceOf(id) ?: minOf(usual, before))

        channel(
            BUDGET_ALERTS,
            R.string.notification_channel_name,
            R.string.notification_channel_description,
            NotificationManager.IMPORTANCE_HIGH
        )
        channel(
            BANK_SMS,
            R.string.notification_channel_sms_name,
            R.string.notification_channel_sms_description,
            NotificationManager.IMPORTANCE_HIGH
        )
        channel(
            SMS_SCAN,
            R.string.notification_channel_scan_name,
            R.string.notification_channel_scan_description,
            NotificationManager.IMPORTANCE_LOW
        )
    }
}

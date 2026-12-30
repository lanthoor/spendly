package dev.lanthoor.spendly.workers

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.util.Log
import androidx.annotation.StringRes
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.ui.screens.datamanagement.exportText
import dev.lanthoor.spendly.ui.screens.datamanagement.importText
import dev.lanthoor.spendly.utils.FileUtils
import kotlinx.serialization.json.Json
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import javax.inject.Inject

private const val TAG = "AndroidBackupPhone"
private const val CHANNEL = "backup"
private const val RESULT_ID = 3101

class AndroidBackupPhone @Inject constructor(
    @param:ApplicationContext private val context: Context
) : BackupPhone {

    override fun openOutput(uri: String): OutputStream? =
        context.contentResolver.openOutputStream(Uri.parse(uri))

    override fun openInput(uri: String): InputStream? = context.contentResolver.openInputStream(Uri.parse(uri))

    override fun fileName(uri: String): String? = try {
        context.contentResolver.query(Uri.parse(uri), arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
    } catch (e: Exception) {
        Log.w(TAG, "Couldn't read the file's name", e)
        null
    }

    override fun keepAccess(uri: String) = quietly("keep access") {
        context.contentResolver.takePersistableUriPermission(Uri.parse(uri), Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
    }

    override fun dropAccess(uri: String) = quietly("drop access") {
        context.contentResolver.releasePersistableUriPermission(Uri.parse(uri), Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
    }

    override fun delete(uri: String) = quietly("delete the unfinished file") {
        DocumentsContract.deleteDocument(context.contentResolver, Uri.parse(uri))
    }

    override fun discardDraft() = quietly("remove the draft") {
        File(context.cacheDir, FileUtils.BACKUP_DRAFT).delete()
        File(context.cacheDir, FileUtils.RESTORE_DRAFT).delete()
    }

    /** Kept out of phone backups: it says nothing about another phone. */
    private val noteFile get() = File(context.noBackupFilesDir, "backup-note.json")

    override var note: BackupNote?
        get() = try {
            noteFile.takeIf { it.exists() }?.let { Json.decodeFromString<BackupNote>(it.readText()) }
        } catch (e: Exception) {
            Log.w(TAG, "Couldn't read the note", e)
            null
        }
        set(value) = quietly("write the note") {
            if (value == null) noteFile.delete() else noteFile.writeText(Json.encodeToString(value))
        }

    override fun keepRunning() = quietly("keep running") {
        ContextCompat.startForegroundService(context, Intent(context, BackupService::class.java))
    }

    override fun announce(note: BackupNote) = quietly("show the result") {
        val title = context.getString(note.title())
        val text = note.detail(
            string = { context.getString(it) },
            receiptsMissing = { context.resources.getQuantityString(R.plurals.msg_receipts_not_restored, it, it) }
        )
        val notifications = NotificationManagerCompat.from(context)
        if (notifications.areNotificationsEnabled()) {
            notifications.notify(
                RESULT_ID,
                backupNotification(context, title)
                    .setContentText(text)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                    .setAutoCancel(true)
                    .build()
            )
        }
    }

    override fun withdrawAnnouncement() = quietly("remove the notification") {
        NotificationManagerCompat.from(context).cancel(RESULT_ID)
    }

    /** None of these may stop a backup or a restore. */
    private fun quietly(what: String, block: () -> Unit) {
        try {
            block()
        } catch (e: Exception) {
            Log.w(TAG, "Couldn't $what", e)
        }
    }
}

@StringRes
internal fun BackupNote.title(): Int = when {
    isExport && problem == null -> R.string.title_export_success
    isExport -> R.string.title_export_failed
    problem == null -> R.string.title_import_success
    else -> R.string.title_import_failed
}

/** The line under the title: what went wrong, or how many receipts were left out. */
internal fun BackupNote.detail(string: (Int) -> String, receiptsMissing: (Int) -> String): String = when {
    problem != null -> string(if (isExport) problem.exportText() else problem.importText())
    receiptsNotRestored > 0 -> receiptsMissing(receiptsNotRestored)
    else -> string(R.string.msg_backup_notice)
}

/** A notification about backups, which opens the app when tapped. */
internal fun backupNotification(context: Context, title: String?): NotificationCompat.Builder {
    context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
        NotificationChannel(
            CHANNEL, context.getString(R.string.channel_backup), NotificationManager.IMPORTANCE_LOW
        )
    )
    val open = context.packageManager?.getLaunchIntentForPackage(context.packageName)?.let {
        PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE)
    }
    return NotificationCompat.Builder(context, CHANNEL)
        .setSmallIcon(R.drawable.ic_launcher_foreground)
        .setContentTitle(title)
        .setContentIntent(open)
}

@Module
@InstallIn(SingletonComponent::class)
interface BackupModule {
    @Binds
    fun backupPhone(phone: AndroidBackupPhone): BackupPhone
}

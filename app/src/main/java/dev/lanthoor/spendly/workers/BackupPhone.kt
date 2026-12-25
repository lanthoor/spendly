package dev.lanthoor.spendly.workers

import dev.lanthoor.spendly.domain.repository.BackupProblem
import kotlinx.serialization.Serializable
import java.io.InputStream
import java.io.OutputStream

/**
 * The last backup or restore, written down so that it can still be told about after the app was
 * closed. [isRunning] still set at the next start means it never finished.
 */
@Serializable
data class BackupNote(
    val isExport: Boolean,
    val isRunning: Boolean = false,
    val uri: String? = null,
    val problem: BackupProblem? = null,
    val recordCounts: Map<String, Int> = emptyMap(),
    val receiptsNotRestored: Int = 0,
    val records: Int = 0,
    val bytes: Long = 0
)

/** What [BackupRunner] needs from the phone. */
interface BackupPhone {
    fun openOutput(uri: String): OutputStream?
    fun openInput(uri: String): InputStream?

    /** Keeps the right to delete the file, should the app be closed before the backup is finished. */
    fun keepAccess(uri: String)
    fun dropAccess(uri: String)
    fun delete(uri: String)

    /** Removes what was put together of a backup that was never finished. */
    fun discardDraft()

    var note: BackupNote?

    /** Asks Android to let the work go on while the app is not on screen. */
    fun keepRunning()

    /** Says how it went in a notification, for someone who is no longer looking. */
    fun announce(note: BackupNote)
    fun withdrawAnnouncement()
}

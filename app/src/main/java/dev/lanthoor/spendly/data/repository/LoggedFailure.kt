package dev.lanthoor.spendly.data.repository

import android.database.sqlite.SQLiteException
import android.system.ErrnoException
import kotlinx.serialization.SerializationException

/** A failure as it goes to the log while a backup is made or restored. */
internal class LoggedFailure(message: String, cause: Throwable?) : Exception(message, cause)

private val OFFSET = Regex("""offset \d+""")
private val PATH = Regex("""at path:? \$[\w.\[\]]*""")

/**
 * The same stack traces and causes without their messages, which can quote what was being read.
 */
internal fun Throwable.forLog(): LoggedFailure =
    LoggedFailure(describe(), cause?.takeIf { it !== this }?.forLog()).also { it.stackTrace = stackTrace }

private fun Throwable.describe(): String {
    val type = javaClass.name
    return when (this) {
        // These name tables, system calls and limits, never what is in them
        is SQLiteException, is ErrnoException, is SizeLimitExceededException, is BackupReadException ->
            "$type: $message"
        // Where in the file it went wrong, without the text found there
        is SerializationException ->
            listOfNotNull(type, OFFSET.find(message.orEmpty())?.value, PATH.find(message.orEmpty())?.value)
                .joinToString(" ")
        else -> type
    }
}

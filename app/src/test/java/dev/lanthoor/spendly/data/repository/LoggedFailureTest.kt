package dev.lanthoor.spendly.data.repository

import android.database.sqlite.SQLiteConstraintException
import android.util.Log
import dev.lanthoor.spendly.data.exportimport.SpendlyExport
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog

@RunWith(RobolectricTestRunner::class)
class LoggedFailureTest {
    private fun logged(failure: Throwable): String {
        ShadowLog.clear()
        Log.e("Test", "Import failed", failure.forLog())
        return ShadowLog.getLogs().single().throwable.stackTraceToString()
    }

    private fun failureReading(backup: String) = assertThrows(BackupReadException::class.java) {
        readBackup(Json, backup.byteInputStream(), 1_000L)
    }

    @Test
    fun `a backup that cannot be read is logged without its text`() {
        val failure = failureReading("""{"metadata":{"exportVersion":"Secret lunch"}}""")
        assertTrue(failure.stackTraceToString().contains("Secret"))

        val log = logged(failure)

        assertFalse(log, log.contains("Secret"))
        assertTrue(log, log.contains("BackupReadException: Invalid JSON format"))
        assertTrue(log, log.contains("JsonDecodingException"))
        assertTrue(log, log.contains("at path: $.metadata.exportVersion") || log.contains("offset "))
        assertTrue(log, log.contains("BackupReaderKt"))
    }

    @Test
    fun `text quoted by any other failure is left out`() {
        val log = logged(IllegalStateException("Secret", IllegalArgumentException("No constant Lunch")))

        assertFalse(log, log.contains("Secret") || log.contains("Lunch"))
        assertTrue(log, log.contains("java.lang.IllegalStateException"))
        assertTrue(log, log.contains("java.lang.IllegalArgumentException"))
    }

    @Test
    fun `what the database says is kept`() {
        val failure = SQLiteConstraintException("FOREIGN KEY constraint failed")

        assertEquals(
            "android.database.sqlite.SQLiteConstraintException: FOREIGN KEY constraint failed",
            failure.forLog().message
        )
    }
}

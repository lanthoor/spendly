package dev.lanthoor.spendly.data.repository

import dev.lanthoor.spendly.data.exportimport.ExportMetadata
import dev.lanthoor.spendly.data.exportimport.SpendlyExport
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.InputStream

class BackupReaderTest {

    private val backup = SpendlyExport(
        metadata = ExportMetadata(
            appVersion = "1.0",
            databaseVersion = 5,
            exportDate = 0L,
            recordCounts = emptyMap()
        ),
        categories = emptyList(),
        accounts = emptyList(),
        expenses = emptyList(),
        income = emptyList(),
        receipts = emptyList(),
        budgets = emptyList(),
        recurringTransactions = emptyList()
    )
    private val backupBytes = Json.encodeToString(backup).toByteArray()

    @Test
    fun `reads a backup within the size limit`() {
        assertEquals(backup, readBackup(Json, backupBytes.inputStream(), backupBytes.size.toLong()))
    }

    @Test
    fun `reports a backup over the size limit`() {
        val padded = backupBytes + ByteArray(2 * 1024 * 1024) { ' '.code.toByte() }

        assertEquals("Backup too large (max 1MB)", readError(padded.inputStream(), 1024L * 1024))
    }

    @Test
    fun `reports a file that is not a backup`() {
        assertEquals("Invalid JSON format", readError("not a backup".byteInputStream()))
        assertEquals("Invalid JSON format", readError("".byteInputStream()))
    }

    @Test
    fun `reports running out of memory`() {
        val stream = object : InputStream() {
            override fun read(): Int = throw OutOfMemoryError()
            override fun read(b: ByteArray, off: Int, len: Int): Int = throw OutOfMemoryError()
        }

        assertEquals("Not enough memory to import this backup", readError(stream))
    }

    private fun readError(stream: InputStream, maxBytes: Long = Long.MAX_VALUE): String? =
        assertThrows(BackupReadException::class.java) { readBackup(Json, stream, maxBytes) }.message
}

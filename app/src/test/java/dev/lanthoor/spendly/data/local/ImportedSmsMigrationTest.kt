package dev.lanthoor.spendly.data.local

import android.database.Cursor
import androidx.sqlite.db.SupportSQLiteDatabase
import dev.lanthoor.spendly.testing.unused
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What version 8 writes. MigrationTest runs it against a real database on the emulator. */
class ImportedSmsMigrationTest {

    @Test
    fun `every SMS transaction there is counts as read`() {
        val saved = listOf("Rs 1 debited" to 10L, "Rs 2 credited" to 20L)
        var row = -1
        val written = mutableListOf<List<Any?>>()
        val statements = mutableListOf<String>()
        val cursor = object : Cursor by unused() {
            override fun moveToNext() = ++row < saved.size
            override fun getString(columnIndex: Int) = saved[row].first
            override fun getLong(columnIndex: Int) = saved[row].second
            override fun close() = Unit
        }

        SpendlyDatabase.MIGRATION_7_8.migrate(
            object : SupportSQLiteDatabase by unused() {
                override fun execSQL(sql: String) {
                    statements += sql
                }
                override fun execSQL(sql: String, bindArgs: Array<out Any?>) {
                    written += bindArgs.toList()
                }
                override fun query(query: String) = cursor
            }
        )

        assertTrue(statements.first().startsWith("CREATE TABLE IF NOT EXISTS imported_sms"))
        assertEquals(
            saved.map { (body, at) -> listOf<Any?>(SmsBodyHash.of(body), at) },
            written
        )
    }
}

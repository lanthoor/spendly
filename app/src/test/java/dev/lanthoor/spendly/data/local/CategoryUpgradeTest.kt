package dev.lanthoor.spendly.data.local

import android.database.Cursor
import androidx.sqlite.db.SupportSQLiteDatabase
import dev.lanthoor.spendly.testing.unused
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What versions 1 to 2 writes. DatabaseUpgradeTest runs every upgrade on a real database. */
class CategoryUpgradeTest {

    private val statements = mutableListOf<Pair<String, List<Any?>>>()

    /** A version 1 database where the user's own categories 112 and 111 share a name. */
    private val database = object : SupportSQLiteDatabase by unused() {
        override fun execSQL(sql: String) {
            statements += sql.trim() to emptyList()
        }

        override fun execSQL(sql: String, bindArgs: Array<out Any?>) {
            statements += sql to bindArgs.toList()
        }

        override fun query(query: String): Cursor {
            val rows = if (query.startsWith("SELECT later.id")) listOf(listOf(112L, 111L)) else listOf(listOf(0L))
            var row = -1
            return object : Cursor by unused() {
                override fun moveToFirst() = true
                override fun moveToNext() = ++row < rows.size
                override fun getLong(columnIndex: Int) = rows[row][columnIndex]
                override fun close() = Unit
            }
        }
    }

    @Test
    fun `categories that share a name become one, and their transactions move with them`() {
        SpendlyDatabase.MIGRATION_1_2.migrate(database)

        val removed = statements.filter { it.first == "DELETE FROM categories WHERE id = ?" }.map { it.second.single() }
        assertEquals(listOf(110L, 104L, 107L, 105L, 112L), removed)
        assertTrue("UPDATE income SET category_id = ? WHERE category_id = ?" to listOf(111L, 112L) in statements)
    }

    @Test
    fun `the upgrades cover every version up to this one`() {
        assertEquals(
            (1 until SpendlyDatabase.VERSION).map { it to it + 1 },
            SpendlyDatabase.MIGRATIONS.map { it.startVersion to it.endVersion }
        )
    }
}

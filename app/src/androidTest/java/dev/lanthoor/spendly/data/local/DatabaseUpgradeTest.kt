package dev.lanthoor.spendly.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private typealias Row = Map<String, String?>
private typealias Tables = Map<String, List<Row>>

/** Every upgrade keeps what was in the database: each row, and each value that upgrade isn't there to change. */
@RunWith(AndroidJUnit4::class)
class DatabaseUpgradeTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        SpendlyDatabase::class.java
    )

    @Test
    fun from1To2_keepsEveryRowAndMergesCategoriesThatShareAName() = upgrade(from = 1, to = 2) { before, after ->
        assertRows(before.withMergedCategories(), after)
    }

    @Test
    fun from2To3_datesSmsTransactionsByWhenTheMessageArrived() = upgrade(from = 2, to = 3) { before, after ->
        assertRows(before.datedBySms(), after.withoutChangeTimesOfSms())
    }

    @Test
    fun from3To4_keepsEveryRow() = keepsEveryRow(from = 3)

    @Test
    fun from4To5_keepsEveryRow() = keepsEveryRow(from = 4)

    @Test
    fun from5To6_keepsEveryRow() = keepsEveryRow(from = 5)

    @Test
    fun from6To7_keepsEveryRow() = keepsEveryRow(from = 6)

    @Test
    fun from7To8_keepsEveryRow() = keepsEveryRow(from = 7)

    @Test
    fun fromTheFirstVersionToThisOne_keepsEveryRow() =
        upgrade(from = 1, to = SpendlyDatabase.VERSION) { before, after ->
            assertRows(before.withMergedCategories().datedBySms(), after.withoutChangeTimesOfSms())
        }

    private fun keepsEveryRow(from: Int) = upgrade(from, from + 1) { before, after -> assertRows(before, after) }

    /** Fills a database at version [from], upgrades it to [to] as the app would, and hands both over. */
    private fun upgrade(from: Int, to: Int, check: (before: Tables, after: Tables) -> Unit) {
        // An earlier test may have left the database's side files behind, which would bring its version back
        InstrumentationRegistry.getInstrumentation().targetContext.deleteDatabase(DB_NAME)
        val before = helper.createDatabase(DB_NAME, from).use { db ->
            db.fill(from)
            db.tables()
        }
        helper.runMigrationsAndValidate(DB_NAME, to, true, *SpendlyDatabase.MIGRATIONS).use { db ->
            db.query("PRAGMA foreign_key_check").use { assertEquals("rows pointing at nothing", 0, it.count) }
            check(before, db.tables())
        }
    }

    /** Every table and column there was is still there, with the rows expected. New ones are left alone. */
    private fun assertRows(expected: Tables, actual: Tables) {
        for ((table, rows) in expected) {
            assertTrue("$table has rows to lose", rows.isNotEmpty())
            val found = actual.getValue(table)
            assertEquals("$table rows", rows.size, found.size)
            rows.zip(found).forEach { (row, now) -> assertEquals(table, row, now.filterKeys { it in row.keys }) }
        }
    }

    private fun SupportSQLiteDatabase.tables(): Tables {
        val names = query(
            "SELECT name FROM sqlite_master WHERE type = 'table' " +
                "AND name NOT IN ('android_metadata', 'room_master_table') AND name NOT LIKE 'sqlite_%'"
        ).use { row -> buildList { while (row.moveToNext()) add(row.getString(0)) } }
        return names.associateWith { table ->
            query("SELECT * FROM $table ORDER BY id").use { row ->
                buildList {
                    while (row.moveToNext()) {
                        add(row.columnNames.indices.associate { row.columnNames[it] to row.getString(it) })
                    }
                }
            }
        }
    }

    private fun Tables.withMergedCategories(): Tables = mapValues { (table, rows) ->
        when (table) {
            "categories" -> rows
                .filterNot { it.number("id") in MERGED }
                .map { row -> (row - "type") + ("name" to (RENAMED[row.number("id")] ?: row["name"])) }
            else -> rows
                // Both Others categories had a budget for December: the expense one stays
                .filterNot { table == "budgets" && it.number("id") == 3L }
                .map { row ->
                    val merged = MERGED[row["category_id"]?.toLong()] ?: return@map row
                    row + ("category_id" to merged.toString())
                }
        }
    }

    private fun Tables.datedBySms(): Tables = mapValues { (_, rows) ->
        rows.map { row ->
            val arrived = row["sms_timestamp"] ?: return@map row
            (row - "modified_at") + ("date" to arrived)
        }
    }

    /** The upgrade notes when it changed an SMS transaction, which is whenever the test runs. */
    private fun Tables.withoutChangeTimesOfSms(): Tables = mapValues { (_, rows) ->
        rows.map { row -> if (row["sms_timestamp"] == null) row else row - "modified_at" }
    }

    private fun Row.number(column: String): Long = getValue(column)!!.toLong()

    /** Rows for every table there is at [version], using what later versions have where it has it. */
    private fun SupportSQLiteDatabase.fill(version: Int) {
        CATEGORIES.forEach { (id, name, type) ->
            val columns = "id, name, icon, color, is_custom, sort_order"
            val values = "$id, '$name', 'category', 1, ${if (id > 110) 1 else 0}, $id"
            // Only version 1 kept expense and income categories apart, so only it repeats a name
            if (version == 1) {
                execSQL("INSERT INTO categories ($columns, type) VALUES ($values, '$type')")
            } else if (id !in MERGED) {
                execSQL("INSERT INTO categories ($columns) VALUES ($values)")
            }
        }
        fun category(id: Long) = if (version == 1) id else MERGED[id] ?: id

        execSQL(
            "INSERT INTO accounts (id, name, type, icon, color, is_custom, sort_order, created_at, modified_at) " +
                "VALUES (1, 'My Account', 'BANK', 'bank', 0, 0, 1, 10, 11)"
        )
        listOf(1L to 1L, 2L to 110L, 3L to 105L, 4L to 112L).forEach { (id, categoryId) ->
            execSQL(
                "INSERT INTO expenses (id, amount, category_id, date, description, account_id, created_at, " +
                    "modified_at) VALUES ($id, ${id * 100}, ${category(categoryId)}, 1000, 'Spent $id', 1, 20, 21)"
            )
            execSQL(
                "INSERT INTO income (id, amount, category_id, source, date, description, account_id, " +
                    "is_recurring, linked_expense_id, created_at, modified_at) " +
                    "VALUES ($id, ${id * 200}, ${category(categoryId)}, 'OTHER', 2000, 'Got $id', 1, 0, $id, 30, 31)"
            )
        }
        execSQL(
            "UPDATE expenses SET sms_body = 'Rs 1.00 debited', sms_timestamp = 1100, sms_confidence = 0.9, " +
                "sms_source_id = 5 WHERE id = 1"
        )
        execSQL("UPDATE income SET sms_body = 'Rs 2.00 credited', sms_timestamp = 2100 WHERE id = 1")
        execSQL(
            "INSERT INTO receipts (id, expense_id, file_path, file_type, file_size_bytes, compressed, created_at) " +
                "VALUES (1, 2, 'receipts/a.jpg', 'image/jpeg', 2048, 1, 40)"
        )
        // Overall, Others twice in one month, and Rent
        listOf(null to 12, 13L to 12, 110L to 12, 105L to 11)
            .filter { (categoryId, _) -> version == 1 || categoryId != 110L }
            .forEachIndexed { index, (categoryId, month) ->
                val id = if (version > 1 && index == 2) 4 else index + 1
                execSQL(
                    "INSERT INTO budgets (id, category_id, amount, month, year, notification_75_sent, " +
                        "notification_100_sent, created_at, modified_at) " +
                        "VALUES ($id, ${categoryId?.let(::category)}, ${id * 1000}, $month, 2026, 1, 0, 50, 51)"
                )
            }
        listOf(1L to 1L, 2L to 105L, 3L to 107L).forEach { (id, categoryId) ->
            execSQL(
                "INSERT INTO recurring_transactions (id, transaction_type, amount, category_id, account_id, " +
                    "description, frequency, next_date, last_processed, created_at, modified_at) " +
                    "VALUES ($id, 'EXPENSE', 500, ${category(categoryId)}, 1, 'Again $id', 'MONTHLY', 3000, 2500, 60, 61)"
            )
        }
        if (version >= 5) {
            execSQL(
                "INSERT INTO transaction_ai_enrichment (id, transaction_type, transaction_id, status, " +
                    "counterparty_role, counterparty_type, identifier_type, payment_rail, prompt_version, " +
                    "created_at, modified_at) VALUES (1, 'EXPENSE', 1, 'PENDING', 'UNKNOWN', 'UNKNOWN', " +
                    "'UNKNOWN', 'UPI', 1, 70, 71)"
            )
        }
        if (version >= 6) execSQL("UPDATE expenses SET sms_reviewed = 0 WHERE id = 1")
        if (version >= 7) execSQL("UPDATE recurring_transactions SET day_of_month = 31 WHERE id = 1")
    }

    private companion object {
        const val DB_NAME = "upgrade-test"

        /** Version 1's categories that go into another one, and which one. */
        val MERGED = mapOf(110L to 13L, 104L to 11L, 107L to 9L, 105L to 3L, 112L to 111L)
        val RENAMED = mapOf(3L to "Rent", 9L to "Gifts", 11L to "Investments")

        val CATEGORIES = listOf(
            Triple(1L, "Food", "EXPENSE"),
            Triple(3L, "Housing", "EXPENSE"),
            Triple(9L, "Gift", "EXPENSE"),
            Triple(11L, "Investment", "EXPENSE"),
            Triple(13L, "Others", "EXPENSE"),
            Triple(101L, "Salary", "INCOME"),
            Triple(104L, "Investment Income", "INCOME"),
            Triple(105L, "Rental", "INCOME"),
            Triple(107L, "Gift Received", "INCOME"),
            Triple(110L, "Others", "INCOME"),
            // The user's own, under one name for both
            Triple(111L, "Pets", "EXPENSE"),
            Triple(112L, "Pets", "INCOME")
        )
    }
}

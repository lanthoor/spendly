package dev.lanthoor.spendly.data.local

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        SpendlyDatabase::class.java
    )

    @Test
    fun from5To6_keepsEveryTransactionAndCountsItAsChecked() {
        helper.createDatabase(DB_NAME, 5).use { db ->
            db.execSQL(
                "INSERT INTO accounts (id, name, type, icon, color, is_custom, sort_order, created_at, modified_at) " +
                    "VALUES (1, 'My Account', 'BANK', 'bank', 0, 0, 1, 0, 0)"
            )
            db.execSQL(
                "INSERT INTO expenses (id, amount, date, description, account_id, created_at, modified_at, sms_body) " +
                    "VALUES (7, 42050, 1000, 'Lunch', 1, 1, 2, 'Rs 420.50 debited')"
            )
            db.execSQL(
                "INSERT INTO income (id, amount, source, date, description, account_id, is_recurring, " +
                    "linked_expense_id, created_at, modified_at) " +
                    "VALUES (3, 79900, 'REFUND', 2000, 'Returned', 1, 0, 7, 3, 4)"
            )
        }

        val db = helper.runMigrationsAndValidate(DB_NAME, 6, true, SpendlyDatabase.MIGRATION_5_6)

        db.query("SELECT id, amount, description, sms_body, sms_reviewed FROM expenses").use { row ->
            assertEquals(1, row.count)
            assertTrue(row.moveToFirst())
            assertEquals(7L, row.getLong(0))
            assertEquals(42050L, row.getLong(1))
            assertEquals("Lunch", row.getString(2))
            assertEquals("Rs 420.50 debited", row.getString(3))
            assertEquals(1, row.getInt(4))
        }
        db.query("SELECT amount, linked_expense_id, sms_reviewed FROM income").use { row ->
            assertEquals(1, row.count)
            assertTrue(row.moveToFirst())
            assertEquals(79900L, row.getLong(0))
            assertEquals(7L, row.getLong(1))
            assertEquals(1, row.getInt(2))
        }
    }

    private companion object {
        const val DB_NAME = "migration-test"
    }
}

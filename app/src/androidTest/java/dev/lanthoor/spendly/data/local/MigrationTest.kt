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

    @Test
    fun from6To7_keepsEveryRecurringTransaction_withNoDayOfTheMonthYet() {
        helper.createDatabase(DB_NAME, 6).use { db ->
            db.execSQL(
                "INSERT INTO accounts (id, name, type, icon, color, is_custom, sort_order, created_at, modified_at) " +
                    "VALUES (1, 'My Account', 'BANK', 'bank', 0, 0, 1, 0, 0)"
            )
            db.execSQL(
                "INSERT INTO categories (id, name, icon, color, is_custom, sort_order) " +
                    "VALUES (3, 'Bills', 'bills', 0, 0, 1)"
            )
            db.execSQL(
                "INSERT INTO recurring_transactions (id, transaction_type, amount, category_id, account_id, " +
                    "description, frequency, next_date, last_processed, created_at, modified_at) " +
                    "VALUES (5, 'EXPENSE', 50000, 3, 1, 'Rent', 'MONTHLY', 1000, 500, 1, 2)"
            )
        }

        val db = helper.runMigrationsAndValidate(DB_NAME, 7, true, SpendlyDatabase.MIGRATION_6_7)

        db.query("SELECT description, amount, next_date, day_of_month FROM recurring_transactions").use { row ->
            assertEquals(1, row.count)
            assertTrue(row.moveToFirst())
            assertEquals("Rent", row.getString(0))
            assertEquals(50000L, row.getLong(1))
            assertEquals(1000L, row.getLong(2))
            assertEquals(0, row.getInt(3))
        }
    }

    @Test
    fun from7To8_countsEverySmsTransactionAsRead() {
        helper.createDatabase(DB_NAME, 7).use { db ->
            db.execSQL(
                "INSERT INTO accounts (id, name, type, icon, color, is_custom, sort_order, created_at, modified_at) " +
                    "VALUES (1, 'My Account', 'BANK', 'bank', 0, 0, 1, 0, 0)"
            )
            db.execSQL(
                "INSERT INTO expenses (id, amount, date, description, account_id, created_at, modified_at, " +
                    "sms_body, sms_timestamp) VALUES (7, 42050, 1000, 'Lunch', 1, 1, 2, 'Rs 420.50 debited', 1100)"
            )
            db.execSQL(
                "INSERT INTO expenses (id, amount, date, description, account_id, created_at, modified_at) " +
                    "VALUES (8, 100, 1000, 'By hand', 1, 1, 2)"
            )
            db.execSQL(
                "INSERT INTO income (id, amount, source, date, description, account_id, is_recurring, " +
                    "created_at, modified_at, sms_body, sms_timestamp) " +
                    "VALUES (3, 79900, 'OTHER', 2000, 'Returned', 1, 0, 3, 4, 'Rs 799 credited', 2100)"
            )
        }

        val db = helper.runMigrationsAndValidate(DB_NAME, 8, true, SpendlyDatabase.MIGRATION_7_8)

        db.query("SELECT body_hash, sender, sent_at FROM imported_sms ORDER BY sent_at").use { row ->
            assertEquals(2, row.count)
            assertTrue(row.moveToFirst())
            assertEquals(SmsBodyHash.of("Rs 420.50 debited"), row.getString(0))
            assertTrue(row.isNull(1))
            assertEquals(1100L, row.getLong(2))
            assertTrue(row.moveToNext())
            assertEquals(SmsBodyHash.of("Rs 799 credited"), row.getString(0))
            assertEquals(2100L, row.getLong(2))
        }
        db.query("SELECT COUNT(*) FROM expenses").use { row ->
            assertTrue(row.moveToFirst())
            assertEquals(2, row.getInt(0))
        }
    }

    private companion object {
        const val DB_NAME = "migration-test"
    }
}

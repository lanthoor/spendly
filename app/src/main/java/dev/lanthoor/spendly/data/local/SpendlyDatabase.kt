package dev.lanthoor.spendly.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import dev.lanthoor.spendly.data.local.dao.AccountDao
import dev.lanthoor.spendly.data.local.dao.BudgetDao
import dev.lanthoor.spendly.data.local.dao.CategoryDao
import dev.lanthoor.spendly.data.local.dao.ExpenseDao
import dev.lanthoor.spendly.data.local.dao.ImportedSmsDao
import dev.lanthoor.spendly.data.local.dao.IncomeDao
import dev.lanthoor.spendly.data.local.dao.ReceiptDao
import dev.lanthoor.spendly.data.local.dao.RecurringTransactionDao
import dev.lanthoor.spendly.data.local.dao.TransactionAiEnrichmentDao
import dev.lanthoor.spendly.data.local.entities.AccountEntity
import dev.lanthoor.spendly.data.local.entities.BudgetEntity
import dev.lanthoor.spendly.data.local.entities.CategoryEntity
import dev.lanthoor.spendly.data.local.entities.ExpenseEntity
import dev.lanthoor.spendly.data.local.entities.ImportedSmsEntity
import dev.lanthoor.spendly.data.local.entities.IncomeEntity
import dev.lanthoor.spendly.data.local.entities.ReceiptEntity
import dev.lanthoor.spendly.data.local.entities.RecurringTransactionEntity
import dev.lanthoor.spendly.data.local.entities.TransactionAiEnrichmentEntity

/**
 * Room database for Spendly expense tracker.
 *
 * This is the main database class that manages all entities and provides
 * access to DAOs for database operations.
 *
 * **Version**: 1 (Baseline as of 2025-12-14)
 * **Export Schema**: true (for future migration reference)
 *
 * **Current Schema**:
 * - 7 entities with full CRUD operations
 * - Foreign key constraints with CASCADE/SET_NULL
 * - Composite indexes for query performance
 * - Integer-only currency (paise) for precision
 * - SMS metadata for auto-detected transactions
 * - Audit timestamps on all transaction entities
 *
 * **Migration Strategy**:
 * - Version 1 is the baseline schema (consolidated from previous alpha versions)
 * - Future schema changes MUST include proper migration logic (no destructive migrations)
 * - Schema files are exported to `app/schemas/` for migration verification
 *
 * **Adding New Migrations**:
 * 1. Increment the database version in @Database annotation
 * 2. Create a new MIGRATION_X_Y object in the companion object
 * 3. Add the migration to DatabaseModule.provideSpendlyDatabase()
 * 4. Test the migration thoroughly before release
 * 5. See MIGRATIONS.md for detailed guide and examples
 *
 * **Entities**:
 * - CategoryEntity: Expense categories (predefined + custom)
 * - ExpenseEntity: Expense transactions (with SMS metadata)
 * - ReceiptEntity: Attached receipt files
 * - IncomeEntity: Income transactions (with SMS metadata)
 * - BudgetEntity: Monthly budgets per category
 * - RecurringTransactionEntity: Recurring transaction configurations
 * - AccountEntity: Financial accounts (predefined + custom)
 * - ImportedSmsEntity: SMS already read as a transaction
 */
@Database(
    entities = [
        CategoryEntity::class,
        ExpenseEntity::class,
        ReceiptEntity::class,
        IncomeEntity::class,
        BudgetEntity::class,
        RecurringTransactionEntity::class,
        AccountEntity::class,
        TransactionAiEnrichmentEntity::class,
        ImportedSmsEntity::class
    ],
    version = 8,
    exportSchema = true
)
abstract class SpendlyDatabase : RoomDatabase() {

    // DAOs
    abstract fun categoryDao(): CategoryDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun receiptDao(): ReceiptDao
    abstract fun incomeDao(): IncomeDao
    abstract fun budgetDao(): BudgetDao
    abstract fun recurringTransactionDao(): RecurringTransactionDao
    abstract fun accountDao(): AccountDao
    abstract fun transactionAiEnrichmentDao(): TransactionAiEnrichmentDao
    abstract fun importedSmsDao(): ImportedSmsDao

    companion object {
        const val DATABASE_NAME = "spendly_database"

        /**
         * Migration 1 → 2: Unified Category System
         *
         * Changes:
         * - Removes `type` column from categories table
         * - Consolidates duplicate categories (Others, Investments, Gifts, Rent)
         * - Changes unique index from (name, type) to just (name)
         * - Updates all foreign key references in expenses, incomes, and budgets
         *
         * Data Migration:
         * - Maps duplicate category IDs to unified IDs
         * - Deletes 4 obsolete category rows (110, 104, 107, 105)
         * - Preserves all transaction data with updated category references
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Check if this is actually an upgrade from version 1
                // If tables don't exist, this migration shouldn't run
                val cursor =
                    db.query("SELECT name FROM sqlite_master WHERE type='table' AND name='categories'")
                val categoriesExists = cursor.moveToFirst()
                cursor.close()

                if (!categoriesExists) {
                    // Tables don't exist yet, this is a fresh install
                    // Room will create version 2 schema directly, no migration needed
                    return
                }

                // Step 1: Create temporary mapping table
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS category_migration (
                        old_id INTEGER PRIMARY KEY,
                        new_id INTEGER NOT NULL
                    )
                """
                )

                // Step 2: Define ID mappings for duplicate categories
                // Keep lower IDs, map higher IDs to lower ones
                val mappings = mapOf(
                    110L to 13L,  // Others income -> Others expense
                    104L to 11L,  // Investment Income -> Investments
                    107L to 9L,   // Gift Received -> Gifts
                    105L to 3L    // Rental -> Rent
                )

                mappings.forEach { (oldId, newId) ->
                    db.execSQL(
                        "INSERT INTO category_migration (old_id, new_id) VALUES (?, ?)",
                        arrayOf(oldId, newId)
                    )
                }

                // Step 3: Update foreign key references in expenses (if table exists)
                db.execSQL(
                    """
                    UPDATE expenses
                    SET category_id = (
                        SELECT new_id FROM category_migration WHERE old_id = category_id
                    )
                    WHERE category_id IN (SELECT old_id FROM category_migration)
                """
                )

                // Step 4: Update foreign key references in incomes (if table exists)
                db.execSQL(
                    """
                    UPDATE incomes
                    SET category_id = (
                        SELECT new_id FROM category_migration WHERE old_id = category_id
                    )
                    WHERE category_id IN (SELECT old_id FROM category_migration)
                """
                )

                // Step 5: Update foreign key references in budgets (if table exists)
                db.execSQL(
                    """
                    UPDATE budgets
                    SET category_id = (
                        SELECT new_id FROM category_migration WHERE old_id = category_id
                    )
                    WHERE category_id IN (SELECT old_id FROM category_migration)
                """
                )

                // Step 6: Update recurring_transactions table (if table exists)
                db.execSQL(
                    """
                    UPDATE recurring_transactions
                    SET category_id = (
                        SELECT new_id FROM category_migration WHERE old_id = category_id
                    )
                    WHERE category_id IN (SELECT old_id FROM category_migration)
                """
                )

                // Step 7: Delete obsolete category rows
                db.execSQL("DELETE FROM categories WHERE id IN (110, 104, 107, 105)")

                // Step 8: Drop old unique index on (name, type)
                db.execSQL("DROP INDEX IF EXISTS index_categories_name_type")

                // Step 9: Remove type column using table recreation
                db.execSQL(
                    """
                    CREATE TABLE categories_new (
                        id INTEGER PRIMARY KEY NOT NULL,
                        name TEXT NOT NULL,
                        icon TEXT NOT NULL,
                        color INTEGER NOT NULL,
                        is_custom INTEGER NOT NULL,
                        sort_order INTEGER NOT NULL
                    )
                """
                )

                db.execSQL(
                    """
                    INSERT INTO categories_new (id, name, icon, color, is_custom, sort_order)
                    SELECT id, name, icon, color, is_custom, sort_order FROM categories
                """
                )

                db.execSQL("DROP TABLE categories")
                db.execSQL("ALTER TABLE categories_new RENAME TO categories")

                // Step 10: Create new unique index on just name
                db.execSQL("CREATE UNIQUE INDEX index_categories_name ON categories(name)")

                // Step 11: Create index for performance
                db.execSQL("CREATE INDEX index_categories_sort_order ON categories(sort_order)")

                // Step 12: Update category names for better semantics
                db.execSQL("UPDATE categories SET name = 'Investments' WHERE id = 11")
                db.execSQL("UPDATE categories SET name = 'Gifts' WHERE id = 9")
                db.execSQL("UPDATE categories SET name = 'Rent' WHERE id = 3")

                // Step 13: Drop migration table
                db.execSQL("DROP TABLE category_migration")
            }
        }

        /**
         * Migration 2 → 3: Fix SMS Transaction Timestamps
         *
         * Background:
         * Prior to this migration, SMS-detected transactions had their `date` field set to
         * midnight (00:00:00) when the SMS body contained a date string (e.g., "19-Dec-24").
         * The parser extracted the date but hardcoded the time to 00:00:00.
         *
         * Changes:
         * - Updates all SMS-linked expense transactions to use `sms_timestamp` as `date`
         * - Updates all SMS-linked income transactions to use `sms_timestamp` as `date`
         * - Updates `modified_at` timestamp to track this correction
         *
         * Data Migration:
         * - Only affects transactions where `sms_timestamp IS NOT NULL` (SMS-detected)
         * - Manually created transactions are unaffected
         * - Preserves all other transaction data
         *
         * Impact:
         * - SMS-detected transactions will now show actual SMS receipt time
         * - Fixes the bug where expense SMS showed midnight while income SMS showed correct time
         * - Makes timestamp behavior consistent across all SMS-detected transactions
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val currentTime = System.currentTimeMillis()

                // Update expenses: set date to sms_timestamp for all SMS-linked transactions
                db.execSQL(
                    """
                    UPDATE expenses
                    SET date = sms_timestamp,
                        modified_at = ?
                    WHERE sms_timestamp IS NOT NULL
                """, arrayOf(currentTime)
                )

                // Update income: set date to sms_timestamp for all SMS-linked transactions
                db.execSQL(
                    """
                    UPDATE income
                    SET date = sms_timestamp,
                        modified_at = ?
                    WHERE sms_timestamp IS NOT NULL
                """, arrayOf(currentTime)
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_expenses_sms_timestamp ON expenses(sms_timestamp)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_income_sms_timestamp ON income(sms_timestamp)"
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS transaction_ai_enrichment (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        transaction_type TEXT NOT NULL,
                        transaction_id INTEGER NOT NULL,
                        status TEXT NOT NULL,
                        display_description TEXT,
                        counterparty_name TEXT,
                        counterparty_role TEXT NOT NULL,
                        counterparty_type TEXT NOT NULL,
                        identifier_type TEXT NOT NULL,
                        identifier_value TEXT,
                        payment_rail TEXT NOT NULL,
                        confidence REAL,
                        reason TEXT,
                        model_name TEXT,
                        prompt_version INTEGER NOT NULL,
                        enriched_at INTEGER,
                        created_at INTEGER NOT NULL,
                        modified_at INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE UNIQUE INDEX IF NOT EXISTS index_transaction_ai_enrichment_transaction_type_transaction_id
                    ON transaction_ai_enrichment(transaction_type, transaction_id)
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS index_transaction_ai_enrichment_status
                    ON transaction_ai_enrichment(status)
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS index_transaction_ai_enrichment_modified_at
                    ON transaction_ai_enrichment(modified_at)
                    """.trimIndent()
                )
            }
        }

        /**
         * Remembers which SMS transactions have been checked. Everything already in the app counts as checked.
         */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE expenses ADD COLUMN sms_reviewed INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE income ADD COLUMN sms_reviewed INTEGER NOT NULL DEFAULT 1")
            }
        }

        /**
         * Keeps the day of the month a recurring transaction falls on. 0 means the day of its next date.
         */
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE recurring_transactions ADD COLUMN day_of_month INTEGER NOT NULL DEFAULT 0")
            }
        }

        /**
         * Adds the record of SMS already read, filled from the transactions there are. Who sent those
         * messages wasn't saved.
         */
        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS imported_sms (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "body_hash TEXT NOT NULL, sender TEXT, sent_at INTEGER NOT NULL)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_imported_sms_body_hash ON imported_sms (body_hash)")
                db.query(
                    "SELECT sms_body, sms_timestamp FROM expenses " +
                        "WHERE sms_body IS NOT NULL AND sms_timestamp IS NOT NULL " +
                        "UNION ALL SELECT sms_body, sms_timestamp FROM income " +
                        "WHERE sms_body IS NOT NULL AND sms_timestamp IS NOT NULL"
                ).use { row ->
                    while (row.moveToNext()) {
                        db.execSQL(
                            "INSERT INTO imported_sms (body_hash, sent_at) VALUES (?, ?)",
                            arrayOf<Any>(SmsBodyHash.of(row.getString(0)), row.getLong(1))
                        )
                    }
                }
            }
        }
    }
}

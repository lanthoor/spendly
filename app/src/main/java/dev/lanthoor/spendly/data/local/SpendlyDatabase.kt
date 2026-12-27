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
 * 3. Add the migration to MIGRATIONS
 * 4. Cover it in DatabaseUpgradeTest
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
    version = SpendlyDatabase.VERSION,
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
        const val VERSION = 8

        /** Gives everything in category [from] to category [to], then removes [from]. */
        private fun moveCategory(db: SupportSQLiteDatabase, from: Long, to: Long) {
            val ids = arrayOf<Any>(to, from)
            db.execSQL("UPDATE expenses SET category_id = ? WHERE category_id = ?", ids)
            db.execSQL("UPDATE income SET category_id = ? WHERE category_id = ?", ids)
            db.execSQL("UPDATE recurring_transactions SET category_id = ? WHERE category_id = ?", ids)
            // A month holds one budget for a category: where [to] has its own, that one stays
            db.execSQL("UPDATE OR IGNORE budgets SET category_id = ? WHERE category_id = ?", ids)
            db.execSQL("DELETE FROM budgets WHERE category_id = ?", arrayOf<Any>(from))
            db.execSQL("DELETE FROM categories WHERE id = ?", arrayOf<Any>(from))
        }

        /** Each category whose name an earlier one has, with the id of that earlier one. */
        private fun categoriesSharingAName(db: SupportSQLiteDatabase): List<Pair<Long, Long>> =
            db.query(
                "SELECT later.id, MIN(first.id) FROM categories AS later " +
                    "JOIN categories AS first ON first.name = later.name AND first.id < later.id " +
                    "GROUP BY later.id"
            ).use { row ->
                buildList { while (row.moveToNext()) add(row.getLong(0) to row.getLong(1)) }
            }

        /**
         * Migration 1 → 2: Unified Category System
         *
         * Changes:
         * - Removes `type` column from categories table
         * - Consolidates duplicate categories (Others, Investments, Gifts, Rent, and any other shared name)
         * - Changes unique index from (name, type) to just (name)
         * - Updates all foreign key references in expenses, incomes, and budgets
         *
         * Data Migration:
         * - Maps duplicate category IDs to unified IDs
         * - Deletes the duplicate category rows
         * - Preserves all transaction data with updated category references
         *
         * No published build of this app had version 1 or 2: the first one started at version 3.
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

                // Categories are about to be unique by name alone
                db.execSQL("DROP INDEX IF EXISTS index_categories_name_type")

                // Income categories that become their expense counterpart
                moveCategory(db, from = 110, to = 13) // Others
                moveCategory(db, from = 104, to = 11) // Investments
                moveCategory(db, from = 107, to = 9) // Gifts
                moveCategory(db, from = 105, to = 3) // Rent

                db.execSQL("UPDATE categories SET name = 'Investments' WHERE id = 11")
                db.execSQL("UPDATE categories SET name = 'Gifts' WHERE id = 9")
                db.execSQL("UPDATE categories SET name = 'Rent' WHERE id = 3")

                // Any other name used for both expenses and income, such as one the user added twice
                categoriesSharingAName(db).forEach { (from, to) -> moveCategory(db, from, to) }

                // Remove type column using table recreation
                db.execSQL(
                    """
                    CREATE TABLE categories_new (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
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

                // Create new unique index on just name
                db.execSQL("CREATE UNIQUE INDEX index_categories_name ON categories(name)")

                // Create index for performance
                db.execSQL("CREATE INDEX index_categories_sort_order ON categories(sort_order)")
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

        /** Every upgrade, oldest first. The app and the upgrade tests both use this list. */
        val MIGRATIONS: Array<Migration>
            get() = arrayOf(
                MIGRATION_1_2,
                MIGRATION_2_3,
                MIGRATION_3_4,
                MIGRATION_4_5,
                MIGRATION_5_6,
                MIGRATION_6_7,
                MIGRATION_7_8
            )
    }
}

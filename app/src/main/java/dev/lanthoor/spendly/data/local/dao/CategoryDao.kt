package dev.lanthoor.spendly.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import dev.lanthoor.spendly.data.local.entities.CategoryEntity
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for Category operations.
 *
 * Provides methods for CRUD operations and queries on categories.
 * All query methods return Flow for reactive updates.
 */
@Dao
interface CategoryDao {

    /**
     * Insert a new category.
     * Replaces existing category if conflict occurs (based on unique name).
     *
     * @param category Category to insert
     * @return Row ID of inserted category
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(category: CategoryEntity): Long

    /**
     * Insert multiple categories.
     * Used for pre-populating predefined categories.
     *
     * @param categories List of categories to insert
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(categories: List<CategoryEntity>)

    /**
     * Update an existing category.
     *
     * @param category Category with updated values
     */
    @Update
    suspend fun update(category: CategoryEntity)

    /**
     * Delete a category. The foreign keys leave its expenses and income without a category and
     * remove its budgets and recurring transactions, so move those away first.
     *
     * @param category Category to delete
     */
    @Delete
    suspend fun delete(category: CategoryEntity)

    /** The category with this ID, or null, read once. */
    @Query("SELECT * FROM categories WHERE id = :categoryId")
    suspend fun findById(categoryId: Long): CategoryEntity?

    /** How many categories other than [excludingId] have this name, ignoring capitals. */
    @Query("SELECT COUNT(*) FROM categories WHERE name = :name COLLATE NOCASE AND id != :excludingId")
    suspend fun countNamed(name: String, excludingId: Long): Int

    // A transaction saved without a note carries its category's name as the description, so it
    // follows a rename. A note that says something else stays as it was typed.
    @Query("UPDATE expenses SET description = :to WHERE category_id = :categoryId AND description = :from")
    suspend fun renameExpenseDescriptions(categoryId: Long, from: String, to: String)

    @Query("UPDATE income SET description = :to WHERE category_id = :categoryId AND description = :from")
    suspend fun renameIncomeDescriptions(categoryId: Long, from: String, to: String)

    @Query("UPDATE recurring_transactions SET description = :to WHERE category_id = :categoryId AND description = :from")
    suspend fun renameRecurringDescriptions(categoryId: Long, from: String, to: String)

    @Query("UPDATE expenses SET category_id = :to WHERE category_id = :from")
    suspend fun moveExpenses(from: Long, to: Long)

    @Query("UPDATE income SET category_id = :to WHERE category_id = :from")
    suspend fun moveIncome(from: Long, to: Long)

    @Query("UPDATE recurring_transactions SET category_id = :to WHERE category_id = :from")
    suspend fun moveRecurringTransactions(from: Long, to: Long)

    /**
     * Where both categories have a budget for a month, adds the amount of [from]'s to [to]'s.
     * The total can now cross a threshold again, so its alerts start over.
     */
    @Query(
        "UPDATE budgets SET amount = amount + (SELECT gone.amount FROM budgets AS gone " +
            "WHERE gone.category_id = :from AND gone.month = budgets.month AND gone.year = budgets.year), " +
            "notification_75_sent = 0, notification_100_sent = 0 " +
            "WHERE category_id = :to AND EXISTS (SELECT 1 FROM budgets AS gone " +
            "WHERE gone.category_id = :from AND gone.month = budgets.month AND gone.year = budgets.year)"
    )
    suspend fun addBudgetAmounts(from: Long, to: Long)

    /** Moves the budgets of the months where [to] has none. The others stay with [from]. */
    @Query("UPDATE OR IGNORE budgets SET category_id = :to WHERE category_id = :from")
    suspend fun moveBudgets(from: Long, to: Long)

    /**
     * Get all categories ordered by sort order.
     * Includes both predefined and custom categories.
     *
     * @return Flow of category list
     */
    @Query("SELECT * FROM categories ORDER BY sort_order ASC")
    fun getAllCategories(): Flow<List<CategoryEntity>>

    /**
     * Get a category by ID.
     *
     * @param categoryId Category ID
     * @return Flow of category (null if not found)
     */
    @Query("SELECT * FROM categories WHERE id = :categoryId")
    fun getCategoryById(categoryId: Long): Flow<CategoryEntity?>

    /**
     * Get all custom (user-created) categories.
     *
     * @return Flow of custom category list
     */
    @Query("SELECT * FROM categories WHERE is_custom = 1 ORDER BY sort_order ASC")
    fun getCustomCategories(): Flow<List<CategoryEntity>>

    /**
     * Get all predefined categories.
     *
     * @return Flow of predefined category list
     */
    @Query("SELECT * FROM categories WHERE is_custom = 0 ORDER BY sort_order ASC")
    fun getPredefinedCategories(): Flow<List<CategoryEntity>>

    /**
     * Check if a category exists by ID.
     *
     * @param categoryId Category ID to check
     * @return Count (1 if exists, 0 if not)
     */
    @Query("SELECT COUNT(*) FROM categories WHERE id = :categoryId")
    suspend fun exists(categoryId: Long): Int

    /**
     * Get a category by name.
     * Used to check for duplicate names before insert.
     *
     * @param name Category name
     * @return Category entity (null if not found)
     */
    @Query("SELECT * FROM categories WHERE name = :name LIMIT 1")
    suspend fun getCategoryByName(name: String): CategoryEntity?

    /**
     * Get all categories as a snapshot (one-shot query for export).
     * Does not return Flow for reactive updates.
     *
     * @return List of all categories
     */
    @Query("SELECT * FROM categories ORDER BY sort_order ASC")
    suspend fun getAllSnapshot(): List<CategoryEntity>

    /**
     * Delete all custom categories.
     * Used during import to clear user-created categories before restoring.
     * Predefined categories (is_custom = 0) are preserved.
     */
    @Query("DELETE FROM categories WHERE is_custom = 1")
    suspend fun deleteCustomCategories()
}

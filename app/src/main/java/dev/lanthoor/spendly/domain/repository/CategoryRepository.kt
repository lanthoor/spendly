package dev.lanthoor.spendly.domain.repository

import dev.lanthoor.spendly.domain.model.Category
import kotlinx.coroutines.flow.Flow

/**
 * Repository interface for category operations.
 * Handles both predefined and custom categories.
 */
interface CategoryRepository {

    // CRUD operations

    /**
     * Inserts a new category into the database.
     * @param category The category to insert
     * @return The ID of the inserted category
     */
    suspend fun insertCategory(category: Category): Long

    /**
     * Updates one of the user's own categories. Nothing happens if it is already gone.
     * @param category The category to update
     * @throws IllegalArgumentException if it is a predefined category
     */
    suspend fun updateCategory(category: Category)

    /**
     * Deletes one of the user's own categories. Its expenses, income, recurring transactions and
     * budgets move to the replacement; where both have a budget for a month, the amounts are added.
     * Without [combineBudgets] its budgets are deleted instead.
     * Nothing happens if the category is already gone.
     * @param categoryId The ID of the category to delete
     * @param replacementCategoryId The ID of the category that takes over
     * @throws IllegalArgumentException if the category is a predefined one or the replacement is
     * the same category or does not exist
     */
    suspend fun deleteCategory(categoryId: Long, replacementCategoryId: Long, combineBudgets: Boolean = true)

    /**
     * Retrieves a category by its ID.
     * @param id The category ID
     * @return Flow emitting the category or null if not found
     */
    fun getCategoryById(id: Long): Flow<Category?>

    /**
     * Retrieves all categories (both predefined and custom).
     * @return Flow emitting list of all categories
     */
    fun getAllCategories(): Flow<List<Category>>

    // Predefined vs custom

    /**
     * Retrieves only predefined categories.
     * @return Flow emitting list of predefined categories
     */
    fun getPredefinedCategories(): Flow<List<Category>>

    /**
     * Retrieves only custom (user-created) categories.
     * @return Flow emitting list of custom categories
     */
    fun getCustomCategories(): Flow<List<Category>>

    // Seeding

    /**
     * Seeds the database with predefined categories.
     * Should be called on first app launch.
     */
    suspend fun seedPredefinedCategories()

    /**
     * Checks if predefined categories have already been seeded.
     * @return true if predefined categories exist in the database
     */
    suspend fun isPredefinedSeeded(): Boolean

    // Validation

    /**
     * Checks that no other category has this name, ignoring capitals.
     * @param name The category name to check
     * @param excludingId The category being renamed, which may keep its own name
     * @return true if the name is free
     */
    suspend fun isCategoryNameUnique(name: String, excludingId: Long = 0): Boolean
}

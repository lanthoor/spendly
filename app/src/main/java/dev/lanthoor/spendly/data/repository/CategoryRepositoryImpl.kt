package dev.lanthoor.spendly.data.repository

import androidx.room.withTransaction
import dev.lanthoor.spendly.data.local.SpendlyDatabase
import dev.lanthoor.spendly.data.local.dao.CategoryDao
import dev.lanthoor.spendly.data.local.entities.CategoryEntity
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.domain.repository.CategoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CategoryRepositoryImpl @Inject constructor(
    private val categoryDao: CategoryDao,
    private val database: SpendlyDatabase
) : CategoryRepository {

    override suspend fun insertCategory(category: Category): Long {
        return categoryDao.insert(category.toEntity())
    }

    override suspend fun updateCategory(category: Category) {
        database.withTransaction {
            val stored = categoryDao.findById(category.id) ?: return@withTransaction
            require(stored.isCustom) { "Only your own categories can be changed" }
            categoryDao.update(category.toEntity().copy(isCustom = true))
            if (stored.name != category.name) {
                categoryDao.renameExpenseDescriptions(category.id, stored.name, category.name)
                categoryDao.renameIncomeDescriptions(category.id, stored.name, category.name)
                categoryDao.renameRecurringDescriptions(category.id, stored.name, category.name)
            }
        }
    }

    override suspend fun deleteCategory(categoryId: Long, replacementCategoryId: Long, combineBudgets: Boolean) {
        require(categoryId != replacementCategoryId) { "A category cannot replace itself" }
        database.withTransaction {
            val category = categoryDao.findById(categoryId) ?: return@withTransaction
            require(category.isCustom) { "Only your own categories can be deleted" }
            requireNotNull(categoryDao.findById(replacementCategoryId)) { "No category to move to" }

            categoryDao.moveExpenses(categoryId, replacementCategoryId)
            categoryDao.moveIncome(categoryId, replacementCategoryId)
            categoryDao.moveRecurringTransactions(categoryId, replacementCategoryId)
            // Budgets left with the category are removed along with it
            if (combineBudgets) {
                categoryDao.addBudgetAmounts(categoryId, replacementCategoryId)
                categoryDao.moveBudgets(categoryId, replacementCategoryId)
            }
            categoryDao.delete(category)
        }
    }

    override fun getCategoryById(id: Long): Flow<Category?> {
        return categoryDao.getCategoryById(id).map { it?.toDomainModel() }
    }

    override fun getAllCategories(): Flow<List<Category>> {
        return categoryDao.getAllCategories().map { entities ->
            entities.map { it.toDomainModel() }
        }
    }

    override fun getPredefinedCategories(): Flow<List<Category>> {
        return categoryDao.getPredefinedCategories().map { entities ->
            entities.map { it.toDomainModel() }
        }
    }

    override fun getCustomCategories(): Flow<List<Category>> {
        return categoryDao.getCustomCategories().map { entities ->
            entities.map { it.toDomainModel() }
        }
    }

    override suspend fun seedPredefinedCategories() {
        if (isPredefinedSeeded()) {
            return
        }

        val entities = Category.PREDEFINED.map { it.toEntity() }
        categoryDao.insertAll(entities)
    }

    override suspend fun isPredefinedSeeded(): Boolean {
        val others = categoryDao.getCategoryByName("Others")
        return others != null
    }

    override suspend fun isCategoryNameUnique(name: String, excludingId: Long): Boolean =
        categoryDao.countNamed(name, excludingId) == 0

    private fun CategoryEntity.toDomainModel(): Category {
        return Category(
            id = id,
            name = name,
            icon = icon,
            color = color,
            isCustom = isCustom,
            sortOrder = sortOrder
        )
    }

    private fun Category.toEntity(): CategoryEntity {
        return CategoryEntity(
            id = id,
            name = name,
            icon = icon,
            color = color,
            isCustom = isCustom,
            sortOrder = sortOrder
        )
    }
}

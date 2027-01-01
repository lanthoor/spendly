package dev.lanthoor.spendly.data.repository

import dev.lanthoor.spendly.data.local.dao.CategoryDao
import dev.lanthoor.spendly.data.local.entities.CategoryEntity
import dev.lanthoor.spendly.testing.RecordingDatabase
import dev.lanthoor.spendly.testing.unused
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** What the moves do to the rows is covered against a real database on the emulator. */
class CategoryRepositoryImplTest {
    private val categories = listOf(
        category(1, isCustom = false),
        category(20, isCustom = true),
    )
    private val calls = mutableListOf<String>()
    private val dao = object : CategoryDao by unused() {
        override suspend fun findById(categoryId: Long) = categories.find { it.id == categoryId }
        override suspend fun moveExpenses(from: Long, to: Long) { calls += "expenses $from $to" }
        override suspend fun moveIncome(from: Long, to: Long) { calls += "income $from $to" }
        override suspend fun moveRecurringTransactions(from: Long, to: Long) { calls += "recurring $from $to" }
        override suspend fun addBudgetAmounts(from: Long, to: Long) { calls += "add budgets $from $to" }
        override suspend fun moveBudgets(from: Long, to: Long) { calls += "move budgets $from $to" }
        override suspend fun delete(category: CategoryEntity) { calls += "delete ${category.id}" }
    }
    private val database = RecordingDatabase(dao)
    private val repository = CategoryRepositoryImpl(dao, database)

    @Test
    fun `everything moves to the replacement before the category goes, in one transaction`() = runBlocking {
        repository.deleteCategory(20, 1)

        assertEquals(
            listOf("expenses 20 1", "income 20 1", "recurring 20 1", "add budgets 20 1", "move budgets 20 1", "delete 20"),
            calls,
        )
        assertEquals(listOf("begin", "commit", "end"), database.steps)
    }

    @Test
    fun `a category that is already gone changes nothing`() = runBlocking {
        repository.deleteCategory(99, 1)

        assertEquals(emptyList<String>(), calls)
    }

    @Test
    fun `a predefined category cannot be deleted`() = assertRefused(1, 20)

    @Test
    fun `a category cannot replace itself`() = assertRefused(20, 20)

    @Test
    fun `the replacement has to exist`() = assertRefused(20, 99)

    private fun assertRefused(categoryId: Long, replacementId: Long) {
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { repository.deleteCategory(categoryId, replacementId) }
        }
        assertEquals(emptyList<String>(), calls)
    }

    private fun category(id: Long, isCustom: Boolean) =
        CategoryEntity(id = id, name = "Category $id", icon = "category", color = 0, isCustom = isCustom, sortOrder = 1)
}

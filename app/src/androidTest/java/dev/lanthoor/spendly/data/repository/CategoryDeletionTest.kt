package dev.lanthoor.spendly.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.lanthoor.spendly.data.local.SpendlyDatabase
import dev.lanthoor.spendly.utils.TestDataBuilders
import dev.lanthoor.spendly.utils.createTestDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CategoryDeletionTest {

    private lateinit var database: SpendlyDatabase
    private lateinit var repository: CategoryRepositoryImpl

    private var gone = 0L
    private var kept = 0L
    private var other = 0L

    @Before
    fun setUp() = runBlocking {
        database = createTestDatabase()
        repository = CategoryRepositoryImpl(database.categoryDao(), database)
        database.accountDao().insert(TestDataBuilders.createTestAccountEntity(id = 1))
        gone = category("Pets")
        kept = category("Groceries")
        other = category("Travel")
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun deleteCategory_movesTransactionsAndRecurringEntries() = runBlocking {
        database.expenseDao().insert(TestDataBuilders.createTestExpenseEntity(categoryId = gone))
        database.incomeDao().insert(TestDataBuilders.createTestIncomeEntity(categoryId = gone))
        database.recurringTransactionDao().insert(TestDataBuilders.createTestRecurringTransactionEntity(categoryId = gone))

        repository.deleteCategory(gone, kept)

        assertNull(database.categoryDao().findById(gone))
        assertEquals(listOf(kept), database.expenseDao().getAllSnapshot().map { it.categoryId })
        assertEquals(listOf(kept), database.incomeDao().getAllSnapshot().map { it.categoryId })
        assertEquals(listOf(kept), database.recurringTransactionDao().getAllSnapshot().map { it.categoryId })
    }

    @Test
    fun deleteCategory_addsBudgetsOfTheSameMonthAndMovesTheRest() = runBlocking {
        budget(gone, amount = 200, month = 1, year = 2027, alerted = true)
        budget(kept, amount = 500, month = 1, year = 2027, alerted = true)
        budget(gone, amount = 300, month = 2, year = 2027, alerted = true)
        budget(kept, amount = 700, month = 1, year = 2026, alerted = true)
        budget(other, amount = 900, month = 1, year = 2027, alerted = true)
        budget(null, amount = 5000, month = 1, year = 2027, alerted = true)

        repository.deleteCategory(gone, kept)

        val budgets = database.budgetDao().getAllSnapshot()
            .associate { Triple(it.categoryId, it.month, it.year) to (it.amount to it.notification75Sent) }
        assertEquals(
            mapOf(
                Triple(kept, 1, 2027) to (700L to false),
                Triple(kept, 2, 2027) to (300L to true),
                Triple(kept, 1, 2026) to (700L to true),
                Triple(other, 1, 2027) to (900L to true),
                Triple(null, 1, 2027) to (5000L to true),
            ),
            budgets,
        )
    }

    @Test
    fun deleteCategory_canLeaveItsBudgetsToGoWithIt() = runBlocking {
        budget(gone, amount = 200, month = 1, year = 2027, alerted = false)
        budget(kept, amount = 500, month = 1, year = 2027, alerted = false)

        repository.deleteCategory(gone, kept, combineBudgets = false)

        assertEquals(listOf(kept to 500L), database.budgetDao().getAllSnapshot().map { it.categoryId to it.amount })
    }

    @Test
    fun renamingACategory_renamesOnlyTheDescriptionsThatWereItsName() = runBlocking {
        val expenses = database.expenseDao()
        expenses.insert(TestDataBuilders.createTestExpenseEntity(categoryId = gone, description = "Pets"))
        expenses.insert(TestDataBuilders.createTestExpenseEntity(categoryId = gone, description = "Vet"))
        expenses.insert(TestDataBuilders.createTestExpenseEntity(categoryId = kept, description = "Pets"))
        database.incomeDao().insert(TestDataBuilders.createTestIncomeEntity(categoryId = gone, description = "Pets"))
        database.recurringTransactionDao().insert(
            TestDataBuilders.createTestRecurringTransactionEntity(categoryId = gone, description = "Pets")
        )
        val stored = repository.getCategoryById(gone).first()!!

        repository.updateCategory(stored.copy(name = "Animals"))

        assertEquals(
            listOf("Animals", "Pets", "Vet"),
            expenses.getAllSnapshot().map { it.description }.sorted(),
        )
        assertEquals("Animals", database.incomeDao().getAllSnapshot().single().description)
        assertEquals("Animals", database.recurringTransactionDao().getAllSnapshot().single().description)
    }

    private suspend fun category(name: String) =
        database.categoryDao().insert(TestDataBuilders.createTestCategoryEntity(name = name, isCustom = true))

    private suspend fun budget(categoryId: Long?, amount: Long, month: Int, year: Int, alerted: Boolean) {
        database.budgetDao().insert(
            TestDataBuilders.createTestBudgetEntity(
                categoryId = categoryId,
                amount = amount,
                month = month,
                year = year,
                notification75Sent = alerted,
            )
        )
    }
}

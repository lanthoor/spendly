package dev.lanthoor.spendly.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.lanthoor.spendly.data.local.SpendlyDatabase
import dev.lanthoor.spendly.utils.TestDataBuilders
import dev.lanthoor.spendly.utils.createTestDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AccountDeletionTest {
    private lateinit var database: SpendlyDatabase
    private lateinit var repository: AccountRepositoryImpl
    private var card = 0L

    @Before
    fun setUp() = runBlocking {
        database = createTestDatabase()
        repository = AccountRepositoryImpl(database.accountDao())
        card = database.accountDao().insert(TestDataBuilders.createTestAccountEntity(name = "Travel card"))
        val category = database.categoryDao().insert(TestDataBuilders.createTestCategoryEntity())
        database.expenseDao().insert(TestDataBuilders.createTestExpenseEntity(accountId = card))
        database.incomeDao().insert(TestDataBuilders.createTestIncomeEntity(accountId = card))
        database.recurringTransactionDao().insert(
            TestDataBuilders.createTestRecurringTransactionEntity(categoryId = category, accountId = card)
        )
        Unit
    }

    @After
    fun tearDown() = database.close()

    @Test
    fun deletingAnAccount_movesEverythingToTheOtherOne() = runBlocking {
        repository.deleteAccount(card, DEFAULT)

        assertNull(database.accountDao().getAccountById(card).first())
        assertEquals(listOf(DEFAULT, DEFAULT, DEFAULT), accountsInUse())
    }

    /** The account itself goes last, so everything has been moved by the time this fails. */
    @Test
    fun aFailurePartway_leavesTheAccountAndItsTransactions() = runBlocking {
        database.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER refuse BEFORE DELETE ON accounts BEGIN SELECT RAISE(ABORT, 'refused'); END"
        )

        assertThrows(Exception::class.java) { runBlocking { repository.deleteAccount(card, DEFAULT) } }

        assertNotNull(database.accountDao().getAccountById(card).first())
        assertEquals(listOf(card, card, card), accountsInUse())
    }

    /** The account of the expense, the income and the recurring transaction. */
    private suspend fun accountsInUse() = listOf(
        database.expenseDao().getAllSnapshot().single().accountId,
        database.incomeDao().getAllSnapshot().single().accountId,
        database.recurringTransactionDao().getAllSnapshot().single().accountId
    )

    private companion object {
        const val DEFAULT = 1L
    }
}

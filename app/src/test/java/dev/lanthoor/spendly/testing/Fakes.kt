package dev.lanthoor.spendly.testing

import dev.lanthoor.spendly.core.model.finance.IncomeSource
import dev.lanthoor.spendly.core.ui.format.startMillis
import dev.lanthoor.spendly.domain.model.Account
import dev.lanthoor.spendly.domain.model.Budget
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.domain.model.Expense
import dev.lanthoor.spendly.domain.model.Income
import dev.lanthoor.spendly.domain.model.RecurringTransaction
import dev.lanthoor.spendly.domain.repository.AccountRepository
import dev.lanthoor.spendly.domain.repository.BudgetRepository
import dev.lanthoor.spendly.domain.repository.CategoryRepository
import dev.lanthoor.spendly.domain.repository.ExpenseRepository
import dev.lanthoor.spendly.domain.repository.IncomeRepository
import dev.lanthoor.spendly.domain.repository.RecurringTransactionRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.rules.ExternalResource
import java.io.IOException
import java.lang.reflect.Proxy
import java.time.LocalDate

/**
 * Runs view models without an Android main thread. Create them inside a test or `by lazy`: a field is
 * set before this rule starts, and its view model would work on a background thread instead.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MainThreadRule : ExternalResource() {
    override fun before() = Dispatchers.setMain(UnconfinedTestDispatcher())
    override fun after() = Dispatchers.resetMain()
}

/** The first value that matches. Fails after a while if none comes. */
fun <T> Flow<T>.await(matches: (T) -> Boolean = { true }): T =
    runBlocking { withTimeout(5_000) { first(matches) } }

/** A stand-in whose functions a test doesn't expect to be called. */
inline fun <reified T : Any> unused(): T = Proxy.newProxyInstance(
    T::class.java.classLoader,
    arrayOf(T::class.java)
) { _, method, _ -> error("Unexpected call to ${method.name}") } as T

/** Rows kept in memory. While [isBroken], reading and writing fail the way a full disk would. */
class Table<T>(rows: List<T>, private val idOf: (T) -> Long) {
    private val rows = MutableStateFlow(rows)
    var isBroken = false
    val all: List<T> get() = rows.value
    val flow: Flow<List<T>> = this.rows.map { check(); it }

    fun find(id: Long): Flow<T?> = flow.map { list -> list.find { idOf(it) == id } }

    fun add(row: T): Long {
        check()
        rows.value += row
        return idOf(row)
    }

    fun replace(row: T) {
        check()
        rows.value = rows.value.map { if (idOf(it) == idOf(row)) row else it }
    }

    fun remove(id: Long) {
        check()
        rows.value = rows.value.filter { idOf(it) != id }
    }

    private fun check() {
        if (isBroken) throw IOException("The disk is full")
    }
}

class FakeExpenses(vararg rows: Expense) : ExpenseRepository by unused() {
    val table = Table(rows.toList()) { it.id }
    override fun getAllExpenses() = table.flow
    override fun getExpenseById(id: Long) = table.find(id)
    override suspend fun insertExpense(expense: Expense): Long {
        table.add(expense.copy(id = NEW_ID))
        return NEW_ID
    }
    override suspend fun updateExpense(expense: Expense) = table.replace(expense)
    override suspend fun deleteExpense(expense: Expense) = table.remove(expense.id)
    override suspend fun setSmsReviewed(id: Long, reviewed: Boolean) =
        table.replace(table.all.first { it.id == id }.copy(smsReviewed = reviewed))
}

class FakeIncomes(vararg rows: Income) : IncomeRepository by unused() {
    val table = Table(rows.toList()) { it.id }
    override fun getAllIncome() = table.flow
    override fun getIncomeById(id: Long) = table.find(id)
    override suspend fun insertIncome(income: Income) = table.add(income)
    override suspend fun updateIncome(income: Income) = table.replace(income)
    override suspend fun deleteIncome(income: Income) = table.remove(income.id)
    override suspend fun setSmsReviewed(id: Long, reviewed: Boolean) =
        table.replace(table.all.first { it.id == id }.copy(smsReviewed = reviewed))
}

class FakeAccounts(vararg rows: Account = Account.PREDEFINED.toTypedArray()) : AccountRepository by unused() {
    val table = Table(rows.toList()) { it.id }
    var deletedInto: Pair<Long, Long>? = null
    override fun getAllAccounts() = table.flow
    override suspend fun insertAccount(account: Account) = table.add(account)
    override suspend fun updateAccount(account: Account) = table.replace(account)
    override suspend fun isAccountNameUnique(name: String, excludeId: Long?) =
        table.all.none { it.name == name && it.id != excludeId }
    override suspend fun deleteAccount(accountId: Long, replacementAccountId: Long) {
        table.remove(accountId)
        deletedInto = accountId to replacementAccountId
    }
}

class FakeBudgets(vararg rows: Budget) : BudgetRepository by unused() {
    val table = Table(rows.toList()) { it.id }
    override fun getAllBudgets() = table.flow
    override fun getBudgetsForMonth(month: Int, year: Int) =
        table.flow.map { list -> list.filter { it.month == month && it.year == year } }
    override suspend fun insertBudget(budget: Budget) = table.add(budget)
    override suspend fun updateBudget(budget: Budget) = table.replace(budget)
    override suspend fun deleteBudget(budget: Budget) = table.remove(budget.id)
}

class FakeRecurring(vararg rows: RecurringTransaction) : RecurringTransactionRepository by unused() {
    val table = Table(rows.toList()) { it.id }
    override fun getAllRecurringTransactions() = table.flow
    override suspend fun insertRecurringTransaction(recurringTransaction: RecurringTransaction) =
        table.add(recurringTransaction)
    override suspend fun updateRecurringTransaction(recurringTransaction: RecurringTransaction) =
        table.replace(recurringTransaction)
    override suspend fun deleteRecurringTransaction(recurringTransaction: RecurringTransaction) =
        table.remove(recurringTransaction.id)
}

class FakeCategories : CategoryRepository by unused() {
    val table = Table(Category.PREDEFINED) { it.id }
    override fun getAllCategories() = table.flow
}

/** The id the fake database gives a new expense. */
const val NEW_ID = 900L

val today: Long = LocalDate.now().startMillis()

fun expense(id: Long, rupees: Long, categoryId: Long = 1, accountId: Long = 1, date: Long = today) = Expense(
    id = id, amount = rupees * 100, categoryId = categoryId, date = date, description = "Expense $id",
    accountId = accountId, createdAt = 1, modifiedAt = 1
)

fun smsExpense(id: Long, date: Long = today) =
    expense(id, rupees = 10, date = date).copy(smsBody = "Rs.10 spent", smsTimestamp = date, smsReviewed = false)

fun income(id: Long, rupees: Long, categoryId: Long = 101, accountId: Long = 1, date: Long = today) = Income(
    id = id, amount = rupees * 100, categoryId = categoryId, source = IncomeSource.SALARY, date = date,
    description = "Income $id", accountId = accountId, isRecurring = false, linkedExpenseId = null,
    createdAt = 1, modifiedAt = 1
)

fun recurring(id: Long, accountId: Long = 1) = RecurringTransaction(
    id = id, transactionType = "EXPENSE", amount = 50_000, categoryId = 3, accountId = accountId,
    description = "Rent", frequency = "MONTHLY", nextDate = today, lastProcessed = null, createdAt = 1, modifiedAt = 1
)

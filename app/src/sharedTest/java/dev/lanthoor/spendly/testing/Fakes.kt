package dev.lanthoor.spendly.testing

import dev.lanthoor.spendly.domain.usecase.transactions.AiEnrichmentEngine
import dev.lanthoor.spendly.domain.usecase.transactions.EnrichSmsTransactionsUseCase
import androidx.lifecycle.SavedStateHandle
import dev.lanthoor.spendly.core.model.finance.IncomeSource
import dev.lanthoor.spendly.core.model.preferences.YearType
import dev.lanthoor.spendly.core.model.preferences.AiEnrichmentSettings
import dev.lanthoor.spendly.core.model.preferences.AiModelAvailability
import dev.lanthoor.spendly.core.model.preferences.AppColorScheme
import dev.lanthoor.spendly.core.model.preferences.AppTheme
import dev.lanthoor.spendly.core.model.preferences.LockTimeout
import dev.lanthoor.spendly.core.ui.format.startMillis
import dev.lanthoor.spendly.domain.model.Account
import dev.lanthoor.spendly.domain.model.Budget
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.domain.model.Expense
import dev.lanthoor.spendly.domain.model.Income
import dev.lanthoor.spendly.domain.model.Receipt
import dev.lanthoor.spendly.domain.model.RecurringTransaction
import dev.lanthoor.spendly.domain.model.TransactionAiEnrichment
import dev.lanthoor.spendly.domain.model.ai.AiModelAvailabilityResult
import dev.lanthoor.spendly.domain.repository.AccountRepository
import dev.lanthoor.spendly.domain.repository.BudgetRepository
import dev.lanthoor.spendly.domain.repository.CategoryRepository
import dev.lanthoor.spendly.domain.repository.ExpenseRepository
import dev.lanthoor.spendly.domain.repository.IncomeRepository
import dev.lanthoor.spendly.domain.repository.PreferencesRepository
import dev.lanthoor.spendly.domain.repository.ReceiptRepository
import dev.lanthoor.spendly.domain.repository.RecurringTransactionRepository
import dev.lanthoor.spendly.domain.repository.ScreenLockRepository
import dev.lanthoor.spendly.domain.repository.SmsScanner
import dev.lanthoor.spendly.domain.repository.TransactionAiEnrichmentRepository
import dev.lanthoor.spendly.domain.repository.TransactionAiModelGateway
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.lang.reflect.Proxy
import java.time.LocalDate

/** The first value that matches. Fails after a while if none comes. */
fun <T> Flow<T>.await(matches: (T) -> Boolean = { true }): T =
    runBlocking { withTimeout(5_000) { first(matches) } }

/** The saved state as the app would get it back after Android had closed it. */
fun SavedStateHandle.afterRestart() = SavedStateHandle(keys().associateWith { get<Any?>(it) })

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
    override fun getExpensesByDateRange(startDate: Long, endDate: Long) =
        table.flow.map { list -> list.filter { it.date in startDate..endDate } }
    override fun getExpenseById(id: Long) = table.find(id)
    override suspend fun insertExpense(expense: Expense): Long {
        table.add(expense.copy(id = NEW_ID))
        return NEW_ID
    }
    override suspend fun updateExpense(expense: Expense) = table.replace(expense)
    override suspend fun deleteExpense(expense: Expense) = table.remove(expense.id)
    override suspend fun setSmsReviewed(id: Long, reviewed: Boolean) =
        table.replace(table.all.first { it.id == id }.copy(smsReviewed = reviewed))
    override suspend fun getExpensesByIds(ids: List<Long>) = table.all.filter { it.id in ids }
    override suspend fun getSmsLinkedExpensesSince(minSmsTimestamp: Long) = table.all.filter { it.isFromSms }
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
    override suspend fun getIncomeByIds(ids: List<Long>) = table.all.filter { it.id in ids }
    override suspend fun getSmsLinkedIncomeSince(minSmsTimestamp: Long) = table.all.filter { it.isFromSms }
}

class FakeAccounts(vararg rows: Account = Account.PREDEFINED.toTypedArray()) : AccountRepository by unused() {
    val table = Table(rows.toList()) { it.id }
    var deletedInto: Pair<Long, Long>? = null
    override fun getAllAccounts() = table.flow
    override fun getAccountById(id: Long) = table.find(id)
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
    override fun getBudgetById(id: Long) = table.find(id)
    override fun getBudgetsForMonth(month: Int, year: Int) =
        table.flow.map { list -> list.filter { it.month == month && it.year == year } }
    override suspend fun insertBudget(budget: Budget) = table.add(budget)
    override suspend fun updateBudget(budget: Budget) = table.replace(budget)
    override suspend fun deleteBudget(budget: Budget) = table.remove(budget.id)
}

class FakeRecurring(vararg rows: RecurringTransaction) : RecurringTransactionRepository by unused() {
    val table = Table(rows.toList()) { it.id }
    override suspend fun inTransaction(block: suspend () -> Unit) = block()
    override fun getRecurringTransactionById(id: Long) = table.flow.map { rows -> rows.find { it.id == id } }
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
    override fun getCategoryById(id: Long) = table.find(id)
    override suspend fun insertCategory(category: Category): Long {
        table.add(category.copy(id = NEW_ID))
        return NEW_ID
    }
    override suspend fun updateCategory(category: Category) = table.replace(category)
    override suspend fun isCategoryNameUnique(name: String, excludingId: Long) =
        table.all.none { it.id != excludingId && it.name.equals(name, ignoreCase = true) }

    /** What was deleted, what took over, and whether the budgets were combined. */
    var deleted: Triple<Long, Long, Boolean>? = null
    override suspend fun deleteCategory(categoryId: Long, replacementCategoryId: Long, combineBudgets: Boolean) {
        table.remove(categoryId)
        deleted = Triple(categoryId, replacementCategoryId, combineBudgets)
    }
}

/** Settings kept in memory. The phone has AI only when [ai] says so. */
class FakePreferences : PreferencesRepository by unused() {
    val appTheme = MutableStateFlow(AppTheme.SYSTEM)
    val scheme = MutableStateFlow(AppColorScheme.INDIGO)
    val readsSms = MutableStateFlow(false)
    val isLockOn = MutableStateFlow(false)
    val timeout = MutableStateFlow(LockTimeout.IMMEDIATELY)
    val ai = MutableStateFlow(AiEnrichmentSettings(true, AiModelAvailability.UNKNOWN, null, null, null, 1, 20))
    override fun getTheme() = appTheme
    override suspend fun setTheme(theme: AppTheme) { appTheme.value = theme }
    override fun getColorScheme() = scheme
    override suspend fun setColorScheme(scheme: AppColorScheme) { this.scheme.value = scheme }
    override fun getSmsAutoDetectionEnabled() = readsSms
    override suspend fun setSmsAutoDetectionEnabled(enabled: Boolean) { readsSms.value = enabled }
    override fun getAppLockEnabled() = isLockOn
    override suspend fun setAppLockEnabled(enabled: Boolean) {
        isLockOn.value = enabled
        if (enabled) widgetsLocked.value = null
    }

    /** What was chosen about widgets, or null to follow the app lock. */
    val widgetsLocked = MutableStateFlow<Boolean?>(null)
    override fun getWidgetsLocked() = combine(widgetsLocked, isLockOn) { chosen, isOn -> chosen ?: isOn }
    override suspend fun setWidgetsLocked(locked: Boolean) { widgetsLocked.value = locked }
    override fun getLockTimeout() = timeout
    override suspend fun setLockTimeout(timeout: LockTimeout) { this.timeout.value = timeout }
    override fun getAiEnrichmentSettings() = ai
    val year = MutableStateFlow(YearType.FINANCIAL)
    override fun getYearType() = year
    override suspend fun setYearType(yearType: YearType) { year.value = yearType }
    override suspend fun setAiEnrichmentEnabled(enabled: Boolean) = ai.update { it.copy(enabled = enabled) }
    override suspend fun setAiPromptVersion(promptVersion: Int) = ai.update { it.copy(promptVersion = promptVersion) }
    override suspend fun setAiModelAvailability(
        availability: AiModelAvailability,
        checkedAt: Long,
        baseModelName: String?,
        lastErrorCode: String?
    ) = ai.update { it.copy(availability = availability, lastErrorCode = lastErrorCode) }
}

class FakeAiDetails : TransactionAiEnrichmentRepository by unused() {
    val rows = MutableStateFlow(emptyList<TransactionAiEnrichment>())
    override fun observeAll() = rows
}

/** The phone's own AI. It answers whether it is there, but never improves anything. */
class FakeAi(
    var availability: AiModelAvailability = AiModelAvailability.UNAVAILABLE,
    var errorCode: String? = null
) : TransactionAiModelGateway by unused() {
    val askedToDownload = mutableListOf<Boolean>()
    override suspend fun checkAvailability(mayDownload: Boolean): AiModelAvailabilityResult {
        askedToDownload += mayDownload
        return AiModelAvailabilityResult(availability, null, errorCode)
    }
}

/** The use case behind the AI details, over [preferences] and the phone's [ai]. */
fun fakeEnrichment(preferences: FakePreferences, ai: FakeAi = FakeAi()) = EnrichSmsTransactionsUseCase(
    FakeCategories(), FakeExpenses(), FakeIncomes(), preferences, FakeAiDetails(), ai, AiEnrichmentEngine()
)

class FakeReceipts(vararg rows: Receipt) : ReceiptRepository by unused() {
    val table = Table(rows.toList()) { it.id }
    override fun getReceiptsByExpense(expenseId: Long) = table.flow.map { list -> list.filter { it.expenseId == expenseId } }
    override suspend fun insertReceipt(receipt: Receipt) = table.add(receipt.copy(id = NEW_ID))
    override suspend fun deleteReceipt(receipt: Receipt) = table.remove(receipt.id)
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

/** A phone whose screen lock can be added and removed. */
class FakeScreenLock(var isSet: Boolean = true) : ScreenLockRepository {
    override fun hasScreenLock() = isSet
}

/** Counts the scans asked for. As the real one does, it keeps the one that is running. */
class FakeSmsScanner : SmsScanner {
    override val isScanning = MutableStateFlow(false)
    var started = 0

    override fun start() {
        if (!isScanning.value) started++
        isScanning.value = true
    }
}

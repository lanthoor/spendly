package dev.lanthoor.spendly.ui.screens.editor

import dev.lanthoor.spendly.domain.usecase.spending.netOfRefunds
import dev.lanthoor.spendly.di.DefaultDispatcher
import dev.lanthoor.spendly.di.IoDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import android.net.Uri
import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.lanthoor.spendly.core.model.finance.TransactionType
import dev.lanthoor.spendly.core.time.AppClock
import dev.lanthoor.spendly.core.ui.format.toLocalDate
import dev.lanthoor.spendly.di.ApplicationScope
import dev.lanthoor.spendly.domain.model.Account
import dev.lanthoor.spendly.domain.model.Budget
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.domain.model.Expense
import dev.lanthoor.spendly.domain.model.Income
import dev.lanthoor.spendly.domain.model.Receipt
import dev.lanthoor.spendly.domain.repository.AccountRepository
import dev.lanthoor.spendly.domain.repository.BudgetRepository
import dev.lanthoor.spendly.domain.repository.CategoryRepository
import dev.lanthoor.spendly.domain.repository.ExpenseRepository
import dev.lanthoor.spendly.domain.repository.IncomeRepository
import dev.lanthoor.spendly.domain.repository.ReceiptRepository
import dev.lanthoor.spendly.domain.usecase.dashboard.DashboardCalculators
import dev.lanthoor.spendly.ui.components.forget
import dev.lanthoor.spendly.ui.components.keep
import dev.lanthoor.spendly.utils.BudgetNotificationService
import dev.lanthoor.spendly.utils.ReceiptStore
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The lists the pickers choose from. */
data class EditorChoices(
    val categories: List<Category> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val expenses: List<Expense> = emptyList(),
    val budgets: List<Budget> = emptyList(),
    /** Income linked to an expense it pays back, newest first. */
    val refunds: List<Income> = emptyList()
)

enum class EditorStatus { LOADING, READY, NOT_FOUND }

/** What happened, told once. A receipt can fail on its own; the expense is saved either way. */
enum class EditorEvent {
    SAVED, SAVED_WITHOUT_RECEIPT, SAVE_FAILED, DELETED, DELETE_FAILED, RECEIPT_FAILED, RECEIPT_DELETE_FAILED;

    /** True when there is nothing left to do on the screen. */
    val isDone: Boolean get() = this == SAVED || this == SAVED_WITHOUT_RECEIPT || this == DELETED
}

/** Adds an expense or income, or edits the one named in the route. */
@HiltViewModel
class TransactionEditorViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val expenseRepository: ExpenseRepository,
    private val incomeRepository: IncomeRepository,
    private val receiptRepository: ReceiptRepository,
    private val receiptStore: ReceiptStore,
    private val budgetNotificationService: BudgetNotificationService,
    @param:ApplicationScope private val appScope: CoroutineScope,
    categoryRepository: CategoryRepository,
    accountRepository: AccountRepository,
    budgetRepository: BudgetRepository,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    @param:DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher = Dispatchers.Default
) : ViewModel() {
    private val expenseId: Long? = savedState[ARG_EXPENSE_ID]
    private val incomeId: Long? = savedState[ARG_INCOME_ID]
    private val isNew = expenseId == null && incomeId == null
    private var originalExpense: Expense? = null
    private var originalIncome: Income? = null

    /** The form as it opened: blank, or as the transaction was saved. */
    private var start = TransactionForm(date = openedAt())

    /** A new transaction comes back at once. A saved one does once it has been read again. */
    private val _form = MutableStateFlow(if (isNew) start.withKept(savedState) else start)
    val form: StateFlow<TransactionForm> = _form.asStateFlow()

    private var isSaved = false

    private val _status = MutableStateFlow(EditorStatus.READY)
    val status: StateFlow<EditorStatus> = _status.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _events = Channel<EditorEvent>(Channel.BUFFERED)
    val events: Flow<EditorEvent> = _events.receiveAsFlow()

    /** Receipts chosen before the expense exists. They are attached once it is saved. */
    private val _pendingReceipts =
        MutableStateFlow<List<Uri>>(savedState.get<ArrayList<Uri>>(KEY_RECEIPTS).orEmpty())
    val pendingReceipts: StateFlow<List<Uri>> = _pendingReceipts.asStateFlow()

    val receipts: StateFlow<List<Receipt>> =
        (expenseId?.let(receiptRepository::getReceiptsByExpense) ?: flowOf(emptyList())).asState(emptyList())

    val choices: StateFlow<EditorChoices> = combine(
        categoryRepository.getAllCategories(),
        accountRepository.getAllAccounts(),
        expenseRepository.getAllExpenses(),
        budgetRepository.getAllBudgets(),
        incomeRepository.getAllIncome().map { incomes -> incomes.filter { it.linkedExpenseId != null } },
        ::EditorChoices
    )
        // Loading and sorting every record would hold up the screen
        .flowOn(defaultDispatcher)
        .asState(EditorChoices())

    /** The refunds of the expense being edited. A new one has none, as every refund names a saved one. */
    val refunds: StateFlow<List<Income>> =
        choices.map { choices -> choices.refunds.filter { it.linkedExpenseId == expenseId } }.asState(emptyList())

    /** What is left of the chosen category's budget, not counting this transaction; null without one. */
    val budgetLeft: StateFlow<Long?> = combine(_form, choices) { form, choices ->
        if (form.type == TransactionType.EXPENSE) choices.budgetLeft(form, expenseId) else null
    }.flowOn(defaultDispatcher).asState(null)

    init {
        load()
    }

    fun load() {
        if (isNew) return
        _status.value = EditorStatus.LOADING
        viewModelScope.launch {
            val loaded = attempt("load the transaction") {
                expenseId?.let { id ->
                    expenseRepository.getExpenseById(id).first()?.also { originalExpense = it }?.let(TransactionForm::of)
                } ?: incomeId?.let { id ->
                    incomeRepository.getIncomeById(id).first()?.also { originalIncome = it }?.let(TransactionForm::of)
                }
            }
            if (loaded != null) {
                start = loaded
                _form.value = loaded.withKept(savedState)
            }
            _status.value = if (loaded != null) EditorStatus.READY else EditorStatus.NOT_FOUND
        }
    }

    fun update(change: (TransactionForm) -> TransactionForm) {
        _form.update(change)
        keepForm()
    }

    /**
     * Keeps what was typed, picked and attached in case Android closes the app. Nothing is kept while the
     * transaction is being saved or deleted, so that one already stored can't come back to be stored twice.
     */
    private fun keepForm() {
        if (_isSaving.value) return
        _form.value.keepIn(savedState, start)
        savedState.keep(KEY_RECEIPTS, ArrayList(_pendingReceipts.value), ArrayList<Uri>())
    }

    private fun forgetForm() = savedState.forget(TransactionForm.SAVED_KEYS + KEY_RECEIPTS)

    /**
     * The date of a new transaction until another is picked: when its screen first opened, moved to the
     * day it was opened for if there is one.
     */
    private fun openedAt(): Long = savedState.get<Long>(KEY_OPENED)
        ?: AppClock.millis().onAskedDay().also { savedState[KEY_OPENED] = it }

    private fun Long.onAskedDay(): Long {
        val day = savedState.get<Long>(ARG_DAY)?.takeIf { it >= 0 } ?: return this
        return Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault())
            .with(LocalDate.ofEpochDay(day))
            .toInstant()
            .toEpochMilli()
    }

    /**
     * True when closing the screen would lose something. A receipt added or removed while editing is
     * saved at once, so only the ones waiting for a new expense count.
     */
    fun hasChanges(form: TransactionForm, pendingReceipts: Int = 0): Boolean =
        !isSaved && (form.differsFrom(start) || pendingReceipts > 0)

    fun save() {
        if (_isSaving.value) return
        _isSaving.value = true
        forgetForm()
        viewModelScope.launch {
            val result = attempt("save the transaction") { store() } ?: EditorEvent.SAVE_FAILED
            isSaved = result.isDone
            _isSaving.value = false
            if (!isSaved) keepForm()
            // Told last, so whoever hears it finds the form already kept
            _events.send(result)
        }
    }

    private suspend fun store(): EditorEvent? {
        val form = _form.value
        val categories = choices.first { it.categories.isNotEmpty() }.categories
        val now = System.currentTimeMillis()
        if (form.type == TransactionType.INCOME) {
            val income = form.toIncome(categories, now, originalIncome) ?: return null
            if (originalIncome == null) incomeRepository.insertIncome(income) else incomeRepository.updateIncome(income)
            return EditorEvent.SAVED
        }
        val expense = form.toExpense(categories, now, originalExpense) ?: return null
        val id = if (originalExpense == null) {
            expenseRepository.insertExpense(expense)
        } else {
            expenseRepository.updateExpense(expense)
            expense.id
        }
        // Runs on after this screen has closed
        appScope.launch(ioDispatcher) {
            attempt("check the budgets") { budgetNotificationService.checkBudgetsAndNotify() }
        }
        val areAttached = _pendingReceipts.value.map { receiptStore.addReceipt(id, it).isSuccess }.all { it }
        return if (areAttached) EditorEvent.SAVED else EditorEvent.SAVED_WITHOUT_RECEIPT
    }

    /** Attaches a receipt now when editing, or keeps it until the new expense is saved. */
    fun addReceipt(uri: Uri) {
        if (expenseId == null) {
            _pendingReceipts.update { it + uri }
            keepForm()
            return
        }
        viewModelScope.launch {
            if (receiptStore.addReceipt(expenseId, uri).isFailure) _events.send(EditorEvent.RECEIPT_FAILED)
        }
    }

    fun clearPendingReceipts() {
        val removed = _pendingReceipts.value
        _pendingReceipts.value = emptyList()
        keepForm()
        appScope.launch { receiptStore.discardPhotos(removed) }
    }

    /** The form is being closed unsaved. While it is being saved, its photos are still being attached. */
    fun discard() {
        if (!_isSaving.value) clearPendingReceipts()
    }

    fun deleteReceipt(receipt: Receipt) {
        viewModelScope.launch {
            if (receiptStore.deleteReceipt(receipt).isFailure) _events.send(EditorEvent.RECEIPT_DELETE_FAILED)
        }
    }

    fun delete() {
        forgetForm()
        viewModelScope.launch {
            val isDeleted = attempt("delete the transaction") {
                originalExpense?.let { expenseRepository.deleteExpense(it) }
                originalIncome?.let { incomeRepository.deleteIncome(it) }
                true
            }
            if (isDeleted != true) keepForm()
            _events.send(if (isDeleted == true) EditorEvent.DELETED else EditorEvent.DELETE_FAILED)
        }
    }

    private fun <T> Flow<T>.asState(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MILLIS), initial)

    private suspend fun <T> attempt(what: String, action: suspend () -> T): T? = try {
        withContext(ioDispatcher) { action() }
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        Log.e(TAG, "Couldn't $what", e)
        null
    }

    companion object {
        const val ARG_EXPENSE_ID = "expenseId"
        const val ARG_INCOME_ID = "incomeId"
        const val ARG_DAY = "day"
        private const val TAG = "TransactionEditor"
        private const val KEY_OPENED = "form.opened"
        private const val KEY_RECEIPTS = "form.receipts"
        private const val STOP_AFTER_MILLIS = 5_000L
    }
}

/** [editedId] is left out of the spending, because the form still shows its amount. */
internal fun EditorChoices.budgetLeft(form: TransactionForm, editedId: Long?): Long? {
    val month = YearMonth.from(form.date.toLocalDate())
    val spent = netOfRefunds(expenses, refunds).expenses.filter { it.id != editedId && YearMonth.from(it.date.toLocalDate()) == month }
    return DashboardCalculators.toBudgetsWithProgress(budgets, month.monthValue, month.year, categories, spent)
        .find { !it.budget.isOverallBudget() && it.budget.categoryId == form.categoryId }
        ?.let { it.budget.amount - it.currentSpent }
}

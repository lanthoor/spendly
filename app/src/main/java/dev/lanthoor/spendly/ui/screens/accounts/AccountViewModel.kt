package dev.lanthoor.spendly.ui.screens.accounts

import dev.lanthoor.spendly.di.DefaultDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.lanthoor.spendly.domain.model.Account
import dev.lanthoor.spendly.domain.repository.AccountRepository
import dev.lanthoor.spendly.domain.repository.ExpenseRepository
import dev.lanthoor.spendly.domain.repository.IncomeRepository
import dev.lanthoor.spendly.domain.repository.RecurringTransactionRepository
import dev.lanthoor.spendly.ui.components.FormEvent
import dev.lanthoor.spendly.ui.components.restoreSheet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val TAG = "Accounts"
private const val STOP_AFTER_MILLIS = 5_000L

sealed interface AccountListState {
    data object Loading : AccountListState
    data object Error : AccountListState
    data class Success(val accounts: List<AccountSummary>) : AccountListState
}

/** The accounts, and the one being added or changed. */
@HiltViewModel
class AccountViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val accountRepository: AccountRepository,
    expenseRepository: ExpenseRepository,
    incomeRepository: IncomeRepository,
    recurringRepository: RecurringTransactionRepository,
    @param:DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher = Dispatchers.Default
) : ViewModel() {
    private val attempt = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<AccountListState> = attempt.flatMapLatest {
        combine(
            accountRepository.getAllAccounts(),
            expenseRepository.getAllExpenses(),
            incomeRepository.getAllIncome(),
            recurringRepository.getAllRecurringTransactions()
        ) { accounts, expenses, incomes, recurring ->
            val expenseCounts = expenses.groupingBy { it.accountId }.eachCount()
            val incomeCounts = incomes.groupingBy { it.accountId }.eachCount()
            val recurringCounts = recurring.groupingBy { it.accountId }.eachCount()
            AccountListState.Success(
                accounts.map {
                    AccountSummary(
                        account = it,
                        expenseCount = expenseCounts[it.id] ?: 0,
                        incomeCount = incomeCounts[it.id] ?: 0,
                        recurringCount = recurringCounts[it.id] ?: 0
                    )
                }
            ) as AccountListState
        }.catch { error ->
            Log.e(TAG, "Couldn't load accounts", error)
            emit(AccountListState.Error)
        }
    }
        // Loading and sorting every record would hold up the screen
        .flowOn(defaultDispatcher)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MILLIS), AccountListState.Loading)

    private val _form = MutableStateFlow<AccountForm?>(null)

    /** The open sheet, or null when none is. */
    val form: StateFlow<AccountForm?> = _form.asStateFlow()

    private val _events = Channel<FormEvent>(Channel.BUFFERED)
    val events: Flow<FormEvent> = _events.receiveAsFlow()

    init {
        viewModelScope.restoreSheet(ACCOUNT_SHEET, savedState, accountRepository::getAccountById) { account ->
            // Not over a sheet opened by hand in the meantime
            if (_form.value == null) show(AccountForm(account).withKept(savedState))
        }
    }

    /**
     * Shows [form], and keeps it in case Android closes the app. Nothing is kept while it is being saved
     * or deleted, so that one already stored can't come back to be stored twice.
     */
    private fun show(form: AccountForm?) {
        _form.value = form
        if (form == null || form.isBusy) ACCOUNT_SHEET.forget(savedState) else form.keepIn(savedState)
    }

    fun retry() = attempt.update { it + 1 }

    fun open(account: Account? = null) {
        show(AccountForm(account))
    }

    fun close() = show(null)

    fun update(edit: (AccountForm) -> AccountForm) = show(_form.value?.let(edit))

    fun save() {
        val form = _form.value ?: return
        if (!form.canSave) return
        update { it.copy(isBusy = true) }
        viewModelScope.launch {
            try {
                val account = form.toAccount(System.currentTimeMillis())
                if (!accountRepository.isAccountNameUnique(account.name, form.original?.id)) {
                    update { it.copy(isNameTaken = true, isBusy = false) }
                    return@launch
                }
                if (form.original == null) {
                    accountRepository.insertAccount(account)
                } else {
                    accountRepository.updateAccount(account)
                }
                close()
                _events.send(if (form.original == null) FormEvent.ADDED else FormEvent.SAVED)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Couldn't save the account", e)
                update { it.copy(isBusy = false) }
                _events.send(FormEvent.SAVE_FAILED)
            }
        }
    }

    /** Deletes the open account. What is recorded in it moves to [replacementId]. */
    fun delete(replacementId: Long) {
        val account = _form.value?.original ?: return
        update { it.copy(isBusy = true) }
        viewModelScope.launch {
            try {
                accountRepository.deleteAccount(account.id, replacementId)
                close()
                _events.send(FormEvent.DELETED)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Couldn't delete the account", e)
                update { it.copy(isBusy = false) }
                _events.send(FormEvent.DELETE_FAILED)
            }
        }
    }
}

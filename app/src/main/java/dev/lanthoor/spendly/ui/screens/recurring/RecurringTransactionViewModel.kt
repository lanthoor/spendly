package dev.lanthoor.spendly.ui.screens.recurring

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.lanthoor.spendly.domain.model.Account
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.domain.model.RecurringTransaction
import dev.lanthoor.spendly.domain.repository.AccountRepository
import dev.lanthoor.spendly.domain.repository.CategoryRepository
import dev.lanthoor.spendly.domain.repository.RecurringTransactionRepository
import dev.lanthoor.spendly.ui.components.FormEvent
import dev.lanthoor.spendly.ui.components.restoreSheet
import kotlinx.coroutines.CancellationException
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
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val TAG = "Recurring"
private const val STOP_AFTER_MILLIS = 5_000L

sealed interface RecurringListState {
    data object Loading : RecurringListState
    data object Error : RecurringListState
    data class Success(
        val recurring: List<RecurringTransaction>,
        val categories: List<Category>,
        val accounts: List<Account>
    ) : RecurringListState
}

/** The recurring transactions, and the one being added or changed. */
@HiltViewModel
class RecurringTransactionViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val recurringRepository: RecurringTransactionRepository,
    categoryRepository: CategoryRepository,
    accountRepository: AccountRepository
) : ViewModel() {
    private val attempt = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<RecurringListState> = attempt.flatMapLatest {
        combine(
            recurringRepository.getAllRecurringTransactions(),
            categoryRepository.getAllCategories(),
            accountRepository.getAllAccounts()
        ) { recurring, categories, accounts ->
            RecurringListState.Success(recurring, categories, accounts) as RecurringListState
        }.catch { error ->
            Log.e(TAG, "Couldn't load recurring transactions", error)
            emit(RecurringListState.Error)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MILLIS), RecurringListState.Loading)

    private val _form = MutableStateFlow<RecurringForm?>(null)

    /** The open sheet, or null when none is. */
    val form: StateFlow<RecurringForm?> = _form.asStateFlow()

    private val _events = Channel<FormEvent>(Channel.BUFFERED)
    val events: Flow<FormEvent> = _events.receiveAsFlow()

    init {
        viewModelScope.restoreSheet(RECURRING_SHEET, savedState, recurringRepository::getRecurringTransactionById) { row ->
            // Not over a sheet opened by hand in the meantime
            if (_form.value == null) show((row?.let(RecurringForm::of) ?: RecurringForm()).withKept(savedState))
        }
    }

    /**
     * Shows [form], and keeps it in case Android closes the app. Nothing is kept while it is being saved
     * or deleted, so that one already stored can't come back to be stored twice.
     */
    private fun show(form: RecurringForm?) {
        _form.value = form
        if (form == null || form.isBusy) RECURRING_SHEET.forget(savedState) else form.keepIn(savedState)
    }

    fun retry() = attempt.update { it + 1 }

    fun openNew() {
        show(RecurringForm())
    }

    fun open(recurring: RecurringTransaction) {
        show(RecurringForm.of(recurring))
    }

    fun close() = show(null)

    fun update(edit: (RecurringForm) -> RecurringForm) = show(_form.value?.let(edit))

    fun save() {
        val form = _form.value ?: return
        val categories = (state.value as? RecurringListState.Success)?.categories.orEmpty()
        val recurring = form.toRecurring(categories, System.currentTimeMillis()) ?: return
        val isNew = form.original == null
        run(if (isNew) FormEvent.ADDED else FormEvent.SAVED, FormEvent.SAVE_FAILED) {
            if (isNew) {
                recurringRepository.insertRecurringTransaction(recurring)
            } else {
                recurringRepository.updateRecurringTransaction(recurring)
            }
        }
    }

    fun delete() {
        val recurring = _form.value?.original ?: return
        run(FormEvent.DELETED, FormEvent.DELETE_FAILED) {
            recurringRepository.deleteRecurringTransaction(recurring)
        }
    }

    /** Does one change at a time, and closes the sheet once it has worked. */
    private fun run(done: FormEvent, failed: FormEvent, change: suspend () -> Unit) {
        if (_form.value?.isBusy != false) return
        update { it.copy(isBusy = true) }
        viewModelScope.launch {
            try {
                change()
                close()
                _events.send(done)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Couldn't change the recurring transaction", e)
                update { it.copy(isBusy = false) }
                _events.send(failed)
            }
        }
    }
}

package dev.lanthoor.spendly.ui.screens.categories

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.lanthoor.spendly.di.DefaultDispatcher
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.domain.repository.BudgetRepository
import dev.lanthoor.spendly.domain.repository.CategoryRepository
import dev.lanthoor.spendly.domain.repository.ExpenseRepository
import dev.lanthoor.spendly.domain.repository.IncomeRepository
import dev.lanthoor.spendly.domain.repository.RecurringTransactionRepository
import dev.lanthoor.spendly.ui.components.FormEvent
import dev.lanthoor.spendly.ui.components.restoreSheet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val TAG = "Categories"
private const val STOP_AFTER_MILLIS = 5_000L

sealed interface CategoryListState {
    data object Loading : CategoryListState
    data object Error : CategoryListState

    /** The user's own categories, which can be changed, and the ones that come with the app. */
    data class Success(val own: List<CategorySummary>, val builtIn: List<Category>) : CategoryListState
}

/** The categories, and the one being added or changed. */
@HiltViewModel
class CategoryViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val categoryRepository: CategoryRepository,
    expenseRepository: ExpenseRepository,
    incomeRepository: IncomeRepository,
    recurringRepository: RecurringTransactionRepository,
    budgetRepository: BudgetRepository,
    @param:DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher = Dispatchers.Default
) : ViewModel() {
    private val attempt = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<CategoryListState> = attempt.flatMapLatest {
        combine(
            categoryRepository.getAllCategories(),
            expenseRepository.getAllExpenses(),
            incomeRepository.getAllIncome(),
            recurringRepository.getAllRecurringTransactions(),
            budgetRepository.getAllBudgets()
        ) { categories, expenses, incomes, recurring, budgets ->
            val transactions = (expenses.map { it.categoryId } + incomes.map { it.categoryId })
                .groupingBy { it }.eachCount()
            val recurringCounts = recurring.groupingBy { it.categoryId }.eachCount()
            val budgetCounts = budgets.groupingBy { it.categoryId }.eachCount()
            val (own, builtIn) = categories.partition { it.isCustom }
            CategoryListState.Success(
                own = own.sortedBy { it.name.lowercase() }.map {
                    CategorySummary(
                        category = it,
                        transactionCount = transactions[it.id] ?: 0,
                        recurringCount = recurringCounts[it.id] ?: 0,
                        budgetCount = budgetCounts[it.id] ?: 0
                    )
                },
                builtIn = builtIn.sortedBy { it.sortOrder }
            ) as CategoryListState
        }.catch { error ->
            Log.e(TAG, "Couldn't load categories", error)
            emit(CategoryListState.Error)
        }
    }
        // Loading and counting every record would hold up the screen
        .flowOn(defaultDispatcher)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MILLIS), CategoryListState.Loading)

    private val _form = MutableStateFlow<CategoryForm?>(null)

    /** The open sheet, or null when none is. */
    val form: StateFlow<CategoryForm?> = _form.asStateFlow()

    private val _events = Channel<FormEvent>(Channel.BUFFERED)
    val events: Flow<FormEvent> = _events.receiveAsFlow()

    init {
        viewModelScope.restoreSheet(CATEGORY_SHEET, savedState, categoryRepository::getCategoryById) { category ->
            // Not over a sheet opened by hand in the meantime
            if (_form.value == null) show(CategoryForm(category).withKept(savedState))
        }
    }

    /**
     * Shows [form], and keeps it in case Android closes the app. Nothing is kept while it is being saved
     * or deleted, so that one already stored can't come back to be stored twice.
     */
    private fun show(form: CategoryForm?) {
        _form.value = form
        if (form == null || form.isBusy) CATEGORY_SHEET.forget(savedState) else form.keepIn(savedState)
    }

    fun retry() = attempt.update { it + 1 }

    fun open(category: Category? = null) {
        show(CategoryForm(category))
    }

    fun close() = show(null)

    fun update(edit: (CategoryForm) -> CategoryForm) = show(_form.value?.let(edit))

    fun save() {
        val form = _form.value ?: return
        if (!form.canSave) return
        update { it.copy(isBusy = true) }
        viewModelScope.launch {
            try {
                if (!categoryRepository.isCategoryNameUnique(form.name.trim(), form.original?.id ?: 0)) {
                    update { it.copy(isNameTaken = true, isBusy = false) }
                    return@launch
                }
                if (form.original == null) {
                    val last = categoryRepository.getAllCategories().first().maxOfOrNull { it.sortOrder } ?: 0
                    categoryRepository.insertCategory(form.toCategory(last))
                } else {
                    categoryRepository.updateCategory(form.toCategory(form.original.sortOrder))
                }
                close()
                _events.send(if (form.original == null) FormEvent.ADDED else FormEvent.SAVED)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Couldn't save the category", e)
                update { it.copy(isBusy = false) }
                _events.send(FormEvent.SAVE_FAILED)
            }
        }
    }

    /**
     * Deletes the open category. What is recorded in it moves to Others, and its budgets are added to
     * those of Others, or deleted without [combineBudgets].
     */
    fun delete(combineBudgets: Boolean) {
        val category = _form.value?.original ?: return
        update { it.copy(isBusy = true) }
        viewModelScope.launch {
            try {
                categoryRepository.deleteCategory(category.id, Category.OTHERS_CATEGORY_ID, combineBudgets)
                close()
                _events.send(FormEvent.DELETED)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Couldn't delete the category", e)
                update { it.copy(isBusy = false) }
                _events.send(FormEvent.DELETE_FAILED)
            }
        }
    }
}

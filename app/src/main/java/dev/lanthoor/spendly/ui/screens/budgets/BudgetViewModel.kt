package dev.lanthoor.spendly.ui.screens.budgets

import dev.lanthoor.spendly.domain.repository.IncomeRepository
import dev.lanthoor.spendly.di.DefaultDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.lanthoor.spendly.core.model.finance.BudgetWithProgress
import dev.lanthoor.spendly.core.time.AppClock
import dev.lanthoor.spendly.domain.model.Budget
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.domain.repository.BudgetRepository
import dev.lanthoor.spendly.domain.repository.CategoryRepository
import dev.lanthoor.spendly.domain.repository.ExpenseRepository
import dev.lanthoor.spendly.domain.usecase.budgets.BudgetListStateInput
import dev.lanthoor.spendly.domain.usecase.budgets.BuildBudgetListStateUseCase
import dev.lanthoor.spendly.domain.usecase.dashboard.BudgetPace
import dev.lanthoor.spendly.domain.usecase.dashboard.DashboardOverviewCalculator
import dev.lanthoor.spendly.ui.components.FormEvent
import dev.lanthoor.spendly.ui.components.restoreSheet
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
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

private const val TAG = "Budgets"
private const val STOP_AFTER_MILLIS = 5_000L

sealed interface BudgetListState {
    data object Loading : BudgetListState
    data object Error : BudgetListState
    data class Success(
        val month: YearMonth,
        /** The budget for all spending, and what it allows per day. */
        val overall: BudgetWithProgress?,
        val pace: BudgetPace?,
        val byCategory: List<BudgetWithProgress>,
        val categories: List<Category>
    ) : BudgetListState {
        val budgets: List<Budget> get() = (listOfNotNull(overall) + byCategory).map { it.budget }
    }
}

/** This month's budgets, and the one being added or changed. */
@HiltViewModel
class BudgetViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val budgetRepository: BudgetRepository,
    categoryRepository: CategoryRepository,
    expenseRepository: ExpenseRepository,
    incomeRepository: IncomeRepository,
    private val buildBudgetList: BuildBudgetListStateUseCase,
    @param:DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher = Dispatchers.Default
) : ViewModel() {
    private val attempt = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<BudgetListState> = attempt.flatMapLatest {
        combine(
            budgetRepository.getAllBudgets(),
            expenseRepository.getAllExpenses(),
            categoryRepository.getAllCategories(),
            incomeRepository.getAllIncome()
        ) { budgets, expenses, categories, incomes ->
            val today = AppClock.today()
            val month = YearMonth.from(today)
            val list = buildBudgetList.execute(
                BudgetListStateInput(budgets, expenses, categories, month.monthValue, month.year, incomes)
            ).budgets
            val overall = list.find { it.budget.isOverallBudget() }
            BudgetListState.Success(
                month = month,
                overall = overall,
                pace = overall?.let { DashboardOverviewCalculator.pace(it, month, today) },
                byCategory = list.filterNot { it.budget.isOverallBudget() },
                categories = categories
            ) as BudgetListState
        }.catch { error ->
            Log.e(TAG, "Couldn't load budgets", error)
            emit(BudgetListState.Error)
        }
    }
        // Loading and sorting every record would hold up the screen
        .flowOn(defaultDispatcher)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MILLIS), BudgetListState.Loading)

    private val _form = MutableStateFlow<BudgetForm?>(null)

    /** The open sheet, or null when none is. */
    val form: StateFlow<BudgetForm?> = _form.asStateFlow()

    private val _events = Channel<FormEvent>(Channel.BUFFERED)
    val events: Flow<FormEvent> = _events.receiveAsFlow()

    init {
        viewModelScope.restoreSheet(BUDGET_SHEET, savedState, budgetRepository::getBudgetById) { budget ->
            // Not over a sheet opened by hand in the meantime
            if (_form.value == null) show(BudgetForm(budget).withKept(savedState))
        }
    }

    /**
     * Shows [form], and keeps it in case Android closes the app. Nothing is kept while it is being saved
     * or deleted, so that one already stored can't come back to be stored twice.
     */
    private fun show(form: BudgetForm?) {
        _form.value = form
        if (form == null || form.isBusy) BUDGET_SHEET.forget(savedState) else form.keepIn(savedState)
    }

    fun retry() = attempt.update { it + 1 }

    /** Starts with all spending, or the first category without a budget once that has one. */
    fun openNew() {
        val current = state.value as? BudgetListState.Success ?: return
        val choices = budgetChoices(current.categories, current.budgets, original = null)
        show(BudgetForm(categoryId = choices.firstOrNull()?.id))
    }

    fun open(budget: Budget) {
        show(BudgetForm(budget))
    }

    fun close() = show(null)

    fun update(edit: (BudgetForm) -> BudgetForm) = show(_form.value?.let(edit))

    fun save() {
        val form = _form.value ?: return
        val budget = form.toBudget(AppClock.thisMonth()) ?: return
        val isNew = form.original == null
        run(if (isNew) FormEvent.ADDED else FormEvent.SAVED, FormEvent.SAVE_FAILED) {
            if (isNew) budgetRepository.insertBudget(budget) else budgetRepository.updateBudget(budget)
        }
    }

    fun delete() {
        val budget = _form.value?.original ?: return
        run(FormEvent.DELETED, FormEvent.DELETE_FAILED) { budgetRepository.deleteBudget(budget) }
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
                Log.e(TAG, "Couldn't change the budget", e)
                update { it.copy(isBusy = false) }
                _events.send(failed)
            }
        }
    }
}

package dev.lanthoor.spendly.ui.screens.dashboard

import dev.lanthoor.spendly.di.DefaultDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.lanthoor.spendly.core.time.AppClock
import dev.lanthoor.spendly.domain.repository.PreferencesRepository
import dev.lanthoor.spendly.domain.usecase.dashboard.BuildDashboardSummaryUseCase
import dev.lanthoor.spendly.domain.usecase.dashboard.DashboardSummaryInput
import dev.lanthoor.spendly.domain.model.Account
import dev.lanthoor.spendly.domain.model.Budget
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.domain.model.Expense
import dev.lanthoor.spendly.domain.model.Income
import dev.lanthoor.spendly.domain.repository.AccountRepository
import dev.lanthoor.spendly.domain.repository.BudgetRepository
import dev.lanthoor.spendly.domain.repository.CategoryRepository
import dev.lanthoor.spendly.domain.repository.ExpenseRepository
import dev.lanthoor.spendly.domain.repository.IncomeRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * ViewModel for managing dashboard screen.
 * Provides combined financial overview of expenses and income.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val expenseRepository: ExpenseRepository,
    private val incomeRepository: IncomeRepository,
    private val categoryRepository: CategoryRepository,
    private val accountRepository: AccountRepository,
    private val budgetRepository: BudgetRepository,
    private val preferencesRepository: PreferencesRepository,
    private val buildDashboardSummaryUseCase: BuildDashboardSummaryUseCase,
    @param:DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher = Dispatchers.Default
) : ViewModel() {

    // Selected month state (default to current month)
    private val _selectedMonth = MutableStateFlow(AppClock.thisMonth().monthValue)
    private val _selectedYear = MutableStateFlow(AppClock.thisMonth().year)

    private val refreshCount = MutableStateFlow(0)

    val selectedMonth: StateFlow<Int> = _selectedMonth.asStateFlow()
    val selectedYear: StateFlow<Int> = _selectedYear.asStateFlow()

    /**
     * Select a specific month and year for dashboard display.
     */
    fun selectMonth(year: Int, month: Int) {
        _selectedYear.value = year
        _selectedMonth.value = month
    }

    // Combined dashboard state
    val dashboardState: StateFlow<DashboardUiState> = refreshCount.flatMapLatest { buildState() }
        // Loading and sorting every record would hold up the screen
        .flowOn(defaultDispatcher)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = DashboardUiState.Loading
        )

    private fun buildState(): Flow<DashboardUiState> = combine(
        combine(
            expenseRepository.getAllExpenses(),
            incomeRepository.getAllIncome(),
            categoryRepository.getAllCategories(),
            accountRepository.getAllAccounts(),
            budgetRepository.getAllBudgets()
        ) { expenses, incomes, categories, accounts, allBudgets ->
            arrayOf(expenses, incomes, categories, accounts, allBudgets)
        },
        combine(_selectedMonth, _selectedYear) { month, year -> month to year },
        preferencesRepository.getYearType()
    ) { dataArray, selectionData, yearType ->
        @Suppress("UNCHECKED_CAST")
        val expenses = dataArray[0] as List<Expense>
        @Suppress("UNCHECKED_CAST")
        val incomes = dataArray[1] as List<Income>
        @Suppress("UNCHECKED_CAST")
        val categories = dataArray[2] as List<Category>
        @Suppress("UNCHECKED_CAST")
        val accounts = dataArray[3] as List<Account>
        @Suppress("UNCHECKED_CAST")
        val allBudgets = dataArray[4] as List<Budget>

        val (selectedMonth, selectedYear) = selectionData

        val summaryResult = buildDashboardSummaryUseCase.execute(
            DashboardSummaryInput(
                expenses = expenses,
                incomes = incomes,
                categories = categories,
                allBudgets = allBudgets,
                selectedMonth = selectedMonth,
                selectedYear = selectedYear,
                yearType = yearType
            )
        )

        DashboardUiState.Success(
            overview = summaryResult.overview,
            recentTransactions = summaryResult.recentTransactions,
            budgets = summaryResult.budgets,
            allCategories = categories,
            allAccounts = accounts
        ) as DashboardUiState
    }.catch { error ->
        Log.e(TAG, "Couldn't load the dashboard", error)
        emit(DashboardUiState.Error)
    }

    /** Loads everything again after a failure. Room keeps it up to date the rest of the time. */
    fun refresh() {
        refreshCount.value++
    }

    private companion object {
        const val TAG = "DashboardViewModel"
    }
}

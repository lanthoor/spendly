package dev.lanthoor.spendly.ui.screens.analytics

import dev.lanthoor.spendly.di.DefaultDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.lanthoor.spendly.core.model.preferences.YearType
import dev.lanthoor.spendly.core.time.AppClock
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.domain.repository.BudgetRepository
import dev.lanthoor.spendly.domain.repository.CategoryRepository
import dev.lanthoor.spendly.domain.repository.ExpenseRepository
import dev.lanthoor.spendly.domain.repository.IncomeRepository
import dev.lanthoor.spendly.domain.repository.PreferencesRepository
import dev.lanthoor.spendly.domain.usecase.analytics.AnalyticsPeriod
import dev.lanthoor.spendly.domain.usecase.analytics.AnalyticsStateInput
import dev.lanthoor.spendly.domain.usecase.analytics.AnalyticsStateResult
import dev.lanthoor.spendly.domain.usecase.analytics.BuildAnalyticsStateUseCase
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

private const val STOP_AFTER_MILLIS = 5_000L

sealed interface AnalyticsUiState {
    data object Loading : AnalyticsUiState
    data object Error : AnalyticsUiState
    data class Success(val result: AnalyticsStateResult, val categories: List<Category>) : AnalyticsUiState
}

/** Spending in the current month or year, compared with the one before. */
@HiltViewModel
class AnalyticsViewModel @Inject constructor(
    private val expenseRepository: ExpenseRepository,
    private val incomeRepository: IncomeRepository,
    private val categoryRepository: CategoryRepository,
    private val budgetRepository: BudgetRepository,
    private val preferencesRepository: PreferencesRepository,
    private val buildAnalyticsState: BuildAnalyticsStateUseCase,
    @param:DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher = Dispatchers.Default
) : ViewModel() {
    private val _period = MutableStateFlow(AnalyticsPeriod.MONTH)
    val period: StateFlow<AnalyticsPeriod> = _period.asStateFlow()
    private val attempt = MutableStateFlow(0)

    val yearType: StateFlow<YearType> = preferencesRepository.getYearType()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MILLIS), YearType.FINANCIAL)

    /** Null is the current month, also after it changes. */
    private val month = MutableStateFlow<YearMonth?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<AnalyticsUiState> = attempt
        .flatMapLatest {
            combine(
                expenseRepository.getAllExpenses(),
                incomeRepository.getAllIncome(),
                categoryRepository.getAllCategories(),
                budgetRepository.getAllBudgets(),
                combine(_period, month, preferencesRepository.getYearType(), ::Triple)
            ) { expenses, incomes, categories, budgets, (period, chosen, yearType) ->
                val today = AppClock.today()
                val input = AnalyticsStateInput(
                    expenses, incomes, categories, budgets, period.under(yearType), today, chosen ?: YearMonth.from(today)
                )
                AnalyticsUiState.Success(buildAnalyticsState.execute(input), categories) as AnalyticsUiState
            }.catch { error ->
                Log.e("Analytics", "Couldn't work out the numbers", error)
                emit(AnalyticsUiState.Error)
            }
        }
        .flowOn(defaultDispatcher)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MILLIS), AnalyticsUiState.Loading)

    fun selectPeriod(period: AnalyticsPeriod) {
        _period.value = period
    }

    /** Months still to come can't be shown. */
    fun selectMonth(selected: YearMonth) {
        month.value = selected.takeIf { it < AppClock.thisMonth() }
    }

    fun retry() = attempt.update { it + 1 }

}

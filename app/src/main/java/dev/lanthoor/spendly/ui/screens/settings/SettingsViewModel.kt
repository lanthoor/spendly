package dev.lanthoor.spendly.ui.screens.settings

import dev.lanthoor.spendly.domain.repository.IncomeRepository
import dev.lanthoor.spendly.di.DefaultDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.lanthoor.spendly.core.model.preferences.AppColorScheme
import dev.lanthoor.spendly.core.model.preferences.AppTheme
import dev.lanthoor.spendly.core.model.preferences.LockTimeout
import dev.lanthoor.spendly.core.model.preferences.YearType
import dev.lanthoor.spendly.core.model.preferences.isOffered
import dev.lanthoor.spendly.core.time.AppClock
import dev.lanthoor.spendly.domain.repository.AccountRepository
import dev.lanthoor.spendly.domain.repository.BudgetRepository
import dev.lanthoor.spendly.domain.repository.CategoryRepository
import dev.lanthoor.spendly.domain.repository.ExpenseRepository
import dev.lanthoor.spendly.domain.repository.PreferencesRepository
import dev.lanthoor.spendly.domain.repository.RecurringTransactionRepository
import dev.lanthoor.spendly.domain.repository.ScreenLockRepository
import dev.lanthoor.spendly.domain.repository.SmsScanner
import dev.lanthoor.spendly.domain.usecase.budgets.BudgetListStateInput
import dev.lanthoor.spendly.domain.usecase.budgets.BuildBudgetListStateUseCase
import dev.lanthoor.spendly.domain.usecase.transactions.EnrichSmsTransactionsUseCase
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val STOP_AFTER_MILLIS = 5_000L

/** What the rows that open other screens say about them. */
data class MoneySummary(
    val accountCount: Int,
    val budgetCount: Int,
    /** Left of the budget for all spending, or null without one. */
    val budgetLeft: Long?,
    val recurringCount: Int,
    val categoryCount: Int
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferences: PreferencesRepository,
    accountRepository: AccountRepository,
    budgetRepository: BudgetRepository,
    expenseRepository: ExpenseRepository,
    incomeRepository: IncomeRepository,
    recurringRepository: RecurringTransactionRepository,
    categoryRepository: CategoryRepository,
    private val buildBudgetList: BuildBudgetListStateUseCase,
    private val screenLock: ScreenLockRepository,
    private val smsScanner: SmsScanner,
    private val enrichSmsTransactions: EnrichSmsTransactionsUseCase,
    @param:DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher = Dispatchers.Default
) : ViewModel() {
    private val _hasScreenLock = MutableStateFlow(screenLock.hasScreenLock())

    val theme: StateFlow<AppTheme> = preferences.getTheme().asState(AppTheme.SYSTEM)
    val colorScheme: StateFlow<AppColorScheme> = preferences.getColorScheme().asState(AppColorScheme.DEFAULT)
    val readsSms: StateFlow<Boolean> = preferences.getSmsAutoDetectionEnabled().asState(false)

    val isScanning: StateFlow<Boolean> = smsScanner.isScanning.asState(false)

    /** Whether AI details are turned on, or null on a phone that has no AI to turn on. */
    val aiDetails: StateFlow<Boolean?> = preferences.getAiEnrichmentSettings()
        .map { if (it.isOffered()) it.enabled else null }
        .asState(null)

    /** Whether the phone has the PIN, pattern or password that the app lock asks for. */
    val hasScreenLock: StateFlow<Boolean> = _hasScreenLock.asStateFlow()

    /** Off while the phone has no screen lock. What was chosen is kept for when it has one again. */
    val isLockOn: StateFlow<Boolean> =
        combine(preferences.getAppLockEnabled(), _hasScreenLock) { isOn, canLock -> isOn && canLock }.asState(false)
    val lockTimeout: StateFlow<LockTimeout> = preferences.getLockTimeout().asState(LockTimeout.IMMEDIATELY)
    val areWidgetsLocked: StateFlow<Boolean> = preferences.getWidgetsLocked().asState(false)

    val yearType: StateFlow<YearType> = preferences.getYearType().asState(YearType.FINANCIAL)

    /** Null until it is known. The rows then simply say less. */
    val money: StateFlow<MoneySummary?> = combine(
        accountRepository.getAllAccounts(),
        budgetRepository.getAllBudgets(),
        expenseRepository.getAllExpenses(),
        recurringRepository.getAllRecurringTransactions(),
        combine(categoryRepository.getAllCategories(), incomeRepository.getAllIncome(), ::Pair)
    ) { accounts, allBudgets, expenses, recurring, (categories, incomes) ->
        val month = AppClock.thisMonth()
        val budgets = buildBudgetList.execute(
            BudgetListStateInput(allBudgets, expenses, emptyList(), month.monthValue, month.year, incomes)
        ).budgets
        val summary: MoneySummary? = MoneySummary(
            accountCount = accounts.size,
            budgetCount = budgets.size,
            budgetLeft = budgets.find { it.budget.isOverallBudget() }?.let { it.budget.amount - it.currentSpent },
            recurringCount = recurring.size,
            categoryCount = categories.size
        )
        summary
    }.catch { emit(null) }
        // Loading and sorting every record would hold up the screen
        .flowOn(defaultDispatcher)
        .asState(null)

    init {
        checkAi()
    }

    fun setAiDetails(isOn: Boolean) {
        viewModelScope.launch {
            preferences.setAiEnrichmentEnabled(isOn)
            // Turned back on, a model that was never fetched can be fetched now
            if (isOn) checkAi()
        }
    }

    private fun checkAi() {
        viewModelScope.launch {
            runCatching { enrichSmsTransactions.refreshModelAvailability() }
        }
    }

    fun setTheme(theme: AppTheme) {
        viewModelScope.launch { preferences.setTheme(theme) }
    }

    fun setColorScheme(scheme: AppColorScheme) {
        viewModelScope.launch { preferences.setColorScheme(scheme) }
    }

    fun setReadsSms(isOn: Boolean) {
        viewModelScope.launch { preferences.setSmsAutoDetectionEnabled(isOn) }
    }

    fun setYearType(yearType: YearType) {
        viewModelScope.launch { preferences.setYearType(yearType) }
    }

    fun startScan() = smsScanner.start()

    /** The screen lock can be added or removed while someone is away in the phone's settings. */
    fun checkScreenLock() {
        _hasScreenLock.value = screenLock.hasScreenLock()
    }

    fun setLockOn(isOn: Boolean) {
        viewModelScope.launch { preferences.setAppLockEnabled(isOn) }
    }

    fun setWidgetsLocked(isLocked: Boolean) {
        viewModelScope.launch { preferences.setWidgetsLocked(isLocked) }
    }

    fun setLockTimeout(timeout: LockTimeout) {
        viewModelScope.launch { preferences.setLockTimeout(timeout) }
    }

    private fun <T> Flow<T>.asState(initial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_AFTER_MILLIS), initial)
}

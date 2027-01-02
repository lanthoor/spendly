package dev.lanthoor.spendly.ui.screens.transactions

import dev.lanthoor.spendly.di.DefaultDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.lanthoor.spendly.core.model.finance.AiEnrichmentStatus
import dev.lanthoor.spendly.core.model.finance.RecentTransaction
import dev.lanthoor.spendly.core.model.preferences.AiEnrichmentSettings
import dev.lanthoor.spendly.core.model.preferences.AiModelAvailability
import dev.lanthoor.spendly.core.model.preferences.isRateLimited
import dev.lanthoor.spendly.core.model.preferences.AiPromptVersion
import dev.lanthoor.spendly.domain.model.Account
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.domain.model.TransactionAiEnrichment
import dev.lanthoor.spendly.domain.repository.AccountRepository
import dev.lanthoor.spendly.domain.repository.CategoryRepository
import dev.lanthoor.spendly.domain.repository.ExpenseRepository
import dev.lanthoor.spendly.domain.repository.IncomeRepository
import dev.lanthoor.spendly.domain.repository.PreferencesRepository
import dev.lanthoor.spendly.domain.repository.TransactionAiEnrichmentRepository
import dev.lanthoor.spendly.domain.usecase.transactions.EnrichSmsTransactionsResult
import dev.lanthoor.spendly.domain.usecase.transactions.EnrichSmsTransactionsUseCase
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "TransactionListViewModel"
private const val STOP_TIMEOUT_MILLIS = 5_000L
private const val DEFAULT_AI_BATCH_SIZE = 20
private const val KEY_FILTERS = "filters"

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TransactionListViewModel @Inject constructor(
    private val savedState: SavedStateHandle,
    private val expenseRepository: ExpenseRepository,
    private val incomeRepository: IncomeRepository,
    private val categoryRepository: CategoryRepository,
    private val accountRepository: AccountRepository,
    private val preferencesRepository: PreferencesRepository,
    private val enrichmentRepository: TransactionAiEnrichmentRepository,
    private val enrichSmsTransactionsUseCase: EnrichSmsTransactionsUseCase,
    @param:DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher = Dispatchers.Default
) : ViewModel() {
    private val refreshCount = MutableStateFlow(0)
    /** Saved, so the list stays narrowed when Android closes the app in the background. */
    val filters: StateFlow<TransactionFilters> = savedState.getStateFlow(KEY_FILTERS, TransactionFilters())

    private val reviews = MutableStateFlow(Reviews())

    private val _isEnrichmentRunning = MutableStateFlow(false)
    val isEnrichmentRunning: StateFlow<Boolean> = _isEnrichmentRunning.asStateFlow()

    private val _enrichmentResultEvents = MutableSharedFlow<EnrichSmsTransactionsResult>()
    val enrichmentResultEvents = _enrichmentResultEvents.asSharedFlow()

    val aiSettings: StateFlow<AiEnrichmentSettings> = preferencesRepository.getAiEnrichmentSettings()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = AiEnrichmentSettings(
                enabled = true,
                availability = AiModelAvailability.UNKNOWN,
                baseModelName = null,
                lastAvailabilityCheckAt = null,
                lastErrorCode = null,
                promptVersion = AiPromptVersion.CURRENT,
                batchSize = DEFAULT_AI_BATCH_SIZE
            )
        )

    val transactionListState: StateFlow<TransactionListUiState> = refreshCount
        .flatMapLatest { buildState() }
        // Loading and sorting every record would hold up the screen
        .flowOn(defaultDispatcher)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = TransactionListUiState.Loading
        )

    init {
        viewModelScope.launch {
            runCatching { enrichSmsTransactionsUseCase.refreshModelAvailability() }
        }
    }

    private data class TransactionData(
        val transactions: List<RecentTransaction>,
        val categories: List<Category>,
        val accounts: List<Account>,
        val enrichments: Map<String, TransactionAiEnrichment>
    )

    /** One thing someone did in the review, which Undo takes back as a whole. */
    private data class Choice(val transactions: List<RecentTransaction>, val isSkip: Boolean)

    /**
     * What has been chosen since the screen was opened, so the last choice can be undone.
     * The list follows this at once, ahead of the database.
     */
    private data class Reviews(
        val choices: List<Choice> = emptyList(),
        /** Keys that are back in the list as soon as the database says so. */
        val undone: Set<String> = emptySet()
    ) {
        /** Those that still count as checked, given what is saved now. */
        fun checked(transactions: List<RecentTransaction>): Set<String> {
            val restored = transactions.filter { it.key in undone && it.needsReview }.map { it.key }.toSet()
            return keysOf(isSkip = false) - restored
        }

        fun keysOf(isSkip: Boolean): Set<String> =
            choices.filter { it.isSkip == isSkip }.flatMap { it.transactions }.map { it.key }.toSet()

        fun adding(choice: Choice): Reviews {
            val keys = choice.transactions.map { it.key }.toSet()
            val earlier = choices.map { old -> old.copy(transactions = old.transactions.filterNot { it.key in keys }) }
            return Reviews(earlier.filter { it.transactions.isNotEmpty() } + choice, undone - keys)
        }
    }

    private fun buildState(): Flow<TransactionListUiState> {
        val data = combine(
            expenseRepository.getAllExpenses(),
            incomeRepository.getAllIncome(),
            categoryRepository.getAllCategories(),
            accountRepository.getAllAccounts(),
            enrichmentRepository.observeAll()
        ) { expenses, incomes, categories, accounts, enrichments ->
            TransactionData(
                transactions = (
                    expenses.map { RecentTransaction.ExpenseTransaction(it) } +
                        incomes.map { RecentTransaction.IncomeTransaction(it) }
                    ).sortedByDescending { it.date },
                categories = categories,
                accounts = accounts,
                enrichments = enrichments.associateBy { "${it.transactionType.name}:${it.transactionId}" }
            )
        }.distinctUntilChanged()

        return combine(data, filters, reviews) { current, filters, reviewed ->
            val titles = titlesByKey(current)
            val shown = TransactionFiltering.filter(
                transactions = current.transactions,
                filters = filters,
                titleOf = { titles[it.key] ?: it.note },
                namesOf = TransactionFiltering.categoryAndAccount(current.categories, current.accounts)
            )
            TransactionListUiState.Success(
                // From everything, as a refund and its expense may be on different days
                days = TransactionFiltering.groupByDay(
                    shown,
                    counted = TransactionFiltering.countedAmounts(current.transactions)
                ),
                transactions = shown,
                allTransactions = current.transactions,
                allCategories = current.categories,
                allAccounts = current.accounts,
                titles = titles,
                review = reviewState(current.transactions, reviewed)
            ) as TransactionListUiState
        }.catch { error ->
            Log.e(TAG, "Couldn't load the transactions", error)
            emit(TransactionListUiState.Error)
        }
    }

    private fun titlesByKey(data: TransactionData): Map<String, String> = data.enrichments
        .filterValues { it.status == AiEnrichmentStatus.ENRICHED }
        .mapNotNull { (key, details) -> details.displayDescription?.let { key to it } }
        .toMap()

    private fun reviewState(transactions: List<RecentTransaction>, reviews: Reviews): SmsReviewState {
        val checked = reviews.checked(transactions)
        val skipped = reviews.keysOf(isSkip = true)
        val unchecked = transactions.filter { it.needsReview && it.key !in checked }
        val waiting = unchecked.filterNot { it.key in skipped }
        val left = unchecked.size - waiting.size
        return when {
            waiting.isNotEmpty() -> SmsReviewState.Waiting(waiting, skipped = left)
            checked.isNotEmpty() || left > 0 -> SmsReviewState.Finished(skipped = left)
            else -> SmsReviewState.None
        }
    }

    fun setQuery(query: String) = changeFilters { it.copy(query = query) }

    fun setTransactionType(type: TransactionType) = changeFilters { it.copy(type = type) }

    fun setCategories(categories: Set<Long>) = changeFilters { it.copy(categories = categories) }

    /** Applies the filter sheet. The search text stays as it is. */
    fun applyFilters(filters: TransactionFilters) = changeFilters { filters.copy(query = it.query) }

    fun clearAllFilters() = changeFilters { TransactionFilters() }

    private fun changeFilters(change: (TransactionFilters) -> TransactionFilters) {
        savedState[KEY_FILTERS] = change(filters.value)
    }

    /** Loads everything again after a failure. */
    fun refresh() {
        refreshCount.value++
    }

    /** Someone looked at these SMS transactions and they were right. */
    fun confirmReviews(transactions: List<RecentTransaction>) {
        // Before saving, so the list never shows these again while the database catches up
        reviews.update { it.adding(Choice(transactions, isSkip = false)) }
        viewModelScope.launch { transactions.forEach { setReviewed(it, reviewed = true) } }
    }

    /** Leaves one for later: it stays unchecked, but out of the way. */
    fun skipReview(transaction: RecentTransaction) =
        reviews.update { it.adding(Choice(listOf(transaction), isSkip = true)) }

    fun reviewSkipped() =
        reviews.update { current -> current.copy(choices = current.choices.filterNot { it.isSkip }) }

    /** Takes back the last choice. */
    fun undoLastReview() {
        val current = reviews.value
        val last = current.choices.lastOrNull { choice ->
            choice.transactions.any { it.key !in current.undone }
        } ?: return
        if (last.isSkip) {
            reviews.update { it.copy(choices = it.choices - last) }
            return
        }
        viewModelScope.launch {
            last.transactions.forEach { setReviewed(it, reviewed = false) }
            reviews.update { state -> state.copy(undone = state.undone + last.transactions.map { it.key }) }
        }
    }

    private suspend fun setReviewed(transaction: RecentTransaction, reviewed: Boolean) {
        when (transaction) {
            is RecentTransaction.ExpenseTransaction ->
                expenseRepository.setSmsReviewed(transaction.expense.id, reviewed)

            is RecentTransaction.IncomeTransaction ->
                incomeRepository.setSmsReviewed(transaction.income.id, reviewed)
        }
    }

    fun enrichTransactions(transactions: List<RecentTransaction>) {
        if (_isEnrichmentRunning.value) return

        val settings = aiSettings.value
        if (settings.availability != AiModelAvailability.AVAILABLE) return
        if (settings.isRateLimited()) return

        viewModelScope.launch {
            _isEnrichmentRunning.value = true
            try {
                val (incomes, expenses) = transactions.partition { it.isIncome }
                val result = enrichSmsTransactionsUseCase.runForTransactionIds(
                    expenses.map { it.id },
                    incomes.map { it.id }
                )
                _enrichmentResultEvents.emit(result)
            } finally {
                _isEnrichmentRunning.value = false
            }
        }
    }
}


/** What the "New from SMS" list shows. */
sealed interface SmsReviewState {
    data object None : SmsReviewState

    /** Those still to check, newest first, and how many were left for later. */
    data class Waiting(val transactions: List<RecentTransaction>, val skipped: Int) : SmsReviewState

    /** Nothing is left to check but the [skipped] ones. */
    data class Finished(val skipped: Int) : SmsReviewState
}

sealed interface TransactionListUiState {
    data object Loading : TransactionListUiState
    data class Success(
        val days: List<TransactionDay>,
        val transactions: List<RecentTransaction>,
        val allTransactions: List<RecentTransaction>,
        val allCategories: List<Category>,
        val allAccounts: List<Account>,
        /** Names improved by AI, by transaction key. */
        val titles: Map<String, String>,
        val review: SmsReviewState
    ) : TransactionListUiState

    data object Error : TransactionListUiState
}

enum class TransactionType {
    ALL,
    EXPENSE,
    INCOME
}

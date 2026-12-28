package dev.lanthoor.spendly.ui.screens.transactions

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.lanthoor.spendly.core.model.finance.AiEnrichmentStatus
import dev.lanthoor.spendly.core.model.finance.RecentTransaction
import dev.lanthoor.spendly.core.model.preferences.AiEnrichmentSettings
import dev.lanthoor.spendly.core.model.preferences.AiModelAvailability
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
import javax.inject.Inject

private const val TAG = "TransactionListViewModel"
private const val STOP_TIMEOUT_MILLIS = 5_000L
private const val DEFAULT_AI_BATCH_SIZE = 20

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TransactionListViewModel @Inject constructor(
    private val expenseRepository: ExpenseRepository,
    private val incomeRepository: IncomeRepository,
    private val categoryRepository: CategoryRepository,
    private val accountRepository: AccountRepository,
    private val preferencesRepository: PreferencesRepository,
    private val enrichmentRepository: TransactionAiEnrichmentRepository,
    private val enrichSmsTransactionsUseCase: EnrichSmsTransactionsUseCase
) : ViewModel() {
    private val refreshCount = MutableStateFlow(0)
    private val _filters = MutableStateFlow(TransactionFilters())
    val filters: StateFlow<TransactionFilters> = _filters.asStateFlow()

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
        .flowOn(Dispatchers.Default)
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

    /**
     * What has been checked since the screen was opened, so the last one can be undone.
     * The queue follows this at once, ahead of the database.
     */
    private data class Reviews(
        val confirmed: List<RecentTransaction> = emptyList(),
        /** Keys that are back in the queue as soon as the database says so. */
        val undone: Set<String> = emptySet()
    ) {
        /** Those in [confirmed] that still count as checked, given what is saved now. */
        fun checked(transactions: List<RecentTransaction>): List<RecentTransaction> {
            val restored = transactions.filter { it.key in undone && it.needsReview }.map { it.key }.toSet()
            return confirmed.filterNot { it.key in restored }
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

        return combine(data, _filters, reviews) { current, filters, reviewed ->
            val titles = titlesByKey(current)
            val shown = TransactionFiltering.filter(
                transactions = current.transactions,
                filters = filters,
                titleOf = { titles[it.key] ?: it.note },
                namesOf = TransactionFiltering.categoryAndAccount(current.categories, current.accounts)
            )
            TransactionListUiState.Success(
                days = TransactionFiltering.groupByDay(shown),
                transactions = shown,
                allTransactions = current.transactions,
                allCategories = current.categories,
                allAccounts = current.accounts,
                titles = titles,
                review = reviewState(current.transactions, reviewed.checked(current.transactions))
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

    private fun reviewState(
        transactions: List<RecentTransaction>,
        done: List<RecentTransaction>
    ): SmsReviewState {
        val doneKeys = done.map { it.key }.toSet()
        val waiting = transactions.filter { it.needsReview && it.key !in doneKeys }
        return when {
            waiting.isNotEmpty() -> SmsReviewState.Waiting(
                transaction = waiting.first(),
                position = done.size + 1,
                total = done.size + waiting.size
            )

            done.isNotEmpty() -> SmsReviewState.Finished
            else -> SmsReviewState.None
        }
    }

    fun setQuery(query: String) = _filters.update { it.copy(query = query) }

    fun setTransactionType(type: TransactionType) = _filters.update { it.copy(type = type) }

    fun setCategories(categories: Set<Long>) = _filters.update { it.copy(categories = categories) }

    /** Applies the filter sheet. The search text stays as it is. */
    fun applyFilters(filters: TransactionFilters) =
        _filters.update { filters.copy(query = it.query) }

    fun clearAllFilters() {
        _filters.value = TransactionFilters()
    }

    /** Loads everything again after a failure. */
    fun refresh() {
        refreshCount.value++
    }

    /** Someone looked at an SMS transaction and it was right. */
    fun confirmReview(transaction: RecentTransaction) {
        // Before saving, so the card never shows this one again while the database catches up
        reviews.update { current ->
            Reviews(
                confirmed = current.confirmed.filterNot { it.key == transaction.key } + transaction,
                undone = current.undone - transaction.key
            )
        }
        viewModelScope.launch { setReviewed(transaction, reviewed = true) }
    }

    /** Puts the transaction that was confirmed last back in the queue. */
    fun undoLastReview() {
        val last = reviews.value.confirmed.lastOrNull { it.key !in reviews.value.undone } ?: return
        viewModelScope.launch {
            setReviewed(last, reviewed = false)
            reviews.update { it.copy(undone = it.undone + last.key) }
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

/** True while the phone's AI refuses more work for now. */
fun AiEnrichmentSettings.isRateLimited(): Boolean =
    lastErrorCode == "QUOTA_EXCEEDED" || lastErrorCode == "RATE_LIMIT_EXCEEDED"

/** What the "New from SMS" card shows. */
sealed interface SmsReviewState {
    data object None : SmsReviewState
    data class Waiting(
        val transaction: RecentTransaction,
        val position: Int,
        val total: Int
    ) : SmsReviewState

    data object Finished : SmsReviewState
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

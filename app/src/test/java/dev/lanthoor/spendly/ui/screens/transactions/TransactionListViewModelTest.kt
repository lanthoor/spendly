package dev.lanthoor.spendly.ui.screens.transactions

import dev.lanthoor.spendly.core.model.finance.AiEnrichmentStatus
import dev.lanthoor.spendly.core.model.finance.CounterpartyIdentifierType
import dev.lanthoor.spendly.core.model.finance.CounterpartyRole
import dev.lanthoor.spendly.core.model.finance.CounterpartyType
import dev.lanthoor.spendly.core.model.finance.PaymentRail
import dev.lanthoor.spendly.core.model.finance.RecentTransaction
import dev.lanthoor.spendly.core.model.finance.TransactionType as MoneyDirection
import dev.lanthoor.spendly.core.model.preferences.AiEnrichmentSettings
import dev.lanthoor.spendly.core.model.preferences.AiModelAvailability
import dev.lanthoor.spendly.domain.model.TransactionAiEnrichment
import dev.lanthoor.spendly.domain.repository.ExpenseRepository
import dev.lanthoor.spendly.domain.usecase.transactions.AiEnrichmentEngine
import dev.lanthoor.spendly.domain.usecase.transactions.EnrichSmsTransactionsResult
import dev.lanthoor.spendly.domain.usecase.transactions.EnrichSmsTransactionsUseCase
import dev.lanthoor.spendly.testing.FakeAccounts
import dev.lanthoor.spendly.testing.FakeAi
import dev.lanthoor.spendly.testing.FakeAiDetails
import dev.lanthoor.spendly.testing.FakeCategories
import dev.lanthoor.spendly.testing.FakeExpenses
import dev.lanthoor.spendly.testing.FakeIncomes
import dev.lanthoor.spendly.testing.FakePreferences
import dev.lanthoor.spendly.testing.MainThreadRule
import dev.lanthoor.spendly.testing.await
import dev.lanthoor.spendly.testing.expense
import dev.lanthoor.spendly.testing.income
import dev.lanthoor.spendly.testing.smsExpense
import dev.lanthoor.spendly.testing.today
import dev.lanthoor.spendly.testing.unused
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class TransactionListViewModelTest {
    @get:Rule
    val mainThread = MainThreadRule()

    private val expenses = FakeExpenses(expense(1, 20), smsExpense(2, date = today + 2), smsExpense(3, date = today + 1))
    private val incomes = FakeIncomes(income(1, 500))
    private val preferences = FakePreferences()
    private val enrichments = FakeAiDetails()
    private val ai = FakeAi()
    private val viewModel by lazy { viewModel(expenses) }

    private fun viewModel(expenseRepository: ExpenseRepository) = TransactionListViewModel(
        expenseRepository, incomes, FakeCategories(), FakeAccounts(), preferences, enrichments,
        EnrichSmsTransactionsUseCase(
            unused(), expenses, incomes, preferences, enrichments, ai, AiEnrichmentEngine()
        )
    )

    private fun success(matches: (TransactionListUiState.Success) -> Boolean = { true }) =
        viewModel.transactionListState.await { it is TransactionListUiState.Success && matches(it) }
            as TransactionListUiState.Success

    @Test
    fun `SMS transactions are checked one by one, newest first, and the last can be undone`() {
        val first = success().review as SmsReviewState.Waiting
        assertEquals(listOf(2L, 1, 2), listOf(first.transaction.id, first.position.toLong(), first.total.toLong()))

        viewModel.confirmReview(first.transaction)
        val second = success { (it.review as? SmsReviewState.Waiting)?.position == 2 }.review as SmsReviewState.Waiting
        assertEquals(3L, second.transaction.id)
        assertEquals(2, second.total)
        assertTrue(expenses.table.all.first { it.id == 2L }.smsReviewed)

        viewModel.confirmReview(second.transaction)
        success { it.review == SmsReviewState.Finished }

        viewModel.undoLastReview()
        success { (it.review as? SmsReviewState.Waiting)?.transaction?.id == 3L }
        assertFalse(expenses.table.all.first { it.id == 3L }.smsReviewed)
    }

    @Test
    fun `the queue moves on and counts once while the check is still being saved`() {
        val gate = CompletableDeferred<Unit>()
        val slow = object : ExpenseRepository by expenses {
            override suspend fun setSmsReviewed(id: Long, reviewed: Boolean) {
                gate.await()
                expenses.setSmsReviewed(id, reviewed)
            }
        }
        val viewModel = viewModel(slow)
        fun review(matches: (SmsReviewState.Waiting) -> Boolean) = viewModel.transactionListState.await {
            val review = (it as? TransactionListUiState.Success)?.review
            review is SmsReviewState.Waiting && matches(review)
        }.let { (it as TransactionListUiState.Success).review as SmsReviewState.Waiting }
        val seen = mutableListOf<Triple<Long, Int, Int>>()
        val listener = CoroutineScope(Dispatchers.Unconfined)
        val first = review { true }
        listener.launch {
            viewModel.transactionListState.collect {
                val shown = (it as? TransactionListUiState.Success)?.review as? SmsReviewState.Waiting
                if (shown != null) seen += Triple(shown.transaction.id, shown.position, shown.total)
            }
        }

        viewModel.confirmReview(first.transaction)
        viewModel.confirmReview(first.transaction)
        val second = review { it.transaction.id == 3L }
        assertEquals(2, second.position)
        assertEquals(2, second.total)

        gate.complete(Unit)
        viewModel.setQuery("after")
        viewModel.transactionListState.await { it is TransactionListUiState.Success && it.transactions.isEmpty() }
        listener.cancel()
        assertEquals(listOf(Triple(2L, 1, 2), Triple(3L, 2, 2)), seen.distinct())
    }

    @Test
    fun `the filter sheet keeps the search text, and clearing removes both`() {
        viewModel.setQuery("Income")
        viewModel.applyFilters(TransactionFilters(type = TransactionType.INCOME, query = "old"))
        assertEquals("Income", viewModel.filters.value.query)
        val found = success { it.transactions.size == 1 }
        assertTrue(found.transactions.single() is RecentTransaction.IncomeTransaction)
        assertEquals(4, found.allTransactions.size)

        viewModel.setTransactionType(TransactionType.EXPENSE)
        viewModel.setCategories(setOf(9))
        success { it.transactions.isEmpty() }
        viewModel.clearAllFilters()
        assertEquals(TransactionFilters(), viewModel.filters.value)
        success { it.transactions.size == 4 }
    }

    @Test
    fun `a failure to load can be tried again`() {
        expenses.table.isBroken = true
        viewModel.transactionListState.await { it is TransactionListUiState.Error }
        expenses.table.isBroken = false
        viewModel.refresh()
        success()
    }

    @Test
    fun `AI details are not asked for while the phone has none`() {
        viewModel.enrichTransactions(success().transactions)
        assertFalse(viewModel.isEnrichmentRunning.value)
        val settings = AiEnrichmentSettings(true, AiModelAvailability.AVAILABLE, null, null, "QUOTA_EXCEEDED", 1, 20)
        assertTrue(settings.isRateLimited())
        assertFalse(settings.copy(lastErrorCode = null).isRateLimited())
    }

    @Test
    fun `asking for AI details tells how many were left out`() {
        ai.availability = AiModelAvailability.AVAILABLE
        val shown = success().transactions
        // The list also follows these settings, so wait until it knows that the phone has AI
        viewModel.aiSettings.await { it.availability == AiModelAvailability.AVAILABLE }
        ai.availability = AiModelAvailability.UNAVAILABLE
        val results = mutableListOf<EnrichSmsTransactionsResult>()
        val listener = CoroutineScope(Dispatchers.Unconfined)
        listener.launch { viewModel.enrichmentResultEvents.collect { results += it } }
        viewModel.enrichTransactions(shown)
        viewModel.isEnrichmentRunning.await { !it }
        listener.cancel()
        assertEquals(listOf(EnrichSmsTransactionsResult(0, 0, 0, skipped = 4)), results)
    }

    @Test
    fun `a transaction with AI details can be found by its new name`() {
        enrichments.rows.value = listOf(details(1, AiEnrichmentStatus.ENRICHED), details(2, AiEnrichmentStatus.FAILED))
        assertEquals(listOf("Corner shop"), success().titles.values.toList())
        viewModel.setQuery("corner")
        assertEquals(listOf(1L), success { it.transactions.size == 1 }.transactions.map { it.id })
    }

    @Test
    fun `income from an SMS is checked the same way`() {
        val salary = income(8, 100).copy(smsBody = "Rs.100 credited", smsTimestamp = today, smsReviewed = false)
        incomes.table.add(salary)
        viewModel.confirmReview(RecentTransaction.IncomeTransaction(salary))
        assertTrue(incomes.table.all.first { it.id == 8L }.smsReviewed)
    }

    private fun details(expenseId: Long, status: AiEnrichmentStatus) = TransactionAiEnrichment(
        transactionType = MoneyDirection.EXPENSE, transactionId = expenseId, status = status,
        displayDescription = "Corner shop", counterpartyName = null, counterpartyRole = CounterpartyRole.entries.first(),
        counterpartyType = CounterpartyType.entries.first(),
        identifierType = CounterpartyIdentifierType.entries.first(), identifierValue = null,
        paymentRail = PaymentRail.entries.first(), confidence = null, reason = null, modelName = null,
        promptVersion = 1, enrichedAt = null, createdAt = 1, modifiedAt = 1
    )
}

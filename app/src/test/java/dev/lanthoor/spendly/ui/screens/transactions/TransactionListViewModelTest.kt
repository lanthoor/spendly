package dev.lanthoor.spendly.ui.screens.transactions

import androidx.lifecycle.SavedStateHandle
import dev.lanthoor.spendly.core.model.finance.AiEnrichmentStatus
import dev.lanthoor.spendly.core.model.finance.CounterpartyIdentifierType
import dev.lanthoor.spendly.core.model.finance.CounterpartyRole
import dev.lanthoor.spendly.core.model.finance.CounterpartyType
import dev.lanthoor.spendly.core.model.finance.PaymentRail
import dev.lanthoor.spendly.core.model.finance.RecentTransaction
import dev.lanthoor.spendly.core.model.finance.TransactionType as MoneyDirection
import dev.lanthoor.spendly.core.model.preferences.AiEnrichmentSettings
import dev.lanthoor.spendly.core.model.preferences.AiModelAvailability
import dev.lanthoor.spendly.core.model.preferences.isRateLimited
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

    private fun viewModel(
        expenseRepository: ExpenseRepository,
        savedState: SavedStateHandle = SavedStateHandle()
    ) = TransactionListViewModel(
        savedState,
        expenseRepository, incomes, FakeCategories(), FakeAccounts(), preferences, enrichments,
        EnrichSmsTransactionsUseCase(
            unused(), expenses, incomes, preferences, enrichments, ai, AiEnrichmentEngine()
        )
    )

    private fun success(matches: (TransactionListUiState.Success) -> Boolean = { true }) =
        viewModel.transactionListState.await { it is TransactionListUiState.Success && matches(it) }
            as TransactionListUiState.Success

    private fun review() = success().review as SmsReviewState.Waiting

    private fun reviewWith(vararg ids: Long) =
        success { state -> (state.review as? SmsReviewState.Waiting)?.transactions?.map { it.id } == ids.toList() }
            .review as SmsReviewState.Waiting

    private fun reviewedIds() = expenses.table.all.filter { it.isFromSms && it.smsReviewed }.map { it.id }.toSet()

    @Test
    fun `filters and search are still there after Android closes the app`() {
        val savedState = SavedStateHandle()
        val before = viewModel(expenses, savedState)
        before.setQuery("din")
        before.setTransactionType(TransactionType.EXPENSE)
        before.setCategories(setOf(1))

        val after = viewModel(expenses, savedState)

        assertEquals(before.filters.value, after.filters.value)
        assertEquals("din", after.filters.value.query)
        after.clearAllFilters()
        assertEquals(TransactionFilters(), after.filters.value)
    }

    @Test
    fun `SMS transactions are listed newest first, checked one by one, and the last can be undone`() {
        val first = review()
        assertEquals(listOf(2L, 3L), first.transactions.map { it.id })

        viewModel.confirmReviews(first.transactions.take(1))
        reviewWith(3)
        assertEquals(setOf(2L), reviewedIds())

        viewModel.confirmReviews(first.transactions.drop(1))
        success { it.review == SmsReviewState.Finished(skipped = 0) }

        viewModel.undoLastReview()
        reviewWith(3)
        assertEquals(setOf(2L), reviewedIds())
    }

    @Test
    fun `all of them can be checked at once, and undone at once`() {
        viewModel.confirmReviews(review().transactions)
        success { it.review == SmsReviewState.Finished(skipped = 0) }
        assertEquals(setOf(2L, 3L), reviewedIds())

        viewModel.undoLastReview()
        reviewWith(2, 3)
        assertEquals(emptySet<Long>(), reviewedIds())
    }

    @Test
    fun `a skipped one stays unchecked and can be brought back`() {
        val first = review()
        viewModel.skipReview(first.transactions[0])
        assertEquals(1, reviewWith(3).skipped)
        viewModel.skipReview(first.transactions[1])
        success { it.review == SmsReviewState.Finished(skipped = 2) }
        assertEquals(emptySet<Long>(), reviewedIds())

        viewModel.undoLastReview()
        reviewWith(3)
        viewModel.reviewSkipped()
        reviewWith(2, 3)
    }

    @Test
    fun `the list moves on and counts once while the check is still being saved`() {
        val gate = CompletableDeferred<Unit>()
        val slow = object : ExpenseRepository by expenses {
            override suspend fun setSmsReviewed(id: Long, reviewed: Boolean) {
                gate.await()
                expenses.setSmsReviewed(id, reviewed)
            }
        }
        val viewModel = viewModel(slow)
        fun waiting(matches: (List<Long>) -> Boolean) = viewModel.transactionListState.await {
            val review = (it as? TransactionListUiState.Success)?.review
            review is SmsReviewState.Waiting && matches(review.transactions.map { row -> row.id })
        }.let { (it as TransactionListUiState.Success).review as SmsReviewState.Waiting }
        val seen = mutableListOf<List<Long>>()
        val listener = CoroutineScope(Dispatchers.Unconfined)
        val first = waiting { true }
        listener.launch {
            viewModel.transactionListState.collect {
                val shown = (it as? TransactionListUiState.Success)?.review as? SmsReviewState.Waiting
                if (shown != null) seen += shown.transactions.map { row -> row.id }
            }
        }

        viewModel.confirmReviews(first.transactions.take(1))
        viewModel.confirmReviews(first.transactions.take(1))
        waiting { it == listOf(3L) }

        gate.complete(Unit)
        viewModel.setQuery("after")
        viewModel.transactionListState.await { it is TransactionListUiState.Success && it.transactions.isEmpty() }
        listener.cancel()
        assertEquals(listOf(listOf(2L, 3L), listOf(3L)), seen.distinct())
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
        viewModel.confirmReviews(listOf(RecentTransaction.IncomeTransaction(salary)))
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

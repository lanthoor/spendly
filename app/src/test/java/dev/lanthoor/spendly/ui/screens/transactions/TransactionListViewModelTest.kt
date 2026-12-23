package dev.lanthoor.spendly.ui.screens.transactions

import dev.lanthoor.spendly.core.model.finance.RecentTransaction
import dev.lanthoor.spendly.core.model.preferences.AiEnrichmentSettings
import dev.lanthoor.spendly.core.model.preferences.AiModelAvailability
import dev.lanthoor.spendly.domain.model.TransactionAiEnrichment
import dev.lanthoor.spendly.domain.repository.PreferencesRepository
import dev.lanthoor.spendly.domain.repository.TransactionAiEnrichmentRepository
import dev.lanthoor.spendly.domain.usecase.transactions.AiEnrichmentEngine
import dev.lanthoor.spendly.domain.usecase.transactions.EnrichSmsTransactionsUseCase
import dev.lanthoor.spendly.testing.FakeAccounts
import dev.lanthoor.spendly.testing.FakeCategories
import dev.lanthoor.spendly.testing.FakeExpenses
import dev.lanthoor.spendly.testing.FakeIncomes
import dev.lanthoor.spendly.testing.MainThreadRule
import dev.lanthoor.spendly.testing.await
import dev.lanthoor.spendly.testing.expense
import dev.lanthoor.spendly.testing.income
import dev.lanthoor.spendly.testing.smsExpense
import dev.lanthoor.spendly.testing.today
import dev.lanthoor.spendly.testing.unused
import kotlinx.coroutines.flow.flowOf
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
    private val preferences = object : PreferencesRepository by unused() {
        override fun getAiEnrichmentSettings() =
            flowOf(AiEnrichmentSettings(true, AiModelAvailability.UNKNOWN, null, null, null, 1, 20))
    }
    private val enrichments = object : TransactionAiEnrichmentRepository by unused() {
        override fun observeAll() = flowOf(emptyList<TransactionAiEnrichment>())
    }
    private val viewModel by lazy {
        TransactionListViewModel(
            expenses, incomes, FakeCategories(), FakeAccounts(), preferences, enrichments,
            EnrichSmsTransactionsUseCase(
                unused(), expenses, incomes, preferences, enrichments, unused(), AiEnrichmentEngine()
            )
        )
    }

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
}

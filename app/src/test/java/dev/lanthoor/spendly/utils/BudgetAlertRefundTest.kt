package dev.lanthoor.spendly.utils

import androidx.test.core.app.ApplicationProvider
import dev.lanthoor.spendly.domain.model.Budget
import dev.lanthoor.spendly.domain.model.Income
import dev.lanthoor.spendly.domain.repository.BudgetRepository
import dev.lanthoor.spendly.testing.FakeBudgets
import dev.lanthoor.spendly.testing.FakeCategories
import dev.lanthoor.spendly.testing.FakeExpenses
import dev.lanthoor.spendly.testing.FakeIncomes
import dev.lanthoor.spendly.testing.expense
import dev.lanthoor.spendly.testing.income
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class BudgetAlertRefundTest {

    /** A budget of ₹1,000 with ₹800 spent, and who was told about it. */
    private suspend fun alerts(vararg incomes: Income): List<Long> {
        val now = LocalDate.now()
        val budget = Budget(1, null, 100_000, now.monthValue, now.year)
        val told = mutableListOf<Long>()
        val budgets = object : BudgetRepository by FakeBudgets(budget) {
            override suspend fun markNotification75Sent(budgetId: Long) {
                told += budgetId
            }
        }
        BudgetNotificationService(
            ApplicationProvider.getApplicationContext(), budgets,
            FakeExpenses(expense(1, 800, date = System.currentTimeMillis())), FakeIncomes(*incomes), FakeCategories()
        ).checkBudgetsAndNotify()
        return told
    }

    @Test
    fun `a refunded amount doesn't count towards an alert`() = runTest {
        assertEquals(listOf(1L), alerts())
        assertEquals(emptyList<Long>(), alerts(income(2, 200).copy(linkedExpenseId = 1)))
    }
}

package dev.lanthoor.spendly.ui.screens.budgets

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.lifecycle.SavedStateHandle
import androidx.test.espresso.Espresso
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.ui.format.formatMonthName
import dev.lanthoor.spendly.domain.model.Budget
import dev.lanthoor.spendly.domain.usecase.budgets.BuildBudgetListStateUseCase
import dev.lanthoor.spendly.testing.FakeBudgets
import dev.lanthoor.spendly.testing.FakeCategories
import dev.lanthoor.spendly.testing.FakeExpenses
import dev.lanthoor.spendly.testing.ScreenTest
import dev.lanthoor.spendly.testing.expense
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

class BudgetListScreenTest : ScreenTest() {
    private val month = YearMonth.now()

    private fun budget(id: Long, categoryId: Long?, rupees: Long) =
        Budget(id, categoryId, rupees * 100, month.monthValue, month.year)

    private val budgets = FakeBudgets(budget(1, null, 10_000), budget(2, 1, 500), budget(3, 2, 200))

    private fun open(budgets: FakeBudgets = this.budgets) {
        val viewModel = BudgetViewModel(
            SavedStateHandle(),
            budgets, FakeCategories(), FakeExpenses(expense(1, 400), expense(2, 260, categoryId = 2)),
            BuildBudgetListStateUseCase()
        )
        show { BudgetListScreen({}, viewModel) }
    }

    @Test
    fun budgetsShowWhatIsLeft() {
        open()

        sees(text(R.string.all_spending_in, formatMonthName(month)), text(R.string.percent, 6))
        sees(text(R.string.budget_left, "₹9,340"), text(R.string.spent_of, "₹660", "₹10,000"))
        sees("Food", text(R.string.budget_left, "₹100"), text(R.string.spent_of, "₹400", "₹500"))
        sees("Travel", text(R.string.budget_over, "₹60"))
    }

    @Test
    fun aBudgetCanBeAddedForAnotherCategory() {
        open()
        tap(text(R.string.title_add_budget))
        button(text(R.string.button_enter_amount)).assertIsNotEnabled()
        type(text(R.string.label_monthly_limit), "1500")
        tap(text(R.string.title_budget_for))
        tap("Shopping")
        tap(text(R.string.title_add_budget))
        sees(text(R.string.msg_budget_added), "Shopping")
        val added = budgets.table.all.last()
        assertEquals(6L to 150_000L, added.categoryId to added.amount)
    }

    @Test
    fun aCategoryBudgetCanBeDeleted() {
        open()
        tap("Food")
        sees(text(R.string.title_edit_budget))
        tap(text(R.string.cd_delete_budget))
        sees(text(R.string.title_delete_category_budget, "Food"))
        tap(text(R.string.button_delete))
        sees(text(R.string.msg_budget_deleted))
        assertEquals(listOf(1L, 3L), budgets.table.all.map { it.id })
    }

    @Test
    fun theOverallBudgetCanBeChanged_andAsksBeforeItIsDeleted() {
        open()
        tap(text(R.string.budget_left, "₹9,340"))
        sees(text(R.string.label_all_spending))
        type(text(R.string.label_monthly_limit), "700")
        tap(text(R.string.button_save))
        sees(text(R.string.msg_budget_updated), text(R.string.budget_left, "₹40"))

        tap(text(R.string.budget_left, "₹40"))
        tap(text(R.string.cd_delete_budget))
        sees(text(R.string.title_delete_overall_budget), text(R.string.msg_delete_overall_budget))
        budgets.table.isBroken = true
        tap(text(R.string.button_delete))
        sees(text(R.string.error_delete_budget))
        assertEquals(3, budgets.table.all.size)
    }

    @Test
    fun withoutBudgets_oneForAllSpendingCanBeAdded() {
        open(FakeBudgets())
        sees(text(R.string.label_no_budgets_configured))
        tap(text(R.string.button_add_a_budget))
        tap(text(R.string.title_budget_for))
        sees(text(R.string.label_every_category))
    }

    @Test
    fun aFailureToLoad_canBeTriedAgain() {
        budgets.table.isBroken = true
        open()
        sees(text(R.string.error_load_budgets))
        budgets.table.isBroken = false
        tap(text(R.string.button_try_again))
        sees("Food")
    }

    @Test
    fun aHalfFilledBudget_asksBeforeItIsDropped() {
        open()
        tap(text(R.string.title_add_budget))
        type(text(R.string.label_monthly_limit), "15")
        Espresso.pressBack()
        tap(text(R.string.button_discard))
        doesNotSee(text(R.string.label_monthly_limit))
        assertEquals(3, budgets.table.all.size)
    }
}

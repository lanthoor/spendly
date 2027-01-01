package dev.lanthoor.spendly.ui.screens.dashboard

import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.model.finance.RecentTransaction
import dev.lanthoor.spendly.core.ui.format.formatMonthYear
import dev.lanthoor.spendly.core.ui.format.formatRupees
import dev.lanthoor.spendly.core.ui.format.formatShortMonth
import dev.lanthoor.spendly.core.ui.format.startMillis
import dev.lanthoor.spendly.core.ui.format.wholeRupees
import dev.lanthoor.spendly.domain.model.Budget
import dev.lanthoor.spendly.domain.model.Expense
import dev.lanthoor.spendly.domain.repository.ExpenseRepository
import dev.lanthoor.spendly.domain.usecase.dashboard.BuildDashboardSummaryUseCase
import dev.lanthoor.spendly.core.model.preferences.YearType
import dev.lanthoor.spendly.testing.FakePreferences
import dev.lanthoor.spendly.testing.FakeAccounts
import dev.lanthoor.spendly.testing.FakeBudgets
import dev.lanthoor.spendly.testing.FakeCategories
import dev.lanthoor.spendly.testing.FakeExpenses
import dev.lanthoor.spendly.testing.FakeIncomes
import dev.lanthoor.spendly.testing.ScreenTest
import dev.lanthoor.spendly.testing.expense
import dev.lanthoor.spendly.testing.income
import dev.lanthoor.spendly.testing.smsExpense
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

class DashboardScreenTest : ScreenTest() {
    private val today = LocalDate.now()
    private val month = YearMonth.from(today)
    private val visited = mutableListOf<String>()

    private fun open(
        expenses: ExpenseRepository,
        incomes: FakeIncomes = FakeIncomes(),
        budgets: FakeBudgets = FakeBudgets(),
        preferences: FakePreferences = FakePreferences()
    ) {
        val viewModel = DashboardViewModel(
            expenses, incomes, FakeCategories(), FakeAccounts(), budgets, preferences, BuildDashboardSummaryUseCase()
        )
        show {
            DashboardScreen(
                onNavigateToBudgets = { visited += "budgets" },
                onNavigateToTransactions = { visited += "transactions" },
                onAddTransaction = { visited += "add to $it" },
                onOpenTransaction = { visited += "open ${it.id()}" },
                viewModel = viewModel
            )
        }
    }

    private fun RecentTransaction.id() = when (this) {
        is RecentTransaction.ExpenseTransaction -> expense.id
        is RecentTransaction.IncomeTransaction -> income.id
    }

    private fun budget(id: Long, categoryId: Long?, rupees: Long) =
        Budget(id, categoryId, rupees * 100, month.monthValue, month.year)

    @Test
    @Config(qualifiers = "w1280dp-h800dp")
    fun aLargeScreen_putsTheCardsBesideEachOther() {
        open(FakeExpenses(expense(1, 400)), budgets = FakeBudgets(budget(1, null, 10_000)))
        sees(text(R.string.label_this_month), text(R.string.title_budgets))
        val balance = compose.onNodeWithText(text(R.string.label_this_month), useUnmergedTree = true).fetchSemanticsNode()
        val budgets = compose.onNodeWithText(text(R.string.title_budgets), useUnmergedTree = true).fetchSemanticsNode()
        assertTrue(budgets.positionInRoot.x > balance.positionInRoot.x + balance.size.width)
    }

    @Test
    fun whatIsAdded_takesItsPlaceUnderTheCards() {
        val expenses = FakeExpenses()
        open(expenses)

        expenses.table.add(expense(1, 400))
        sees("Expense 1")
        expenses.table.add(expense(2, 100))
        sees("Expense 2")

        tap(text(R.string.cd_previous_month))
        doesNotSee("Expense 1")
        tap(text(R.string.cd_next_month))
        sees("Expense 1", "Expense 2")
    }

    @Test
    @Config(qualifiers = "w800dp-h360dp")
    fun onAWideCard_theRaceStopsGrowing() {
        open(FakeExpenses(expense(1, 400)))
        sees(text(R.string.cd_race_expenses_ahead, "₹0", "₹400"))
        compose.onAllNodesWithContentDescription(text(R.string.cd_race_expenses_ahead, "₹0", "₹400"), useUnmergedTree = true)
            .onFirst()
            .assertWidthIsEqualTo(420.dp)
    }

    @Test
    fun theMonthPicker_staysOpenAfterTheScreenIsRebuilt() {
        val restoration = StateRestorationTester(compose)
        val viewModel = DashboardViewModel(
            FakeExpenses(expense(1, 400)), FakeIncomes(), FakeCategories(), FakeAccounts(), FakeBudgets(),
            FakePreferences(), BuildDashboardSummaryUseCase()
        )
        show(setContent = restoration::setContent) { DashboardScreen({}, {}, {}, {}, viewModel = viewModel) }
        tap(text(R.string.cd_choose_month, formatMonthYear(month)))
        sees(text(R.string.title_select_month))

        restoration.emulateSavedInstanceStateRestore()

        sees(text(R.string.title_select_month))
    }

    @Test
    fun theCards_showBalanceForMonthAndYears() {
        open(FakeExpenses(expense(1, 400)), FakeIncomes(income(2, 1_000)))

        sees(formatMonthYear(month), text(R.string.label_this_month), "₹600", text(R.string.percent_kept, 60))
        sees(text(R.string.cd_race_comfortable, "₹1,000", "₹400"))
        val monthDot = text(R.string.cd_show_card, "${formatMonthYear(month)}, ${text(R.string.label_this_month)}")
        val yearDot = text(R.string.cd_show_card, "${month.year}, ${text(R.string.label_calendar_year)}")
        button(monthDot).assertIsSelected()
        button(yearDot).assertIsNotSelected()
        button(yearDot).assertWidthIsEqualTo(48.dp).assertHeightIsEqualTo(48.dp)

        tap(yearDot)
        button(yearDot).assertIsSelected()
        button(monthDot).assertIsNotSelected()
        sees(month.year.toString(), text(R.string.label_financial_year))
    }

    @Test
    fun aJanuaryToDecemberFinancialYear_hasNoCardOfItsOwn() {
        val preferences = FakePreferences().apply { year.value = YearType.CALENDAR }
        open(FakeExpenses(expense(1, 400)), preferences = preferences)
        sees(formatMonthYear(month))

        doesNotSee(text(R.string.label_financial_year))
    }

    @Test
    fun aPastMonth_goesByItsName() {
        open(FakeExpenses(), FakeIncomes())
        val before = month.minusMonths(1)

        compose.onNodeWithContentDescription(text(R.string.cd_previous_month)).performClick()

        sees(text(R.string.msg_nothing_spent_in, formatMonthYear(before)))
        sees(text(R.string.cd_show_card, formatMonthYear(before)))
        doesNotSee(text(R.string.msg_nothing_spent), text(R.string.label_this_month))
    }

    @Test
    fun budgets_showWhatIsLeftAndHowMuchThatIsADay() {
        open(
            FakeExpenses(expense(1, 400), expense(2, 260, categoryId = 2)),
            budgets = FakeBudgets(budget(1, null, 10_000), budget(2, 1, 500), budget(3, 2, 200))
        )

        sees(text(R.string.title_budgets), text(R.string.label_all_spending), text(R.string.budget_left, "₹9,340"))
        val daysLeft = month.lengthOfMonth() - today.dayOfMonth + 1
        val perDay = formatRupees(wholeRupees(934_000L / daysLeft))
        sees(plural(R.plurals.budget_per_day, daysLeft, perDay, daysLeft))
        sees(text(R.string.budget_left, "₹100"), text(R.string.budget_over, "₹60"))

        tap(text(R.string.button_see_all))
        assertEquals(1, visited.size)
    }

    @Test
    fun theOverallBudget_warnsInWordsWhenNearlyUsed() {
        open(FakeExpenses(expense(1, 95)), budgets = FakeBudgets(budget(1, null, 100)))
        sees(text(R.string.budget_nearly_used))
    }

    @Test
    fun aCategoryBudget_warnsInWords() {
        open(FakeExpenses(expense(1, 80)), budgets = FakeBudgets(budget(2, 1, 100)))
        sees(text(R.string.budget_getting_low))
    }

    @Test
    fun anOverspentBudget_hasNoAmountPerDay() {
        open(FakeExpenses(expense(1, 400)), budgets = FakeBudgets(budget(1, null, 100)))

        sees(text(R.string.budget_over, "₹300"))
        val daysLeft = month.lengthOfMonth() - today.dayOfMonth + 1
        doesNotSee(plural(R.plurals.budget_per_day, daysLeft, "₹0", daysLeft))
    }

    @Test
    fun withoutBudgets_theTopSpendingIsComparedWithLastMonth() {
        val before = month.minusMonths(1)
        val then = before.atDay(1).startMillis()
        open(
            FakeExpenses(
                expense(1, 400), expense(2, 300, date = then),
                expense(3, 200, categoryId = 2), expense(4, 200, categoryId = 2, date = then),
                expense(5, 100, categoryId = 12), expense(6, 170, categoryId = 12, date = then)
            )
        )

        sees(text(R.string.title_top_spending), text(R.string.spent_more, "₹100"), text(R.string.spent_less, "₹70"))
        sees(text(R.string.same_as_month, formatShortMonth(before)))
        tap(text(R.string.button_set_budget))
        assertEquals(listOf("budgets"), visited)
    }

    @Test
    fun theLatestTransactions_openWhenTapped() {
        open(
            FakeExpenses(smsExpense(1).copy(description = "Swiggy"), expense(2, 5, accountId = 99)),
            FakeIncomes(income(3, 50))
        )

        scrollTo("Income 3")
        sees(text(R.string.cd_from_sms), text(R.string.two_details, text(R.string.label_today), "My Account"))
        sees(text(R.string.amount_received, "₹50"), text(R.string.label_today))
        tap("Swiggy")
        tap("Income 3")
        assertEquals(listOf("open 1", "open 3"), visited)
    }

    @Test
    fun anEmptyMonth_invitesToAddSomething() {
        open(FakeExpenses())

        sees(text(R.string.cd_race_friends), text(R.string.empty_no_transactions_title))
        sees(text(R.string.msg_nothing_spent))
        scrollTo(text(R.string.button_add_a_transaction))
        sees(text(R.string.msg_no_data_in_month, formatMonthYear(month)))
        tap(text(R.string.button_add_a_transaction))
        doesNotSee(text(R.string.button_see_all))
        assertEquals(listOf("add to $month"), visited)
    }

    @Test
    fun anotherMonth_canBeReachedByArrowsAndByThePicker() {
        open(FakeExpenses(expense(1, 400)))
        val before = month.minusMonths(1)
        tap(text(R.string.cd_previous_month))
        sees(text(R.string.cd_choose_month, formatMonthYear(before)))
        doesNotSee(text(R.string.label_month), text(R.string.label_this_month))
        tap(text(R.string.cd_next_month))
        sees(text(R.string.cd_choose_month, formatMonthYear(month)))

        tap(text(R.string.cd_choose_month, formatMonthYear(month)))
        sees(text(R.string.title_select_month))
        tap(text(R.string.cd_next_year))
        tap(text(R.string.cd_previous_year))
        tap(text(R.string.cd_previous_year))
        val picked = YearMonth.of(month.year - 1, 3)
        tap(formatMonthYear(picked))
        doesNotSee(text(R.string.title_select_month))
        sees(text(R.string.cd_choose_month, formatMonthYear(picked)))

        tap(text(R.string.cd_choose_month, formatMonthYear(picked)))
        button(formatMonthYear(picked)).assertIsSelected()
        tap(text(R.string.label_this_month))
        doesNotSee(text(R.string.title_select_month))
        sees(text(R.string.cd_choose_month, formatMonthYear(month)))
    }

    @Test
    fun aCancelledPicker_keepsTheMonth() {
        open(FakeExpenses())
        tap(text(R.string.cd_choose_month, formatMonthYear(month)))
        tap(text(R.string.cd_next_year))
        tap(text(R.string.button_cancel))
        sees(text(R.string.cd_choose_month, formatMonthYear(month)))
    }

    @Test
    fun whileLoading_itSaysSo() {
        open(object : ExpenseRepository by FakeExpenses() {
            override fun getAllExpenses(): Flow<List<Expense>> = flow { awaitCancellation() }
        })
        sees(text(R.string.msg_loading_dashboard))
    }

    @Test
    fun aFailureToLoad_canBeTriedAgain() {
        val expenses = FakeExpenses(expense(1, 400))
        expenses.table.isBroken = true
        open(expenses)
        sees(text(R.string.error_load_dashboard))
        expenses.table.isBroken = false
        tap(text(R.string.button_try_again))
        sees(text(R.string.title_top_spending))
    }
}

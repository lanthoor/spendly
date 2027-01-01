package dev.lanthoor.spendly.ui.screens.analytics

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.ui.format.formatMonthName
import dev.lanthoor.spendly.core.ui.format.formatMonthYear
import dev.lanthoor.spendly.core.ui.format.startMillis
import dev.lanthoor.spendly.domain.model.Budget
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.domain.model.Expense
import dev.lanthoor.spendly.domain.repository.ExpenseRepository
import dev.lanthoor.spendly.domain.usecase.analytics.AnalyticsPeriod
import dev.lanthoor.spendly.domain.usecase.analytics.AnalyticsStateInput
import dev.lanthoor.spendly.domain.usecase.analytics.AnalyticsStateResult
import dev.lanthoor.spendly.domain.usecase.analytics.BuildAnalyticsStateUseCase
import dev.lanthoor.spendly.core.model.preferences.YearType
import dev.lanthoor.spendly.testing.FakePreferences
import dev.lanthoor.spendly.testing.FakeBudgets
import dev.lanthoor.spendly.testing.FakeCategories
import dev.lanthoor.spendly.testing.FakeExpenses
import dev.lanthoor.spendly.testing.FakeIncomes
import dev.lanthoor.spendly.testing.ScreenTest
import dev.lanthoor.spendly.testing.expense
import dev.lanthoor.spendly.testing.income
import dev.lanthoor.spendly.ui.screens.analytics.components.CategoryChangesCard
import dev.lanthoor.spendly.ui.screens.analytics.components.MoneyTrendCard
import dev.lanthoor.spendly.ui.screens.analytics.components.RunningTotalCard
import dev.lanthoor.spendly.ui.screens.analytics.components.TrendRow
import dev.lanthoor.spendly.ui.screens.analytics.components.canvas.CustomLineChart
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

class AnalyticsScreenTest : ScreenTest() {
    private val month = YearMonth.now()
    private val lastMonth = month.minusMonths(1).atDay(1).startMillis()
    private val lastYear = LocalDate.of(month.year - 1, 1, 1).startMillis()
    private val added = mutableListOf<YearMonth?>()
    private val preferences = FakePreferences()

    private fun open(expenses: ExpenseRepository, incomes: FakeIncomes = FakeIncomes()) {
        val viewModel = AnalyticsViewModel(
            expenses, incomes, FakeCategories(), FakeBudgets(), preferences, BuildAnalyticsStateUseCase()
        )
        show { AnalyticsScreen({ added += it }, viewModel) }
    }

    @Test
    fun aJanuaryToDecemberFinancialYear_isNotOfferedAsWellAsTheCalendarYear() {
        open(FakeExpenses(expense(1, 400)))
        tap(text(R.string.label_financial_year))
        sees(text(R.string.total_spent_financial_year, "₹400"))

        preferences.year.value = YearType.CALENDAR

        sees(text(R.string.total_spent_year, "₹400"))
        
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp")
    fun aLargeScreen_putsTheCategoriesBesideTheRunningTotal() {
        open(FakeExpenses(expense(1, 400)))
        sees(text(R.string.title_where_it_went), text(R.string.button_show_as_list))
        val list = compose.onNodeWithText(text(R.string.button_show_as_list), useUnmergedTree = true).fetchSemanticsNode()
        val categories = compose.onNodeWithText(text(R.string.title_where_it_went), useUnmergedTree = true)
            .fetchSemanticsNode()
        assertTrue(categories.positionInRoot.x > list.positionInRoot.x + list.size.width)
    }

    @Test
    fun theHeadline_comparesWithLastMonth() {
        val expenses = FakeExpenses(expense(1, 400), expense(2, 300, date = lastMonth))
        open(expenses)
        sees(text(R.string.total_spent_month, "₹400"), text(R.string.compare_more_month, "₹100"))
        sees(text(R.string.title_where_it_went), "Food")
        sees(text(R.string.spent_more, "₹100"))

        expenses.table.replace(expense(1, 250))
        sees(text(R.string.compare_less_month, "₹50"), text(R.string.spent_less, "₹50"))

        expenses.table.replace(expense(1, 300))
        sees(text(R.string.compare_same_month), text(R.string.spent_same))

        expenses.table.remove(2)
        sees(text(R.string.total_spent_month, "₹300"))
        doesNotSee(text(R.string.spent_same), text(R.string.compare_same_month))
    }

    @Test
    fun theHeadline_comparesWithLastYear() {
        val expenses = FakeExpenses(expense(1, 400), expense(2, 1_000, date = lastYear))
        open(expenses)
        tap(text(R.string.label_calendar_year))
        sees(text(R.string.total_spent_year, "₹400"), text(R.string.compare_less_year, "₹600"))
        expenses.table.replace(expense(1, 1_500))
        sees(text(R.string.compare_more_year, "₹500"))
        expenses.table.replace(expense(1, 1_000))
        sees(text(R.string.compare_same_year))
        expenses.table.remove(2)
        sees(text(R.string.total_spent_year, "₹1,000"))
        tap(text(R.string.label_financial_year))
        sees(text(R.string.total_spent_financial_year, "₹1,000"))
    }

    @Test
    fun aYear_alsoShowsShareAndMonths() {
        open(FakeExpenses(expense(1, 400)), FakeIncomes(income(2, 900)))
        scrollTo(text(R.string.title_where_it_went))
        doesNotSee(text(R.string.title_month_by_month))
        tap(text(R.string.label_calendar_year))
        scrollTo(text(R.string.title_month_by_month))
        sees(text(R.string.label_income), text(R.string.label_expenses), text(R.string.label_balance))
    }

    @Test
    fun withOnlyIncome_nothingIsShownAsSpent() {
        open(FakeExpenses(), FakeIncomes(income(1, 900)))
        sees(text(R.string.total_spent_month, "₹0"))
        doesNotSee(text(R.string.msg_no_data_available))
    }

    @Test
    fun aPastMonth_canBeOpened_andMonthsToComeCannot() {
        open(FakeExpenses(expense(1, 400), expense(2, 300, date = lastMonth)))
        val before = month.minusMonths(1)
        sees(text(R.string.total_spent_month, "₹400"))
        compose.onNodeWithContentDescription(text(R.string.cd_next_month)).assertIsNotEnabled()

        compose.onNodeWithContentDescription(text(R.string.cd_previous_month)).performClick()
        sees(text(R.string.total_spent_in, "₹300", formatMonthYear(before)))
        sees(formatMonthName(before))
        doesNotSee(text(R.string.label_month))
        doesNotSee(text(R.string.total_spent_month, "₹300"))

        compose.onNodeWithContentDescription(text(R.string.cd_previous_month)).performClick()
        sees(text(R.string.msg_no_data_in_month, formatMonthYear(before.minusMonths(1))))

        compose.onNodeWithContentDescription(text(R.string.cd_next_month)).performClick()
        compose.onNodeWithContentDescription(text(R.string.cd_next_month)).performClick()
        sees(text(R.string.total_spent_month, "₹400"), text(R.string.compare_more_month, "₹100"))
    }

    @Test
    fun aYear_hasNoMonthControl() {
        open(FakeExpenses(expense(1, 400)))
        tap(text(R.string.label_calendar_year))
        sees(text(R.string.total_spent_year, "₹400"))
        compose.onNodeWithContentDescription(text(R.string.cd_previous_month)).assertDoesNotExist()
    }

    @Test
    fun withoutTransactions_oneCanBeAdded() {
        open(FakeExpenses())
        sees(text(R.string.total_spent_month, "₹0"), text(R.string.msg_no_data_available))
        tap(text(R.string.button_add_a_transaction))
        assertEquals(listOf(month), added)
    }

    @Test
    fun addingFromAnEmptyPastMonth_saysWhichMonth() {
        open(FakeExpenses())
        sees(text(R.string.total_spent_month, "₹0"))
        compose.onNodeWithContentDescription(text(R.string.cd_previous_month)).performClick()
        sees(text(R.string.msg_no_data_in_month, formatMonthYear(month.minusMonths(1))))
        tap(text(R.string.button_add_a_transaction))
        assertEquals(listOf(month.minusMonths(1)), added)
    }

    @Test
    fun aFailureToLoad_canBeTriedAgain() {
        val expenses = FakeExpenses(expense(1, 400))
        expenses.table.isBroken = true
        open(expenses)
        sees(text(R.string.msg_error_loading_analytics))
        expenses.table.isBroken = false
        tap(text(R.string.button_try_again))
        sees(text(R.string.title_where_it_went))
    }

    @Test
    fun whileLoading_nothingIsClaimed() {
        open(object : ExpenseRepository by FakeExpenses() {
            override fun getAllExpenses(): Flow<List<Expense>> = flow { awaitCancellation() }
        })
        sees(text(R.string.label_month))
        doesNotSee(text(R.string.msg_no_data_available), text(R.string.msg_error_loading_analytics))
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi", fontScale = 2f)
    fun withLargeText_thePeriodsAreOneUnderAnother_andStillSwitch() {
        open(FakeExpenses(expense(1, 400)))
        val month = button(text(R.string.label_month)).getUnclippedBoundsInRoot()
        val year = button(text(R.string.label_calendar_year)).getUnclippedBoundsInRoot()
        assertTrue(year.top >= month.bottom)

        tap(text(R.string.label_calendar_year))
        seesPart(text(R.string.total_spent_year, "₹400"))
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi", fontScale = 2f)
    fun withLargeText_thePeriodsCanStillBeSwitchedWithNothingToShow() {
        open(FakeExpenses())
        sees(text(R.string.msg_no_data_available))

        tap(text(R.string.label_calendar_year))
        sees(text(R.string.msg_no_data_available))
    }

    private fun result(
        period: AnalyticsPeriod,
        today: LocalDate,
        before: LocalDate,
        budgets: List<Budget> = emptyList()
    ): AnalyticsStateResult = BuildAnalyticsStateUseCase().execute(
        AnalyticsStateInput(
            expenses = listOf(expense(1, 400, date = today.startMillis()), expense(2, 300, date = before.startMillis())),
            incomes = emptyList(), categories = Category.PREDEFINED, budgets = budgets, period = period, today = today
        )
    )

    @Test
    fun theRunningTotal_isSpokenWithItsBudget() {
        val december = result(
            AnalyticsPeriod.MONTH, LocalDate.of(2026, 12, 23), LocalDate.of(2026, 11, 2),
            listOf(Budget(1, null, 100_000, 12, 2026))
        )
        show { RunningTotalCard(december) }
        sees("December", "November")
        val spoken = text(R.string.cd_running_total, "December", "₹400", "November", "₹300")
        sees(spoken + " " + text(R.string.budget_amount, "₹1,000") + ".")
    }

    @Test
    fun theBudget_isNamedOnTheChartUntilTextIsLarge() {
        val december = result(
            AnalyticsPeriod.MONTH, LocalDate.of(2026, 12, 23), LocalDate.of(2026, 11, 2),
            listOf(Budget(1, null, 100_000, 12, 2026))
        )
        var fontScale by mutableFloatStateOf(1f)
        show {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                RunningTotalCard(december)
            }
        }
        // Drawn on the chart, so not a text of its own
        sees("December", "November")
        doesNotSee(text(R.string.budget_amount, "₹1,000"))

        fontScale = 2f
        sees(text(R.string.budget_amount, "₹1,000"))
    }

    @Test
    fun aMonth_isComparedWithTheSameDays() {
        val month = result(AnalyticsPeriod.MONTH, LocalDate.of(2026, 12, 23), LocalDate.of(2026, 11, 2))
        show { CategoryChangesCard(month) }
        sees(text(R.string.compared_with, text(R.string.date_span, "1", "23 Nov")))
    }

    @Test
    fun aFinancialYear_isComparedOverNewYear() {
        val year = result(AnalyticsPeriod.FINANCIAL_YEAR, LocalDate.of(2026, 1, 9), LocalDate.of(2024, 5, 2))
        show {
            Column {
                RunningTotalCard(year)
                CategoryChangesCard(year)
            }
        }
        sees(text(R.string.compared_with, text(R.string.date_span, "1 Apr 2024", "9 Jan 2025")))
        sees("2025-26", "2024-25")
    }

    @Test
    fun aCalendarYear_isComparedWithinOneYear() {
        val year = result(AnalyticsPeriod.CALENDAR_YEAR, LocalDate.of(2026, 12, 23), LocalDate.of(2025, 5, 2))
        show { CategoryChangesCard(year) }
        sees(text(R.string.compared_with, text(R.string.date_span, "1 Jan", "23 Dec 2025")))
    }

    private fun showScrolling(content: @Composable () -> Unit) =
        show { Column(Modifier.verticalScroll(rememberScrollState())) { content() } }

    @Test
    fun theRunningTotal_canBeReadAsAList() {
        val december = result(
            AnalyticsPeriod.MONTH, LocalDate.of(2026, 12, 23), LocalDate.of(2026, 11, 2),
            listOf(Budget(1, null, 100_000, 12, 2026))
        )
        showScrolling { RunningTotalCard(december) }
        doesNotSee(text(R.string.chart_day, 2))

        tap(text(R.string.button_show_as_list))
        sees(text(R.string.budget_amount, "₹1,000"), text(R.string.chart_day, 2), "₹300")
        sees(text(R.string.chart_day, 23), "₹400")

        tap(text(R.string.button_hide_list))
        doesNotSee(text(R.string.chart_day, 2))
    }

    @Test
    fun aYearsRunningTotal_isListedByMonth() {
        val year = result(AnalyticsPeriod.CALENDAR_YEAR, LocalDate.of(2026, 3, 9), LocalDate.of(2025, 5, 2))
        showScrolling { RunningTotalCard(year) }
        tap(text(R.string.button_show_as_list))
        sees("January", "March", "December")
    }

    @Test
    fun eachCategory_isReadWithItsAmountAndShare() {
        val month = result(AnalyticsPeriod.MONTH, LocalDate.of(2026, 12, 23), LocalDate.of(2026, 11, 2))
        show { CategoryChangesCard(month) }
        val share = text(
            R.string.category_share,
            text(R.string.percent, 100),
            plural(1)
        )

        val row = hasText("Food") and hasText("₹400") and hasText(share)
        compose.onNode(row).assertExists()
    }

    @Test
    fun aTinyShare_isNotCalledNothing() {
        open(FakeExpenses(expense(1, 1), expense(2, 999, categoryId = 2)))
        val tiny = text(R.string.category_share, text(R.string.percent_under, 1), plural(1))
        val rest = text(R.string.category_share, text(R.string.percent, 99), plural(1))
        scrollTo(tiny)
        sees(tiny, rest)
    }

    private fun plural(count: Int): String = InstrumentationRegistry.getInstrumentation().targetContext
        .resources.getQuantityString(R.plurals.plurals_transactions, count, count)

    @Test
    fun theMonths_canBeReadAsAList() {
        val year = BuildAnalyticsStateUseCase().execute(
            AnalyticsStateInput(
                expenses = listOf(expense(1, 400, date = LocalDate.of(2026, 2, 5).startMillis())),
                incomes = listOf(income(2, 900, date = LocalDate.of(2026, 1, 5).startMillis())),
                categories = Category.PREDEFINED, budgets = emptyList(),
                period = AnalyticsPeriod.CALENDAR_YEAR, today = LocalDate.of(2026, 3, 9)
            )
        )
        showScrolling { MoneyTrendCard(year) }
        tap(text(R.string.button_show_as_list))
        sees(text(R.string.chart_month, "January", 2026), "₹900")
        sees(text(R.string.chart_month, "February", 2026), "₹400", "₹500")
    }

    @Test
    fun aTappedPointInTheChart_showsItsMonth() {
        val rows = listOf(
            TrendRow("2026-01", income = 10_000, expenses = 5_000, balance = 5_000),
            TrendRow("2026-02", income = 50_000, expenses = 20_000, balance = 35_000)
        )
        show { CustomLineChart(rows, enableEntryAnimation = false) }

        val chart = compose.onNode(hasContentDescription(text(R.string.analytics_chart_intro), substring = true))
        // The highest amount stands in the right half, near the top
        chart.performTouchInput { click(Offset(width * 0.75f, top + 50.dp.toPx())) }

        sees(
            text(R.string.chart_month, "February", 2026),
            "${text(R.string.label_income)} ₹500",
            "${text(R.string.label_expenses)} ₹200",
            "${text(R.string.label_balance)} ₹350"
        )
        chart.performTouchInput { click(Offset(width * 0.75f, top + 245.dp.toPx())) }
        doesNotSee(text(R.string.chart_month, "February", 2026))

        // A tap on the amounts puts them away too
        chart.performTouchInput { click(Offset(width * 0.75f, top + 50.dp.toPx())) }
        compose.onNodeWithText(text(R.string.chart_month, "February", 2026)).performTouchInput { click() }
        doesNotSee(text(R.string.chart_month, "February", 2026))
    }
}

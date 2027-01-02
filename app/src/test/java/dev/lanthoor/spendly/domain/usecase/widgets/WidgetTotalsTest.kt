package dev.lanthoor.spendly.domain.usecase.widgets

import dev.lanthoor.spendly.testing.expense
import dev.lanthoor.spendly.testing.income
import dev.lanthoor.spendly.testing.today
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetTotalsTest {

    @Test
    fun monthWidgetTotals_linkedRefund_comesOffSpending() {
        val totals = monthWidgetTotals(
            listOf(expense(1, rupees = 500)),
            listOf(income(2, rupees = 200).copy(linkedExpenseId = 1), income(3, rupees = 1_000)),
            YearMonth.from(LocalDate.now())
        )

        assertEquals(30_000L, totals.expenses)
        assertEquals(100_000L, totals.income)
    }

    @Test
    fun monthWidgetTotals_otherMonth_isLeftOut() {
        val totals = monthWidgetTotals(
            listOf(expense(1, rupees = 500, date = today)),
            emptyList(),
            YearMonth.from(LocalDate.now()).minusMonths(1)
        )

        assertEquals(true, totals.isEmpty)
    }
}

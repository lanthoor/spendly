package dev.lanthoor.spendly.ui.navigation

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

class AddTransactionRouteTest {
    private val today = LocalDate.of(2026, 12, 28)

    @Test
    fun `a month that is over opens Add on its last day`() {
        val lastOfMay = LocalDate.of(2026, 5, 31).toEpochDay()
        assertEquals(
            "transactions/add?day=$lastOfMay",
            Screen.AddTransaction.createRoute(YearMonth.of(2026, 5), today)
        )
    }

    @Test
    fun `the day can be left out of the route`() {
        val day = Screen.AddTransaction.arguments.single()
        assertEquals(Screen.AddTransaction.ARG_DAY, day.name)
        assertEquals(-1L, day.argument.defaultValue)
    }

    @Test
    fun `this month, a later one or none opens Add on today`() {
        assertEquals("transactions/add", Screen.AddTransaction.createRoute())
        listOf(YearMonth.of(2026, 12), YearMonth.of(2027, 1), null).forEach {
            assertEquals("transactions/add", Screen.AddTransaction.createRoute(it, today))
        }
    }
}

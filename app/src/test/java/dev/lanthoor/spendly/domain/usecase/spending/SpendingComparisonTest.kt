package dev.lanthoor.spendly.domain.usecase.spending

import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.domain.model.Expense
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class SpendingComparisonTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val december = YearMonth.of(2026, 12)
    private val food = Category(1, "Food", "food", 0, false, 1)
    private val others = Category(Category.OTHERS_CATEGORY_ID, "Others", "others", 0, false, 2)

    private fun expense(day: LocalDate, amount: Long, categoryId: Long? = 1L, hour: Int = 12) = Expense(
        id = 0, amount = amount, categoryId = categoryId,
        date = day.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli(),
        description = "x", accountId = 1, createdAt = 0, modifiedAt = 0
    )

    @Test
    fun `a running month is compared up to the same day`() {
        val today = LocalDate.of(2026, 12, 23)
        assertEquals(DayRange(december.atDay(1), today), SpendingComparison.elapsedDays(december, today))
        assertEquals(
            DayRange(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 23)),
            SpendingComparison.sameDaysOfPreviousMonth(december, today)
        )
    }

    @Test
    fun `a finished month is compared whole`() {
        val today = LocalDate.of(2027, 1, 5)
        assertEquals(december.atEndOfMonth(), SpendingComparison.elapsedDays(december, today).end)
        assertEquals(
            LocalDate.of(2026, 11, 30),
            SpendingComparison.sameDaysOfPreviousMonth(december, today).end
        )
    }

    @Test
    fun `the last days fit into a shorter month before`() {
        val march = YearMonth.of(2026, 3)
        assertEquals(
            LocalDate.of(2026, 2, 28),
            SpendingComparison.sameDaysOfPreviousMonth(march, LocalDate.of(2026, 3, 30)).end
        )
        assertEquals(
            LocalDate.of(2026, 3, 31),
            SpendingComparison.sameDaysOfPreviousMonth(YearMonth.of(2026, 4), LocalDate.of(2026, 4, 30)).end
        )
    }

    @Test
    fun `totals include both ends of the range`() {
        val expenses = listOf(
            expense(LocalDate.of(2026, 12, 1), 100, hour = 0),
            expense(LocalDate.of(2026, 12, 23), 200, hour = 23),
            expense(LocalDate.of(2026, 12, 24), 400, hour = 0)
        )
        val days = DayRange(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 23))
        assertEquals(300L, SpendingComparison.total(expenses, days, zone))
    }

    @Test
    fun `categories come biggest first with last month beside them`() {
        val expenses = listOf(
            expense(LocalDate.of(2026, 12, 2), 100),
            expense(LocalDate.of(2026, 12, 3), 500, categoryId = null),
            expense(LocalDate.of(2026, 11, 3), 250),
            expense(LocalDate.of(2026, 11, 29), 900)
        )
        val today = LocalDate.of(2026, 12, 10)
        val changes = SpendingComparison.byCategory(
            expenses, listOf(food, others),
            SpendingComparison.elapsedDays(december, today),
            SpendingComparison.sameDaysOfPreviousMonth(december, today),
            zone
        )
        assertEquals(listOf(others, food), changes.map { it.category })
        assertEquals(listOf(0L, 250L), changes.map { it.previousAmount })
        assertEquals(-150L, changes[1].difference)
    }
}

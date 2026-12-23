package dev.lanthoor.spendly.utils

import dev.lanthoor.spendly.domain.model.Budget
import dev.lanthoor.spendly.testing.RealStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BudgetNotificationTextTest {
    private val overall = Budget(1, null, 10_000_00, 12, 2026)
    private val food = Budget(2, 1, 1_000_00, 12, 2026)

    private fun title(budget: Budget, name: String?, spent: Long) =
        budgetNotificationTitle(budget, name, spent, RealStrings::get)

    private fun text(limit: Long, spent: Long) = budgetNotificationText(limit, spent, RealStrings::get)

    @Test
    fun `the title names the budget and how much of it is used`() {
        assertTrue(title(food, "Food", 800_00).let { "Food" in it && "80%" in it })
        assertTrue(title(food, null, 800_00).let { "No category" in it && "80%" in it })
        assertTrue(title(overall, null, 12_000_00).let { "No category" !in it && "120%" in it })
    }

    @Test
    fun `the text says what is left, or how far over it is`() {
        val left = text(1_000_00, 800_00)
        assertTrue(left, "₹200" in left && "₹1,000" in left)
        val over = text(1_000_00, 1_250_50)
        assertTrue(over, "₹250.50" in over && "₹1,000" in over)
        val reached = text(1_000_00, 1_000_00)
        assertTrue(reached, "₹1,000" in reached)
        assertEquals(3, setOf(left, over, reached).size)
    }
}

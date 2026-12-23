package dev.lanthoor.spendly.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class BudgetLevelTest {
    @Test
    fun `the level changes at 75, at 90 and above 100 percent`() {
        assertEquals(BudgetLevel.PLENTY, budgetLevel(74.9f))
        assertEquals(BudgetLevel.GETTING_LOW, budgetLevel(75f))
        assertEquals(BudgetLevel.GETTING_LOW, budgetLevel(89.9f))
        assertEquals(BudgetLevel.NEARLY_USED, budgetLevel(90f))
        assertEquals(BudgetLevel.NEARLY_USED, budgetLevel(100f))
        assertEquals(BudgetLevel.OVERSPENT, budgetLevel(100.1f))
    }
}

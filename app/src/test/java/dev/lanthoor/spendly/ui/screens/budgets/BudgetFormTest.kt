package dev.lanthoor.spendly.ui.screens.budgets

import dev.lanthoor.spendly.domain.model.Budget
import dev.lanthoor.spendly.domain.model.Category
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth

class BudgetFormTest {
    private val december = YearMonth.of(2026, 12)
    private val food = Budget(3, 1, 500_000, 12, 2026, notification75Sent = true)

    @Test
    fun `a limit above a thousand opens and saves unchanged`() {
        val form = BudgetForm(food)
        assertTrue(form.canSave)
        assertEquals(food, form.toBudget(december))
    }

    @Test
    fun `a new limit counts from this month and allows alerts again`() {
        val saved = BudgetForm(food).copy(amount = "6000.50").toBudget(december)
        assertEquals(Budget(3, 1, 600_050, 12, 2026), saved)
        assertEquals(1, BudgetForm(food).toBudget(december.plusMonths(1))?.month)
    }

    @Test
    fun `needs an amount`() {
        assertFalse(BudgetForm().canSave)
        assertNull(BudgetForm(amount = "0").toBudget(december))
    }

    @Test
    fun `offers only what has no budget yet, and the one being edited`() {
        val categories = Category.PREDEFINED.take(2)
        val taken = listOf(food, Budget(4, null, 1, 12, 2026))
        assertEquals(listOf(categories[1].id), budgetChoices(categories, taken, null).map { it?.id })
        assertEquals(listOf(1L, categories[1].id), budgetChoices(categories, taken, food).map { it?.id })
        assertEquals(listOf(null, 1L), budgetChoices(categories.take(1), emptyList(), null).map { it?.id })
    }

    @Test
    fun `is changed only while something differs from how it opened`() {
        assertFalse(BudgetForm(categoryId = 2).isChanged)
        assertFalse(BudgetForm(food).isChanged)
        assertFalse(BudgetForm(food).copy(amount = "5000.00").isChanged)

        assertTrue(BudgetForm(categoryId = 2).copy(amount = "1").isChanged)
        assertTrue(BudgetForm(categoryId = 2).copy(categoryId = null).isChanged)
        assertTrue(BudgetForm(food).copy(amount = "6000").isChanged)
        assertTrue(BudgetForm(food).copy(amount = "").isChanged)
        assertTrue(BudgetForm(food).copy(categoryId = 2).isChanged)
        assertFalse(BudgetForm(food).copy(categoryId = 2).copy(categoryId = food.categoryId).isChanged)
        assertFalse(BudgetForm(food).copy(amount = "6000", isBusy = true).isChanged)
    }
}

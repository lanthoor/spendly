package dev.lanthoor.spendly.ui.screens.editor

import dev.lanthoor.spendly.core.model.finance.IncomeSource
import dev.lanthoor.spendly.core.model.finance.TransactionType
import dev.lanthoor.spendly.core.ui.format.startMillis
import dev.lanthoor.spendly.domain.model.Budget
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.domain.model.Expense
import dev.lanthoor.spendly.domain.model.Income
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TransactionFormTest {
    private val categories = Category.PREDEFINED
    private val day = LocalDate.of(2026, 12, 23).startMillis()

    private fun expense(id: Long, rupees: Long, categoryId: Long = 1, date: Long = day) = Expense(
        id = id, amount = rupees * 100, categoryId = categoryId, date = date, description = "Swiggy",
        accountId = 2, createdAt = 5, modifiedAt = 5, smsSourceId = 9, smsBody = "Rs.420 spent",
        smsConfidence = 0.9f, smsTimestamp = 7, smsReviewed = false
    )

    private fun income(categoryId: Long, linked: Long? = null) = Income(
        id = 4, amount = 79_950, categoryId = categoryId, source = IncomeSource.RENTAL, date = day,
        description = "Rent from flat", accountId = 1, isRecurring = true, linkedExpenseId = linked,
        createdAt = 5, modifiedAt = 5
    )

    @Test
    fun `a new expense starts in Others and a new income in Salary`() {
        assertEquals(Category.OTHERS_CATEGORY_ID, TransactionForm().categoryId)
        assertEquals(101L, TransactionForm().withType(TransactionType.INCOME).categoryId)
    }

    @Test
    fun `switching type keeps the amount and drops the refund link`() {
        val income = TransactionForm(type = TransactionType.INCOME, amount = "42", categoryId = 108, refundForId = 3)
        val expense = income.withType(TransactionType.EXPENSE)
        assertEquals("42", expense.amount)
        assertNull(expense.refundForId)
        assertEquals(income, income.withType(TransactionType.INCOME))
    }

    @Test
    fun `nothing is saved without an amount`() {
        assertNull(TransactionForm(amount = "").toExpense(categories, now = 1))
        assertNull(TransactionForm(amount = "0.00").toIncome(categories, now = 1))
    }

    @Test
    fun `an empty note falls back to the category name`() {
        val saved = TransactionForm(amount = "420", categoryId = 1, note = "  ").toExpense(categories, now = 1)
        assertEquals("Food", saved?.description)
        assertEquals(42_000L, saved?.amount)
    }

    @Test
    fun `editing keeps what the form does not show and marks the SMS as checked`() {
        val original = expense(3, 1_250)
        val saved = TransactionForm.of(original).copy(amount = "1300.5").toExpense(categories, 99, original)
        assertEquals(original.copy(amount = 130_050, modifiedAt = 99, smsReviewed = true), saved)
    }

    @Test
    fun `income keeps its old source until the category changes`() {
        val original = income(categoryId = 13)
        val form = TransactionForm.of(original)
        assertEquals("799.50", form.amount)
        assertEquals(IncomeSource.RENTAL, form.toIncome(categories, 9, original)?.source)
        assertTrue(form.toIncome(categories, 9, original)?.isRecurring == true)
        assertEquals(IncomeSource.BONUS, form.copy(categoryId = 109).toIncome(categories, 9, original)?.source)
        assertEquals(IncomeSource.OTHER, form.copy(categoryId = 1).toIncome(categories, 9, original)?.source)
    }

    @Test
    fun `refund link is offered for refunds and for income already linked`() {
        assertTrue(TransactionForm.of(income(108)).canLinkExpense)
        assertTrue(TransactionForm.of(income(101, linked = 7)).canLinkExpense)
        assertFalse(TransactionForm.of(income(101)).canLinkExpense)
        assertFalse(TransactionForm(categoryId = 108).canLinkExpense)
    }

    @Test
    fun `budget left ignores other months, other categories and the edited expense`() {
        val november = LocalDate.of(2026, 11, 30).startMillis()
        val choices = EditorChoices(
            categories = categories,
            expenses = listOf(expense(1, 4_000), expense(2, 440), expense(3, 900, date = november), expense(4, 70, 12)),
            budgets = listOf(Budget(1, 1, 500_000, 12, 2026), Budget(2, null, 9_900_000, 12, 2026))
        )
        val form = TransactionForm(categoryId = 1, date = day)
        assertEquals(56_000L, choices.budgetLeft(form, editedId = null))
        assertEquals(100_000L, choices.budgetLeft(form, editedId = 2))
        assertNull(choices.budgetLeft(form.copy(categoryId = 6), editedId = null))
    }

    @Test
    fun `differs only in what would be saved differently`() {
        val start = TransactionForm(amount = "250", date = 600_000, note = "Milk")
        assertFalse(start.differsFrom(start))
        assertFalse(start.copy(amount = "250.00", date = 600_000 + 59_000, note = " Milk ").differsFrom(start))

        val changes = listOf(
            start.withType(TransactionType.INCOME),
            start.copy(amount = "251"),
            start.copy(amount = ""),
            start.copy(categoryId = 2),
            start.copy(accountId = 2),
            start.copy(date = 660_000),
            start.copy(note = "Bread"),
            start.copy(refundForId = 1)
        )
        changes.forEach { assertTrue(it.toString(), it.differsFrom(start)) }
    }
}

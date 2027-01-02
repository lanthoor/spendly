package dev.lanthoor.spendly.domain.usecase.spending

import dev.lanthoor.spendly.testing.expense
import dev.lanthoor.spendly.testing.income
import org.junit.Assert.assertEquals
import org.junit.Test

class RefundsTest {
    private fun refund(id: Long, rupees: Long, of: Long) = income(id, rupees).copy(linkedExpenseId = of)

    @Test
    fun `a refund comes off its expense and is no longer income`() {
        val net = netOfRefunds(listOf(expense(1, 500), expense(2, 90)), listOf(refund(1, 150, of = 1), income(2, 40)))

        assertEquals(listOf(35_000L, 9_000L), net.expenses.map { it.amount })
        assertEquals(listOf(2L to 4_000L), net.incomes.map { it.id to it.amount })
    }

    @Test
    fun `what is refunded beyond the expense stays income, so the balance holds`() {
        val net = netOfRefunds(listOf(expense(1, 500)), listOf(refund(1, 300, of = 1), refund(2, 300, of = 1)))

        assertEquals(listOf(0L), net.expenses.map { it.amount })
        assertEquals(listOf(2L to 10_000L), net.incomes.map { it.id to it.amount })
    }

    @Test
    fun `a refund of an expense that isn't there stays as it is`() {
        val refunds = listOf(refund(1, 150, of = 9))

        val net = netOfRefunds(listOf(expense(1, 500)), refunds)

        assertEquals(listOf(50_000L), net.expenses.map { it.amount })
        assertEquals(refunds, net.incomes)
    }
}

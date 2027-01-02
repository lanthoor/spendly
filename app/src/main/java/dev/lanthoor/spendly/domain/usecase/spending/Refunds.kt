package dev.lanthoor.spendly.domain.usecase.spending

import dev.lanthoor.spendly.domain.model.Expense
import dev.lanthoor.spendly.domain.model.Income

/** What counts as spent and as received once linked refunds are taken off their expenses. */
data class NetOfRefunds(val expenses: List<Expense>, val incomes: List<Income>)

/**
 * Takes each linked refund off its expense, so it counts in the expense's category and month and
 * not as income. Anything refunded beyond what was spent stays income, which leaves the balance as
 * it was. A refund whose expense isn't in [expenses] is left as it is.
 *
 * Only totals are worked out from the result. Lists show the transactions as they were saved.
 */
fun netOfRefunds(expenses: List<Expense>, incomes: List<Income>): NetOfRefunds {
    val refunded = incomes.mapNotNullTo(mutableSetOf()) { it.linkedExpenseId }
    val left = expenses.filter { it.id in refunded }.associateTo(mutableMapOf()) { it.id to it.amount }
    val received = incomes.mapNotNull { income ->
        val expenseId = income.linkedExpenseId
        val unpaid = left[expenseId]
        if (expenseId == null || unpaid == null) return@mapNotNull income
        val taken = minOf(unpaid, income.amount)
        left[expenseId] = unpaid - taken
        if (taken == income.amount) null else income.copy(amount = income.amount - taken)
    }
    val spent = expenses.map { expense -> left[expense.id]?.let { expense.copy(amount = it) } ?: expense }
    return NetOfRefunds(spent, received)
}

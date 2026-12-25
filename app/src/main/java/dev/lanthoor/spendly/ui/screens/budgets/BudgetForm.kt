package dev.lanthoor.spendly.ui.screens.budgets

import androidx.lifecycle.SavedStateHandle
import dev.lanthoor.spendly.core.ui.format.amountInputText
import dev.lanthoor.spendly.core.ui.format.isSameAmount
import dev.lanthoor.spendly.core.ui.format.parseAmountInput
import dev.lanthoor.spendly.domain.model.Budget
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.ui.components.SavedSheet
import dev.lanthoor.spendly.ui.components.keep
import dev.lanthoor.spendly.ui.components.kept
import java.time.YearMonth

/** A budget being added, or [original] being changed. Without a category it covers all spending. */
data class BudgetForm(
    val original: Budget? = null,
    val amount: String = original?.let { amountInputText(it.amount) }.orEmpty(),
    val categoryId: Long? = original?.categoryId,
    /** What the sheet opened with, which for a new budget is the first category still free. */
    val startCategoryId: Long? = categoryId,
    val isBusy: Boolean = false
) {
    val amountInPaise: Long? get() = parseAmountInput(amount)
    val canSave: Boolean get() = amountInPaise != null && !isBusy

    /** True when closing now would lose something. Not while saving, which carries on either way. */
    val isChanged: Boolean
        get() = !isBusy &&
            (categoryId != startCategoryId || !isSameAmount(amount, BudgetForm(original).amount))

    /** Keeps the open sheet in [state]: which budget, and the fields that were changed. */
    fun keepIn(state: SavedStateHandle) {
        val start = BudgetForm(original)
        state[KEY_OPEN] = true
        state[KEY_ID] = original?.id
        state.keep(KEY_AMOUNT, amount, start.amount)
        state.keep(KEY_CATEGORY, categoryId, start.categoryId)
        state.keep(KEY_START_CATEGORY, startCategoryId, start.categoryId)
    }

    /** This form with the fields kept in [state] put back. */
    fun withKept(state: SavedStateHandle) = copy(
        amount = state.kept(KEY_AMOUNT, amount),
        categoryId = state.kept(KEY_CATEGORY, categoryId),
        startCategoryId = state.kept(KEY_START_CATEGORY, startCategoryId)
    )

    /**
     * The budget to save, or null without a valid amount. It counts from [month] on, until a later one
     * replaces it. Alerts already sent stay sent, unless something changed.
     */
    fun toBudget(month: YearMonth): Budget? {
        val changed = Budget(
            id = original?.id ?: 0,
            categoryId = categoryId,
            amount = amountInPaise ?: return null,
            month = month.monthValue,
            year = month.year
        )
        val isSame = original != null && changed.copy(
            notification75Sent = original.notification75Sent,
            notification100Sent = original.notification100Sent
        ) == original
        return if (isSame) original else changed
    }
}

private const val KEY_AMOUNT = "budget.amount"
private const val KEY_CATEGORY = "budget.category"
private const val KEY_START_CATEGORY = "budget.startCategory"
private const val KEY_OPEN = "budget.open"
private const val KEY_ID = "budget.id"
internal val BUDGET_SHEET = SavedSheet(KEY_OPEN, KEY_ID, listOf(KEY_AMOUNT, KEY_CATEGORY, KEY_START_CATEGORY))

/** What a budget can cover: all spending, as null, and every category that has no budget of its own yet. */
internal fun budgetChoices(categories: List<Category>, budgets: List<Budget>, original: Budget?): List<Category?> {
    val taken = budgets.filter { it.id != original?.id }.map { it.categoryId }.toSet()
    return (listOf<Category?>(null) + categories).filter { it?.id !in taken }
}

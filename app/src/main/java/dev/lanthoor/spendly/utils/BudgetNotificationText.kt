package dev.lanthoor.spendly.utils

import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.ui.format.formatRupees
import dev.lanthoor.spendly.domain.model.Budget

/** "Food budget: 80% used". */
internal fun budgetNotificationTitle(
    budget: Budget,
    categoryName: String?,
    spent: Long,
    getString: (id: Int, args: Array<Any>) -> String
): String {
    val percent = budget.calculateProgress(spent).toInt()
    if (budget.isOverallBudget()) return getString(R.string.notification_overall_budget_title, arrayOf(percent))
    val name = categoryName ?: getString(R.string.label_unknown_category, emptyArray())
    return getString(R.string.notification_budget_alert_title, arrayOf(name, percent))
}

/** Says how much is left of the budget, or how far over it the spending is. */
internal fun budgetNotificationText(
    limit: Long,
    spent: Long,
    getString: (id: Int, args: Array<Any>) -> String
): String {
    val left = limit - spent
    return when {
        left > 0 -> getString(R.string.notification_budget_left, arrayOf(formatRupees(left), formatRupees(limit)))
        left == 0L -> getString(R.string.notification_budget_reached, arrayOf(formatRupees(limit)))
        else -> getString(R.string.notification_budget_over, arrayOf(formatRupees(-left), formatRupees(limit)))
    }
}

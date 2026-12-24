package dev.lanthoor.spendly.ui.components

private const val LOW_FROM = 75f
private const val NEARLY_USED_FROM = 90f
private const val ALL = 100f

/** How much of a budget is left, which decides its colour. */
internal enum class BudgetLevel { PLENTY, GETTING_LOW, NEARLY_USED, OVERSPENT }

internal fun budgetLevel(percentUsed: Float): BudgetLevel = when {
    percentUsed > ALL -> BudgetLevel.OVERSPENT
    percentUsed >= NEARLY_USED_FROM -> BudgetLevel.NEARLY_USED
    percentUsed >= LOW_FROM -> BudgetLevel.GETTING_LOW
    else -> BudgetLevel.PLENTY
}

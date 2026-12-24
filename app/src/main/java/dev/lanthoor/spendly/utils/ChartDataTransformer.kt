package dev.lanthoor.spendly.utils

import androidx.compose.ui.graphics.Color
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.domain.model.Expense
import dev.lanthoor.spendly.domain.model.PieChartEntry
import dev.lanthoor.spendly.ui.theme.adjustForTheme

/**
 * Utility object for transforming domain data into chart-friendly formats.
 * Handles data aggregation, percentage calculations, and date formatting for various chart types.
 */
object ChartDataTransformer {

    /**
     * Transform expenses grouped by category into pie chart data.
     * Calculates percentages and applies theme-aware colors.
     *
     * @param expenses List of expenses to aggregate
     * @param categories All available categories for lookup
     * @return List of pie chart entries sorted by amount (descending)
     */
    fun expensesToPieChartData(
        expenses: List<Expense>,
        categories: List<Category>,
        isDark: Boolean
    ): List<PieChartEntry> {
        if (expenses.isEmpty()) return emptyList()

        // Group expenses by category and calculate totals
        val categoryMap = categories.associateBy { it.id }
        val grouped = expenses
            .filter { it.categoryId != null } // Filter out expenses without category
            .groupBy { it.categoryId!! } // Safe to use !! after filter
        val totalAmount = expenses.sumOf { it.amount }

        return grouped.mapNotNull { (categoryId, expenseList) ->
            val category = categoryMap[categoryId] ?: return@mapNotNull null
            val amount = expenseList.sumOf { it.amount }
            val percentage = (amount.toFloat() / totalAmount.toFloat()) * 100f

            PieChartEntry(
                categoryId = categoryId,
                categoryName = category.name,
                categoryIcon = category.icon,
                amount = amount,
                percentage = percentage,
                color = Color(category.color).adjustForTheme(isDark),
                transactionCount = expenseList.size
            )
        }.sortedByDescending { it.amount }
    }
}

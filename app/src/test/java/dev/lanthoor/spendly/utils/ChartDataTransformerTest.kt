package dev.lanthoor.spendly.utils

import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.testing.expense
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt

class ChartDataTransformerTest {
    private val categories = Category.PREDEFINED

    @Test
    fun `expenses are added up by category, largest first`() {
        val slices = ChartDataTransformer.expensesToPieChartData(
            listOf(expense(1, 10), expense(2, 60, categoryId = 2), expense(3, 30)), categories, isDark = false
        )
        assertEquals(listOf("Travel", "Food"), slices.map { it.categoryName })
        assertEquals(listOf(6_000L, 4_000L), slices.map { it.amount })
        assertEquals(listOf(60, 40), slices.map { it.percentage.roundToInt() })
        assertEquals(listOf(1, 2), slices.map { it.transactionCount })
    }

    @Test
    fun `expenses without a known category get no slice`() {
        val unknown = listOf(expense(1, 10, categoryId = 999), expense(2, 10).copy(categoryId = null))
        assertTrue(ChartDataTransformer.expensesToPieChartData(unknown, categories, isDark = true).isEmpty())
        assertTrue(ChartDataTransformer.expensesToPieChartData(emptyList(), categories, isDark = true).isEmpty())
    }
}

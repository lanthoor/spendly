package dev.lanthoor.spendly.domain.model

import dev.lanthoor.spendly.core.model.finance.TransactionType.EXPENSE
import dev.lanthoor.spendly.core.model.finance.TransactionType.INCOME
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class CategoryOrderTest {
    private val pets = Category(200, "Pets", "category", 0, isCustom = true, sortOrder = 21)
    private val hobby = Category(201, "Hobby", "category", 0, isCustom = true, sortOrder = 20)
    private val all = Category.PREDEFINED + pets + hobby

    private fun List<Category>.names() = map { it.name }

    @Test
    fun `spent shows its categories, then the user's own, then Others`() {
        assertEquals(
            listOf(
                "Food", "Groceries", "Travel", "Shopping", "Utilities", "Rent", "Healthcare", "Services",
                "Media", "Gifts", "Education", "Investments", "Hobby", "Pets", "Others"
            ),
            Category.usualFor(EXPENSE, all).names()
        )
    }

    @Test
    fun `received shows its categories, then the user's own, then Others`() {
        assertEquals(
            listOf(
                "Salary", "Freelance", "Business", "Interest", "Refund", "Bonus", "Gifts", "Investments",
                "Hobby", "Pets", "Others"
            ),
            Category.usualFor(INCOME, all).names()
        )
    }

    @Test
    fun `a chosen category of the other type stays, before Others`() {
        assertEquals(listOf("Pets", "Salary", "Others"), Category.usualFor(EXPENSE, all, selectedId = 101).names().takeLast(3))
        assertFalse("Salary" in Category.usualFor(EXPENSE, all, selectedId = 1).names())
    }

    @Test
    fun `the full list has every category once, with Others last`() {
        listOf(EXPENSE, INCOME).forEach { type ->
            val full = Category.allFor(type, all)
            assertEquals(all.toSet(), full.toSet())
            assertEquals(all.size, full.size)
            assertEquals(Category.OTHERS_CATEGORY_ID, full.last().id)
            assertEquals(Category.usualFor(type, all).dropLast(1), full.take(Category.usualFor(type, all).size - 1))
        }
    }
}

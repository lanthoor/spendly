package dev.lanthoor.spendly.domain.model

import dev.lanthoor.spendly.core.model.finance.TransactionType

/**
 * Domain model representing a category used for both income and expense transactions.
 * Type distinction is made at the transaction level, not the category level.
 */
data class Category(
    val id: Long = 0,
    val name: String,
    val icon: String, // Material Icon name (e.g., "restaurant")
    val color: Int, // Android Color Int
    val isCustom: Boolean,
    val sortOrder: Int
) {
    companion object {
        /**
         * Predefined categories (19 total).
         * These categories are seeded on first app launch and can be used
         * for both income and expense transactions.
         */
        val PREDEFINED = listOf(
            // Common expense categories
            Category(1, "Food", "restaurant", 0xFFFF6B6B.toInt(), false, 1),
            Category(2, "Travel", "flight", 0xFF4ECDC4.toInt(), false, 2),
            Category(3, "Rent", "home", 0xFF95E1D3.toInt(), false, 3),
            Category(4, "Utilities", "lightbulb", 0xFFFECA57.toInt(), false, 4),
            Category(5, "Services", "build", 0xFF48DBFB.toInt(), false, 5),
            Category(6, "Shopping", "shopping_cart", 0xFFFF9FF3.toInt(), false, 6),
            Category(7, "Media", "movie", 0xFF54A0FF.toInt(), false, 7),
            Category(8, "Healthcare", "local_hospital", 0xFFEE5A6F.toInt(), false, 8),
            Category(9, "Gifts", "card_giftcard", 0xFFC44569.toInt(), false, 9),
            Category(10, "Education", "school", 0xFF00D2D3.toInt(), false, 10),
            Category(11, "Investments", "trending_up", 0xFF1DD1A1.toInt(), false, 11),
            Category(12, "Groceries", "local_grocery_store", 0xFF10AC84.toInt(), false, 12),

            // Common income categories
            Category(101, "Salary", "briefcase", 0xFF2E7D32.toInt(), false, 13),
            Category(102, "Freelance", "laptop", 0xFF00897B.toInt(), false, 14),
            Category(103, "Business", "storefront", 0xFF1976D2.toInt(), false, 15),
            Category(106, "Interest", "bank", 0xFFE65100.toInt(), false, 16),
            Category(108, "Refund", "receipt", 0xFF00ACC1.toInt(), false, 17),
            Category(109, "Bonus", "gift", 0xFFF57C00.toInt(), false, 18),

            // Universal category
            Category(13, "Others", "category", 0xFF9E9E9E.toInt(), false, 19)
        )

        /**
         * Default category ID for transactions without a specific category.
         */
        const val OTHERS_CATEGORY_ID = 13L
        const val SALARY_CATEGORY_ID = 101L

        /** Where a new expense or income starts, until another category is picked. */
        fun defaultIdFor(type: TransactionType): Long =
            if (type == TransactionType.EXPENSE) OTHERS_CATEGORY_ID else SALARY_CATEGORY_ID

        private val usualIds = mapOf(
            // Food, Groceries, Travel, Shopping, Utilities, Rent, Healthcare, Services, Media, Gifts, ...
            TransactionType.EXPENSE to listOf(1L, 12L, 2L, 6L, 4L, 3L, 8L, 5L, 7L, 9L, 10L, 11L),
            // Salary, Freelance, Business, Interest, Refund, Bonus, Gifts, Investments
            TransactionType.INCOME to listOf(SALARY_CATEGORY_ID, 102L, 103L, 106L, 108L, 109L, 9L, 11L)
        )

        /**
         * The categories that suit [type], then the user's own, with Others last. A [selectedId] that
         * belongs to the other type is kept too, so a choice made earlier stays visible.
         */
        fun usualFor(type: TransactionType, categories: List<Category>, selectedId: Long? = null): List<Category> {
            val usual = usualIds.getValue(type)
            return allFor(type, categories).filter {
                it.id in usual || it.isCustom || it.id == OTHERS_CATEGORY_ID || it.id == selectedId
            }
        }

        /** Every category: those that suit [type], the user's own, the rest, and Others last. */
        fun allFor(type: TransactionType, categories: List<Category>): List<Category> {
            val usual = usualIds.getValue(type)
            return categories.sortedWith(
                compareBy(
                    { it.id == OTHERS_CATEGORY_ID },
                    { usual.indexOf(it.id).takeIf { index -> index >= 0 } ?: usual.size },
                    { !it.isCustom },
                    { it.sortOrder }
                )
            )
        }
    }
}

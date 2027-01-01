package dev.lanthoor.spendly.ui.viewmodel

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import dev.lanthoor.spendly.data.local.SpendlyDatabase
import dev.lanthoor.spendly.data.repository.CategoryRepositoryImpl
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.utils.createTestDatabase
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Duration.Companion.seconds

/**
 * Instrumented tests for the seeded categories that new transactions start with.
 *
 * Pattern: methodName_inputCondition_expectedResult
 */
@RunWith(AndroidJUnit4::class)
class DefaultCategoryTest {

    private lateinit var database: SpendlyDatabase
    private lateinit var categoryRepository: CategoryRepositoryImpl

    @Before
    fun setUp() {
        database = createTestDatabase()

        categoryRepository = CategoryRepositoryImpl(database.categoryDao(), database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    /**
     * Test that expense "Others" category exists and has correct properties.
     */
    @Test
    fun expenseOthersCategory_afterSeeding_hasCorrectProperties() = runTest(timeout = 10.seconds) {
        // Arrange & Act
        categoryRepository.seedPredefinedCategories()

        // Wait for seeding
        delay(100)

        // Assert
        categoryRepository.getAllCategories().test {
            val categories = awaitItem()

            val othersCategory = categories.find { it.id == Category.OTHERS_CATEGORY_ID }

            assertNotNull("Others category should exist", othersCategory)
            assertEquals("Category name should be 'Others'", "Others", othersCategory?.name)
            assertEquals("Category ID should be 13", 13L, othersCategory?.id)

            cancelAndIgnoreRemainingEvents()
        }
    }

    /**
     * Test that income "Salary" category exists and has correct properties.
     */
    @Test
    fun incomeSalaryCategory_afterSeeding_hasCorrectProperties() = runTest(timeout = 10.seconds) {
        // Arrange & Act
        categoryRepository.seedPredefinedCategories()

        // Wait for seeding
        delay(100)

        // Assert
        categoryRepository.getAllCategories().test {
            val categories = awaitItem()

            val salaryCategory = categories.find { it.id == 101L }

            assertNotNull("Salary category should exist", salaryCategory)
            assertEquals("Category name should be 'Salary'", "Salary", salaryCategory?.name)
            assertEquals("Category ID should be 101", 101L, salaryCategory?.id)

            cancelAndIgnoreRemainingEvents()
        }
    }
}

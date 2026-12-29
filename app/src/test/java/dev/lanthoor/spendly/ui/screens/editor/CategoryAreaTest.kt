package dev.lanthoor.spendly.ui.screens.editor

import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import dev.lanthoor.spendly.core.model.finance.TransactionType
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.ui.screens.editor.components.CategoryLayout
import dev.lanthoor.spendly.ui.screens.editor.components.CategoryTiles
import dev.lanthoor.spendly.ui.theme.SpendlyTheme
import org.junit.Assert.assertEquals
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CategoryAreaTest {
    @get:Rule
    val compose = createComposeRule()

    private var selectedId by mutableStateOf(1L)

    private fun show(height: Int) = compose.setContent {
        SpendlyTheme {
            CategoryLayout(
                modifier = Modifier.height(height.dp),
                top = { Text("Amount") },
                categories = {
                    CategoryTiles(
                        type = TransactionType.EXPENSE,
                        categories = Category.usualFor(TransactionType.EXPENSE, Category.PREDEFINED, selectedId),
                        selectedId = selectedId,
                        onPick = { selectedId = it.id }
                    )
                },
                bottom = { Text("Note") }
            )
        }
    }

    @Test
    fun othersPicksTheOthersCategoryWhileTheRestStaysInPlace() {
        show(height = 300)
        compose.onNodeWithText("Food").assertIsSelected()
        compose.onNodeWithText("Others").performScrollTo().performClick()
        assertEquals(Category.OTHERS_CATEGORY_ID, selectedId)
        compose.onNodeWithText("Others").assertIsSelected()
        compose.onNodeWithText("Amount").assertIsDisplayed()
        compose.onNodeWithText("Note").assertIsDisplayed()
    }

    @Test
    fun everythingCanBeReachedWhenThereIsLittleRoom() {
        show(height = 100)
        compose.onNodeWithText("Note").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Food").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Groceries").performClick().assertIsSelected()
        compose.onNodeWithText("Food").assertIsNotSelected()
    }
}

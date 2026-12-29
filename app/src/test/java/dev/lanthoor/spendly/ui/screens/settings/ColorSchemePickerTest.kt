package dev.lanthoor.spendly.ui.screens.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.lanthoor.spendly.core.model.preferences.AppColorScheme
import dev.lanthoor.spendly.ui.screens.settings.components.ColorSchemePicker
import dev.lanthoor.spendly.ui.theme.SpendlyTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ColorSchemePickerTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun everySchemeCanBePicked() {
        var scheme by mutableStateOf(AppColorScheme.DEFAULT)
        compose.setContent { SpendlyTheme(scheme = scheme) { ColorSchemePicker(scheme) { scheme = it } } }

        compose.onNodeWithContentDescription("Indigo and coral").assertIsSelected()
        listOf("Teal and gold", "Plum and apricot", "Charcoal and lime", "Indigo and coral").forEach { name ->
            compose.onNodeWithContentDescription(name)
                .assertHeightIsAtLeast(48.dp)
                .assertWidthIsAtLeast(48.dp)
                .assertIsNotSelected()
                .performClick()
                .assertIsSelected()
            compose.onNodeWithText(name).assertIsDisplayed()
        }
        assertEquals(AppColorScheme.INDIGO, scheme)
    }
}

package dev.lanthoor.spendly.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import dev.lanthoor.spendly.core.model.finance.AccountType
import dev.lanthoor.spendly.core.model.preferences.AppColorScheme
import dev.lanthoor.spendly.core.model.preferences.AppTheme
import dev.lanthoor.spendly.domain.model.Account
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.testing.ScreenTest
import dev.lanthoor.spendly.ui.screens.categories.CATEGORY_COLORS
import dev.lanthoor.spendly.ui.theme.SpendlyTheme
import dev.lanthoor.spendly.ui.theme.contrastRatio
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The icons of one's own categories and accounts can be made out on their tiles, as drawn. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w800dp-h1280dp-mdpi")
class IconTileContrastTest : ScreenTest() {
    @Test
    fun iconsStandOutOnTheirTilesInEveryLightScheme() = check(AppTheme.LIGHT)

    @Test
    fun iconsStandOutOnTheirTilesInEveryDarkScheme() = check(AppTheme.DARK)

    private fun check(theme: AppTheme) {
        show(theme = theme) {
            Column {
                AppColorScheme.entries.forEach { scheme ->
                    SpendlyTheme(theme, scheme) {
                        CATEGORY_COLORS.forEachIndexed { index, color ->
                            Row {
                                CategoryTile(
                                    Category(200, "Pets", "pets", color, isCustom = true, sortOrder = 20),
                                    Modifier.testTag("category $scheme $index"),
                                    size = 48.dp
                                )
                                AccountTile(
                                    Account(9, "Card", AccountType.CARD, "creditcard", color, true, 1, 0, 0),
                                    Modifier.testTag("account $scheme $index"),
                                    size = 48.dp
                                )
                            }
                        }
                    }
                }
            }
        }

        val faint = AppColorScheme.entries.flatMap { scheme ->
            CATEGORY_COLORS.indices.flatMap { index ->
                listOf("category $scheme $index", "account $scheme $index")
            }
        }.map { it to contrastOfIcon(it) }.filter { it.second < 3f }

        assertTrue("Below 3:1: $faint", faint.isEmpty())
    }

    /** The best contrast of any pixel against the tile's own colour, which covers most of it. */
    private fun contrastOfIcon(tag: String): Float {
        val pixels = compose.onNodeWithTag(tag).captureToImage().toPixelMap()
        val colors: List<Color> = (0 until pixels.width).flatMap { x -> (0 until pixels.height).map { y -> pixels[x, y] } }
        val tile = colors.groupingBy { it }.eachCount().maxBy { it.value }.key
        // The corners outside the rounded square show the screen behind, so look at the middle
        val inside = (pixels.width / 4 until pixels.width * 3 / 4).flatMap { x ->
            (pixels.height / 4 until pixels.height * 3 / 4).map { y -> pixels[x, y] }
        }
        return inside.maxOf { contrastRatio(it, tile) }
    }
}

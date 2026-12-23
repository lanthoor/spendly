package dev.lanthoor.spendly.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * Extension to detect if a ColorScheme uses dark theme.
 * Based on surface luminance - dark themes have low surface luminance.
 */
val ColorScheme.isDark: Boolean
    get() = this.surface.luminance() < 0.5f

/**
 * Adjusts a color's luminance to ensure adequate contrast on the current theme.
 * Darkens light colors for light theme, lightens dark colors for dark theme.
 *
 * This is primarily used for category icon colors that are stored in the database
 * and need runtime adjustment for WCAG AA compliance.
 *
 * @param isDark Whether the current theme is dark
 * @return Adjusted color with better contrast for the current theme
 */
fun Color.adjustForTheme(isDark: Boolean): Color {
    val luminance = this.luminance()
    return when {
        // If color is too light for light theme (luminance > 0.7), darken it
        !isDark && luminance > 0.7f -> this.copy(
            red = this.red * 0.6f,
            green = this.green * 0.6f,
            blue = this.blue * 0.6f
        )
        // If color is too dark for dark theme (luminance < 0.3), lighten it
        isDark && luminance < 0.3f -> this.copy(
            red = minOf(this.red * 1.5f, 1f),
            green = minOf(this.green * 1.5f, 1f),
            blue = minOf(this.blue * 1.5f, 1f)
        )
        // Color has adequate contrast, return as-is
        else -> this
    }
}

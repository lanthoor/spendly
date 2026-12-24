package dev.lanthoor.spendly.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import dev.lanthoor.spendly.core.model.preferences.AppColorScheme
import dev.lanthoor.spendly.core.model.preferences.AppTheme

/** True when [theme] shows dark colours right now. */
@Composable
fun isDarkTheme(theme: AppTheme): Boolean = when (theme) {
    AppTheme.LIGHT -> false
    AppTheme.DARK -> true
    AppTheme.SYSTEM -> isSystemInDarkTheme()
}

/** The app's look in the chosen [scheme]. Wallpaper colours are never used. */
@Composable
fun SpendlyTheme(
    theme: AppTheme = AppTheme.SYSTEM,
    scheme: AppColorScheme = AppColorScheme.DEFAULT,
    content: @Composable () -> Unit
) {
    val colors = scheme.colors(isDarkTheme(theme))
    CompositionLocalProvider(
        LocalSpendlyColors provides colors.spendly,
        LocalContentColor provides colors.material.onBackground
    ) {
        MaterialTheme(
            colorScheme = colors.material,
            typography = Typography,
            content = content
        )
    }
}

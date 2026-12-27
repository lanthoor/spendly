package dev.lanthoor.spendly.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import dev.lanthoor.spendly.core.model.preferences.AppColorScheme

/** Colours the design needs beyond the Material colour scheme. */
@Immutable
data class SpendlyColors(
    val hero: Color,
    val onHero: Color,
    val heroSecondary: Color,
    val heroTertiary: Color,
    val track: Color,
    val segmentTrack: Color,
    val segmentTrackInSheet: Color,
    val segmentSelected: Color,
    val positive: Color,
    val warning: Color,
    val over: Color,
    val heroPositive: Color,
    val heroWarning: Color,
    val heroOver: Color,
    val heroError: Color,
    val toast: Color,
    val onToast: Color,
    val toastAction: Color,
    val notice: Color,
    val noticeTitle: Color,
    val noticeBody: Color,
    val noticeButton: Color,
    val noticeOutline: Color,
    val dangerTile: Color,
    val successTile: Color,
    val previousLine: Color,
    val budgetLine: Color,
    val budgetLabel: Color,
    val inactiveDot: Color,
    val scrim: Color
)

internal val LocalSpendlyColors = staticCompositionLocalOf {
    AppColorScheme.DEFAULT.colors(isDark = false).spendly
}

/** The design's extra colours for the current theme. */
val MaterialTheme.spendlyColors: SpendlyColors
    @Composable
    @ReadOnlyComposable
    get() = LocalSpendlyColors.current

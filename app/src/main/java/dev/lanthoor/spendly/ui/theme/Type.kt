package dev.lanthoor.spendly.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import dev.lanthoor.spendly.R

/**
 * Inter, from one variable font file. Letters it doesn't have, such as Hindi and Malayalam, come from
 * the phone's own fonts. Its licence is in assets/licenses.
 */
@OptIn(ExperimentalTextApi::class)
val SpendlyFontFamily: FontFamily = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map { weight ->
        Font(
            resId = R.font.inter_variable,
            weight = weight,
            variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight))
        )
    }
)

/** Digits of equal width, so amounts line up in lists and don't jump while they change. */
private const val TABULAR_FIGURES = "tnum"

private fun style(size: TextUnit, line: TextUnit, weight: FontWeight, spacing: TextUnit = 0.sp) =
    TextStyle(
        fontFamily = SpendlyFontFamily,
        fontWeight = weight,
        fontSize = size,
        lineHeight = line,
        letterSpacing = spacing,
        fontFeatureSettings = TABULAR_FIGURES
    )

val Typography = Typography(
    displayLarge = style(56.sp, 68.sp, FontWeight.Bold, (-1.5).sp),
    displayMedium = style(40.sp, 48.sp, FontWeight.Bold, (-1).sp),
    displaySmall = style(36.sp, 42.sp, FontWeight.Bold, (-1).sp),
    headlineLarge = style(30.sp, 37.sp, FontWeight.Bold),
    headlineMedium = style(24.sp, 30.sp, FontWeight.Bold),
    headlineSmall = style(23.sp, 30.sp, FontWeight.Bold, (-0.3).sp),
    titleLarge = style(20.sp, 26.sp, FontWeight.SemiBold),
    titleMedium = style(16.sp, 22.sp, FontWeight.SemiBold),
    titleSmall = style(14.sp, 19.sp, FontWeight.SemiBold),
    bodyLarge = style(15.sp, 21.sp, FontWeight.Medium),
    bodyMedium = style(14.sp, 21.sp, FontWeight.Normal),
    bodySmall = style(12.5.sp, 17.sp, FontWeight.Normal),
    labelLarge = style(15.sp, 20.sp, FontWeight.SemiBold),
    labelMedium = style(13.sp, 17.sp, FontWeight.SemiBold),
    labelSmall = style(12.sp, 16.sp, FontWeight.Normal)
)

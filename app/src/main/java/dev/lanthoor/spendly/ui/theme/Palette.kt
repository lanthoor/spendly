package dev.lanthoor.spendly.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import dev.lanthoor.spendly.core.model.preferences.AppColorScheme
import kotlin.math.round

private const val CHANNEL_MASK = 0xFF
private const val RED_SHIFT = 16
private const val GREEN_SHIFT = 8

// The pale tints that show on dark surfaces: the dark theme, and the hero card of either theme
private val LightPositive = Color(0xFF84D29F)
private val LightWarning = Color(0xFFE6BE58)
private val LightOver = Color(0xFFF3A07A)
private val LightError = Color(0xFFFFB0A3)

// Redder than on the hero cards, which are too light for it, so it stands apart from the orange of "nearly used"
private val DarkThemeError = Color(0xFFFF6B6B)

/** The colours one theme (light or dark) of a scheme is built from. */
internal data class Tones(
    val background: Color,
    val surface: Color,
    val text: Color,
    val mutedText: Color,
    val primary: Color,
    val hero: Color,
    /** The line for the month before in a chart. */
    val previousLine: Color = text.mix(surface, 0.48),
    /** The dots of the cards that are not showing. */
    val inactiveDot: Color = text.mix(background, 0.45)
)

/** A colour scheme: its two brand colours, and the tones that go with them. All else is mixed from these. */
internal data class Palette(
    val brand: Color,
    val accent: Color,
    val onAccent: Color,
    val light: Tones,
    val dark: Tones
)

private fun palette(
    brand: Long,
    accent: Long,
    onAccent: Long,
    light: List<Long>,
    dark: List<Long>,
    darkHero: Long = brand
): Palette {
    val (lightBackground, lightText, lightMuted) = light.map(::Color)
    val (darkBackground, darkSurface, darkText, darkMuted, darkPrimary) = dark.map(::Color)
    return Palette(
        brand = Color(brand),
        accent = Color(accent),
        onAccent = Color(onAccent),
        light = Tones(lightBackground, Color.White, lightText, lightMuted, Color(brand), Color(brand)),
        dark = Tones(darkBackground, darkSurface, darkText, darkMuted, darkPrimary, Color(darkHero))
    )
}

internal val AppColorScheme.palette: Palette
    get() = when (this) {
        AppColorScheme.INDIGO -> Indigo
        AppColorScheme.TEAL -> Teal
        AppColorScheme.PLUM -> Plum
        AppColorScheme.LIME -> Lime
    }

// Light: background, text, muted text. Dark: background, surface, text, muted text, primary.
private val Indigo = palette(
    brand = 0xFF2E3A87,
    accent = 0xFFFF9A6B,
    onAccent = 0xFF3A1505,
    light = listOf(0xFFF2F3FB, 0xFF1B2145, 0xFF565C7E),
    dark = listOf(0xFF0F1122, 0xFF1B1F38, 0xFFE9EBFA, 0xFFA5AACB, 0xFFAAB6FF)
).run {
    copy(
        light = light.copy(previousLine = Color(0xFF898CA0), inactiveDot = Color(0xFF7D81A0)),
        dark = dark.copy(previousLine = Color(0xFF7A7D92), inactiveDot = Color(0xFF878AA0))
    )
}
private val Teal = palette(
    brand = 0xFF0E5750,
    accent = 0xFFE5AE3F,
    onAccent = 0xFF2B1F03,
    light = listOf(0xFFF0F6F3, 0xFF10302D, 0xFF4D6662),
    dark = listOf(0xFF0B1A18, 0xFF162B28, 0xFFE6F2EE, 0xFF9DB7B0, 0xFF8FD3C0)
)
private val Plum = palette(
    brand = 0xFF5E2750,
    accent = 0xFFF2A65A,
    onAccent = 0xFF371A03,
    light = listOf(0xFFFAF3F6, 0xFF35172C, 0xFF745767),
    dark = listOf(0xFF1A0F17, 0xFF2C1B27, 0xFFF7E9F1, 0xFFC2A3B4, 0xFFF0A8D0)
)
private val Lime = palette(
    brand = 0xFF262B22,
    accent = 0xFFC5E63F,
    onAccent = 0xFF1E2607,
    light = listOf(0xFFF4F5EF, 0xFF1E221B, 0xFF5A6154),
    dark = listOf(0xFF0F110D, 0xFF1D211A, 0xFFEEF1E6, 0xFFA9B19D, 0xFFC5E63F),
    // A little lighter than the brand colour, so the card stands out from the dark page
    darkHero = 0xFF33382F
)

/** [this] moved towards [other] by [amount], in steps of whole 8-bit colour values. */
internal fun Color.mix(other: Color, amount: Double): Color {
    val from = toArgb()
    val to = other.toArgb()
    fun channel(shift: Int): Int {
        val start = (from shr shift) and CHANNEL_MASK
        val end = (to shr shift) and CHANNEL_MASK
        return round(start + (end - start) * amount).toInt()
    }
    return Color(channel(RED_SHIFT), channel(GREEN_SHIFT), channel(0))
}

/** Everything a theme needs, ready to use. */
internal class ThemeColors(val material: ColorScheme, val spendly: SpendlyColors)

private val themeColors = AppColorScheme.entries.associateWith { scheme ->
    lazy { scheme.palette.lightColors() } to lazy { scheme.palette.darkColors() }
}

internal fun AppColorScheme.colors(isDark: Boolean): ThemeColors {
    val (light, dark) = themeColors.getValue(this)
    return if (isDark) dark.value else light.value
}

private fun Palette.lightColors(): ThemeColors {
    val tones = light
    val container = tones.primary.mix(tones.surface, 0.86)
    val track = tones.text.mix(tones.surface, 0.89)
    val segments = tones.text.mix(tones.background, 0.9)
    val error = Color(0xFFB3261E)
    val dangerTile = Color(0xFFFBE6E0)
    val material = lightColorScheme(
        primary = tones.primary,
        onPrimary = Color.White,
        primaryContainer = container,
        onPrimaryContainer = tones.text,
        inversePrimary = dark.primary,
        secondary = tones.primary,
        onSecondary = Color.White,
        secondaryContainer = container,
        onSecondaryContainer = tones.text,
        tertiary = accent,
        onTertiary = onAccent,
        tertiaryContainer = accent,
        onTertiaryContainer = onAccent,
        background = tones.background,
        onBackground = tones.text,
        surface = tones.surface,
        onSurface = tones.text,
        surfaceVariant = track,
        onSurfaceVariant = tones.mutedText,
        surfaceTint = Color.Transparent,
        surfaceBright = tones.surface,
        surfaceDim = segments,
        surfaceContainerLowest = tones.surface,
        surfaceContainerLow = tones.surface,
        surfaceContainer = tones.surface,
        surfaceContainerHigh = tones.surface,
        surfaceContainerHighest = tones.background,
        inverseSurface = tones.text,
        inverseOnSurface = Color.White,
        error = error,
        onError = Color.White,
        errorContainer = dangerTile,
        onErrorContainer = error,
        outline = tones.text.mix(tones.surface, 0.45),
        outlineVariant = tones.text.mix(tones.surface, 0.7)
    )
    val spendly = SpendlyColors(
        hero = tones.hero,
        onHero = Color.White,
        heroSecondary = tones.hero.mix(Color.White, 0.78),
        heroTertiary = tones.hero.mix(Color.White, 0.9),
        track = track,
        segmentTrack = segments,
        segmentTrackInSheet = segments,
        segmentSelected = tones.surface,
        positive = Color(0xFF1F6B3A),
        warning = Color(0xFF8A6208),
        over = Color(0xFFA8471F),
        heroPositive = LightPositive,
        heroWarning = LightWarning,
        heroOver = LightOver,
        heroError = LightError,
        toast = tones.text,
        onToast = Color.White,
        toastAction = dark.primary,
        notice = Color(0xFFFBF0D3),
        noticeTitle = Color(0xFF6B4C05),
        noticeBody = Color(0xFF5C4A1D),
        noticeButton = Color(0xFF4A3808),
        noticeOutline = Color(0xFF9C7F36),
        dangerTile = dangerTile,
        successTile = Color(0xFFDFF1E4),
        previousLine = tones.previousLine,
        budgetLine = Color(0xFFA9823A),
        budgetLabel = Color(0xFF7A5A14),
        inactiveDot = tones.inactiveDot,
        scrim = Color(0x800A0D20)
    )
    return ThemeColors(material, spendly)
}

private fun Palette.darkColors(): ThemeColors {
    val tones = dark
    val container = tones.primary.mix(tones.surface, 0.8)
    val track = tones.text.mix(tones.surface, 0.86)
    val error = DarkThemeError
    val dangerTile = Color(0xFFF3A08C).mix(tones.surface, 0.8)
    val material = darkColorScheme(
        primary = tones.primary,
        onPrimary = tones.background,
        primaryContainer = container,
        onPrimaryContainer = tones.text,
        inversePrimary = light.primary,
        secondary = tones.primary,
        onSecondary = tones.background,
        secondaryContainer = container,
        onSecondaryContainer = tones.text,
        tertiary = accent,
        onTertiary = onAccent,
        tertiaryContainer = accent,
        onTertiaryContainer = onAccent,
        background = tones.background,
        onBackground = tones.text,
        surface = tones.surface,
        onSurface = tones.text,
        surfaceVariant = track,
        onSurfaceVariant = tones.mutedText,
        surfaceTint = Color.Transparent,
        surfaceBright = track,
        surfaceDim = tones.background,
        surfaceContainerLowest = tones.background,
        surfaceContainerLow = tones.surface,
        surfaceContainer = tones.surface,
        surfaceContainerHigh = tones.surface,
        surfaceContainerHighest = tones.background,
        inverseSurface = tones.text,
        inverseOnSurface = tones.background,
        error = error,
        onError = tones.background,
        errorContainer = dangerTile,
        onErrorContainer = error,
        outline = tones.text.mix(tones.surface, 0.45),
        outlineVariant = tones.text.mix(tones.surface, 0.7)
    )
    val spendly = SpendlyColors(
        hero = tones.hero,
        onHero = Color.White,
        heroSecondary = tones.hero.mix(Color.White, 0.78),
        heroTertiary = tones.hero.mix(Color.White, 0.9),
        track = track,
        segmentTrack = tones.surface,
        segmentTrackInSheet = tones.background,
        segmentSelected = tones.text.mix(tones.surface, 0.72),
        positive = LightPositive,
        warning = LightWarning,
        over = LightOver,
        heroPositive = LightPositive,
        heroWarning = LightWarning,
        heroOver = LightOver,
        heroError = LightError,
        toast = tones.text,
        onToast = tones.background,
        toastAction = light.primary,
        notice = Color(0xFF37301A),
        noticeTitle = Color(0xFFEFCF7C),
        noticeBody = Color(0xFFDCCB9A),
        noticeButton = Color(0xFFF6E7BD),
        noticeOutline = Color(0xFFA98A3B),
        dangerTile = dangerTile,
        successTile = Color(0xFF84D29F).mix(tones.surface, 0.8),
        previousLine = tones.previousLine,
        budgetLine = Color(0xFFC9A24E),
        budgetLabel = Color(0xFFE3C376),
        inactiveDot = tones.inactiveDot,
        scrim = Color(0x99050713)
    )
    return ThemeColors(material, spendly)
}

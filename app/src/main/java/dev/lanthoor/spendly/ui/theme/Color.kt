package dev.lanthoor.spendly.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance

private const val DEFAULT_ICON_CONTRAST = 3f
private const val CONTRAST_STEP = 0.08f
private const val MAX_CONTRAST_STEPS = 12
private const val CONTRAST_OFFSET = 0.05f
private const val TILE_ALPHA_LIGHT = 0.14f
private const val TILE_ALPHA_DARK = 0.2f

/** WCAG contrast ratio between two opaque colours. */
fun contrastRatio(first: Color, second: Color): Float {
    val a = first.luminance() + CONTRAST_OFFSET
    val b = second.luminance() + CONTRAST_OFFSET
    return if (a > b) a / b else b / a
}

/**
 * Moves a stored colour towards black or white until it can be read on [background].
 * Keeps the hue recognisable, so colours people picked still look like their colour.
 */
fun Color.readableOn(background: Color, minimum: Float = DEFAULT_ICON_CONTRAST): Color {
    val target = if (background.luminance() < 0.5f) Color.White else Color.Black
    var result = this
    repeat(MAX_CONTRAST_STEPS) {
        if (contrastRatio(result, background) >= minimum) return result
        result = target.copy(alpha = CONTRAST_STEP).compositeOver(result)
    }
    return result
}

/** A pale (or, in dark mode, deep) version of a colour, used behind its icon. */
fun Color.tileOn(surface: Color): Color {
    val alpha = if (surface.luminance() < 0.5f) TILE_ALPHA_DARK else TILE_ALPHA_LIGHT
    return copy(alpha = alpha).compositeOver(surface)
}

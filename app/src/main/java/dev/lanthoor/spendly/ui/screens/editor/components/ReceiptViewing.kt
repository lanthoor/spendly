package dev.lanthoor.spendly.ui.screens.editor.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import kotlin.math.roundToInt

private const val MAX_ZOOM = 5f
private const val BUTTON_ZOOM = 2.5f
private const val MAX_PAGE_SIDE = 4096

/** How far a receipt is zoomed and moved. It never moves further than the zoom made it grow. */
class ZoomState {
    var scale by mutableFloatStateOf(1f)
        private set
    var x by mutableFloatStateOf(0f)
        private set
    var y by mutableFloatStateOf(0f)
        private set

    val isZoomed: Boolean get() = scale > 1f

    /**
     * Zooms by [factor] around a point, then moves by the pan. [fromCentreX] and [fromCentreY] are that
     * point, measured from the middle of an area of [width] by [height].
     */
    fun transform(
        factor: Float,
        panX: Float,
        panY: Float,
        fromCentreX: Float,
        fromCentreY: Float,
        width: Int,
        height: Int
    ) {
        val next = (scale * factor).coerceIn(1f, MAX_ZOOM)
        val grown = next / scale
        val maxX = width * (next - 1f) / 2f
        val maxY = height * (next - 1f) / 2f
        x = (x * grown + fromCentreX * (1f - grown) + panX).coerceIn(-maxX, maxX)
        y = (y * grown + fromCentreY * (1f - grown) + panY).coerceIn(-maxY, maxY)
        scale = next
    }

    /** Zooms in on the middle, or back out to the whole receipt. */
    fun toggle() {
        scale = if (isZoomed) 1f else BUTTON_ZOOM
        x = 0f
        y = 0f
    }
}

/**
 * The size in pixels to draw a PDF page at: [targetWidth] wide with the page's own shape, or smaller so
 * that a very long receipt still fits in memory.
 */
fun pdfPageSize(pageWidth: Int, pageHeight: Int, targetWidth: Int): Pair<Int, Int> {
    val wanted = targetWidth.toFloat() / pageWidth
    val scale = minOf(wanted, MAX_PAGE_SIDE.toFloat() / maxOf(pageWidth, pageHeight))
    return (pageWidth * scale).roundToInt().coerceAtLeast(1) to (pageHeight * scale).roundToInt().coerceAtLeast(1)
}

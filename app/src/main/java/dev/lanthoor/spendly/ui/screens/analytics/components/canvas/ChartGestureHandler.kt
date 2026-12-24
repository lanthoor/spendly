package dev.lanthoor.spendly.ui.screens.analytics.components.canvas

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Gesture handling utilities for custom charts.
 * Provides reusable modifiers for tap detection and selection handling.
 */
object ChartGestureHandler {

    /**
     * Creates a modifier that handles tap gestures for chart selection.
     * Calls the onTap callback with the tap offset and canvas size when a tap is detected.
     *
     * @param key Unique key for gesture detection (use data or selection state)
     * @param onTap Callback invoked with tap offset and canvas size when chart is tapped
     * @return Modifier with tap gesture handling
     */
    fun Modifier.chartTapGesture(
        key: Any,
        onTap: (tapOffset: Offset, canvasSize: Size) -> Unit
    ): Modifier {
        return this.pointerInput(key) {
            detectTapGestures { offset ->
                onTap(offset, Size(size.width.toFloat(), size.height.toFloat()))
            }
        }
    }
}

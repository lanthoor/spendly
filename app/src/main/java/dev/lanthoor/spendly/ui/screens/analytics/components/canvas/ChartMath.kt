package dev.lanthoor.spendly.ui.screens.analytics.components.canvas

import kotlin.math.atan2
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Mathematical utilities for custom chart rendering and hit testing.
 * All angles are in degrees, with 0° at 12 o'clock (top), rotating clockwise.
 */
object ChartMath {

    /**
     * Calculates the Euclidean distance between two points.
     *
     * @param x1 X-coordinate of first point
     * @param y1 Y-coordinate of first point
     * @param x2 X-coordinate of second point
     * @param y2 Y-coordinate of second point
     * @return Distance in pixels
     */
    fun distance(x1: Float, y1: Float, x2: Float, y2: Float): Float {
        return sqrt((x2 - x1).pow(2) + (y2 - y1).pow(2))
    }

    /**
     * Calculates the angle from center point to target point.
     * Returns angle in degrees, normalized to 0-360° range.
     * 0° = 12 o'clock (top), rotating clockwise.
     *
     * @param tapX X-coordinate of tap point
     * @param tapY Y-coordinate of tap point
     * @param centerX X-coordinate of center point
     * @param centerY Y-coordinate of center point
     * @return Angle in degrees (0-360)
     */
    fun calculateAngle(tapX: Float, tapY: Float, centerX: Float, centerY: Float): Float {
        // atan2 returns angle in radians, with 0° at 3 o'clock (right), counter-clockwise
        val angleRadians = atan2(tapY - centerY, tapX - centerX)
        var angleDegrees = Math.toDegrees(angleRadians.toDouble()).toFloat()

        // Convert to our coordinate system: 0° at 12 o'clock, clockwise
        angleDegrees = (angleDegrees + 90f + 360f) % 360f

        return angleDegrees
    }

    /**
     * Checks if a point is within a donut ring (annulus).
     *
     * @param tapX X-coordinate of tap point
     * @param tapY Y-coordinate of tap point
     * @param centerX X-coordinate of donut center
     * @param centerY Y-coordinate of donut center
     * @param innerRadius Inner radius of donut (hole)
     * @param outerRadius Outer radius of donut
     * @return true if point is within the ring
     */
    fun isInDonutRing(
        tapX: Float,
        tapY: Float,
        centerX: Float,
        centerY: Float,
        innerRadius: Float,
        outerRadius: Float
    ): Boolean {
        val dist = distance(tapX, tapY, centerX, centerY)
        return dist >= innerRadius && dist <= outerRadius
    }

    /**
     * Normalizes a value from one range to another.
     *
     * @param value Value to normalize
     * @param fromMin Minimum of source range
     * @param fromMax Maximum of source range
     * @param toMin Minimum of target range (default 0)
     * @param toMax Maximum of target range (default 1)
     * @return Normalized value
     */
    fun normalize(
        value: Float,
        fromMin: Float,
        fromMax: Float,
        toMin: Float = 0f,
        toMax: Float = 1f
    ): Float {
        if (fromMax == fromMin) return toMin
        val normalized = (value - fromMin) / (fromMax - fromMin)
        return toMin + normalized * (toMax - toMin)
    }

    /**
     * Finds the pie slice at a given tap point.
     * Returns the index of the slice, or null if no slice was hit.
     *
     * @param tapX X-coordinate of tap point
     * @param tapY Y-coordinate of tap point
     * @param centerX X-coordinate of pie center
     * @param centerY Y-coordinate of pie center
     * @param innerRadius Inner radius (for donut chart)
     * @param outerRadius Outer radius
     * @param sliceArcs List of arc definitions for each slice
     * @return Index of the tapped slice, or null if outside all slices
     */
    fun findSliceAtPoint(
        tapX: Float,
        tapY: Float,
        centerX: Float,
        centerY: Float,
        innerRadius: Float,
        outerRadius: Float,
        sliceArcs: List<PieSliceArc>
    ): Int? {
        // First check if tap is within the donut ring
        if (!isInDonutRing(tapX, tapY, centerX, centerY, innerRadius, outerRadius)) {
            return null
        }

        // Calculate tap angle
        val tapAngle = calculateAngle(tapX, tapY, centerX, centerY)

        // Find which slice contains this angle
        sliceArcs.forEach { arc ->
            val sliceStartAngle = arc.startAngle
            val sliceEndAngle = (arc.startAngle + arc.sweepAngle) % 360f

            // Handle angle wrapping around 360°/0°
            val isInSlice = if (sliceEndAngle < sliceStartAngle) {
                // Slice wraps around 0° (e.g., 350° to 10°)
                tapAngle >= sliceStartAngle || tapAngle <= sliceEndAngle
            } else {
                // Normal case
                tapAngle >= sliceStartAngle && tapAngle <= sliceEndAngle
            }

            if (isInSlice) {
                return arc.dataIndex
            }
        }

        return null
    }
}

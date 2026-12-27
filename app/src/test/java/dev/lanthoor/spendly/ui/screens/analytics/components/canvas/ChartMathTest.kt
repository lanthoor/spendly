package dev.lanthoor.spendly.ui.screens.analytics.components.canvas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for ChartMath utility functions.
 * Tests coordinate calculations, hit testing, and edge cases.
 */
class ChartMathTest {

    @Test
    fun `distance calculates correctly`() {
        // Horizontal distance
        assertEquals(10f, ChartMath.distance(0f, 0f, 10f, 0f), 0.001f)

        // Vertical distance
        assertEquals(10f, ChartMath.distance(0f, 0f, 0f, 10f), 0.001f)

        // Diagonal distance (3-4-5 triangle)
        assertEquals(5f, ChartMath.distance(0f, 0f, 3f, 4f), 0.001f)

        // Zero distance
        assertEquals(0f, ChartMath.distance(5f, 5f, 5f, 5f), 0.001f)
    }

    @Test
    fun `calculateAngle returns correct angles`() {
        val centerX = 100f
        val centerY = 100f

        // Top (12 o'clock) = 0°
        assertEquals(0f, ChartMath.calculateAngle(100f, 50f, centerX, centerY), 1f)

        // Right (3 o'clock) = 90°
        assertEquals(90f, ChartMath.calculateAngle(150f, 100f, centerX, centerY), 1f)

        // Bottom (6 o'clock) = 180°
        assertEquals(180f, ChartMath.calculateAngle(100f, 150f, centerX, centerY), 1f)

        // Left (9 o'clock) = 270°
        assertEquals(270f, ChartMath.calculateAngle(50f, 100f, centerX, centerY), 1f)
    }

    @Test
    fun `isInDonutRing detects points correctly`() {
        val centerX = 100f
        val centerY = 100f
        val innerRadius = 30f
        val outerRadius = 50f

        // Point in ring
        assertTrue(ChartMath.isInDonutRing(100f, 140f, centerX, centerY, innerRadius, outerRadius))

        // Point in center hole
        assertFalse(ChartMath.isInDonutRing(100f, 110f, centerX, centerY, innerRadius, outerRadius))

        // Point outside ring
        assertFalse(ChartMath.isInDonutRing(100f, 200f, centerX, centerY, innerRadius, outerRadius))

        // Point exactly on inner radius (boundary - should be true)
        assertTrue(
            ChartMath.isInDonutRing(
                100f,
                100f + innerRadius,
                centerX,
                centerY,
                innerRadius,
                outerRadius
            )
        )

        // Point exactly on outer radius (boundary - should be true)
        assertTrue(
            ChartMath.isInDonutRing(
                100f,
                100f + outerRadius,
                centerX,
                centerY,
                innerRadius,
                outerRadius
            )
        )
    }

    @Test
    fun `normalize scales values correctly`() {
        // 0-100 to 0-1
        assertEquals(0f, ChartMath.normalize(0f, 0f, 100f, 0f, 1f), 0.001f)
        assertEquals(0.5f, ChartMath.normalize(50f, 0f, 100f, 0f, 1f), 0.001f)
        assertEquals(1f, ChartMath.normalize(100f, 0f, 100f, 0f, 1f), 0.001f)

        // 0-100 to 0-10
        assertEquals(5f, ChartMath.normalize(50f, 0f, 100f, 0f, 10f), 0.001f)

        // 10-20 to 0-1
        assertEquals(0.5f, ChartMath.normalize(15f, 10f, 20f, 0f, 1f), 0.001f)

        // Same min/max should return toMin
        assertEquals(0f, ChartMath.normalize(50f, 50f, 50f, 0f, 1f), 0.001f)
    }

    @Test
    fun `findSliceAtPoint detects correct slice`() {
        val centerX = 100f
        val centerY = 100f
        val innerRadius = 30f
        val outerRadius = 50f

        // Create 4 equal slices (90° each)
        val slices = listOf(
            PieSliceArc(startAngle = 0f, sweepAngle = 90f, dataIndex = 0),      // 0-90° (top-right)
            PieSliceArc(
                startAngle = 90f,
                sweepAngle = 90f,
                dataIndex = 1
            ),     // 90-180° (bottom-right)
            PieSliceArc(
                startAngle = 180f,
                sweepAngle = 90f,
                dataIndex = 2
            ),    // 180-270° (bottom-left)
            PieSliceArc(
                startAngle = 270f,
                sweepAngle = 90f,
                dataIndex = 3
            )     // 270-360° (top-left)
        )

        // Tap at top-right (45°) -> slice 0
        assertEquals(
            0,
            ChartMath.findSliceAtPoint(
                135f,
                65f,
                centerX,
                centerY,
                innerRadius,
                outerRadius,
                slices
            )
        )

        // Tap at bottom-right (135°) -> slice 1
        assertEquals(
            1,
            ChartMath.findSliceAtPoint(
                135f,
                135f,
                centerX,
                centerY,
                innerRadius,
                outerRadius,
                slices
            )
        )

        // Tap at bottom-left (225°) -> slice 2
        assertEquals(
            2,
            ChartMath.findSliceAtPoint(
                65f,
                135f,
                centerX,
                centerY,
                innerRadius,
                outerRadius,
                slices
            )
        )

        // Tap at top-left (315°) -> slice 3
        assertEquals(
            3,
            ChartMath.findSliceAtPoint(65f, 65f, centerX, centerY, innerRadius, outerRadius, slices)
        )

        // Tap in center (not in ring) -> null
        assertNull(
            ChartMath.findSliceAtPoint(
                100f,
                100f,
                centerX,
                centerY,
                innerRadius,
                outerRadius,
                slices
            )
        )

        // Tap outside ring -> null
        assertNull(
            ChartMath.findSliceAtPoint(
                100f,
                200f,
                centerX,
                centerY,
                innerRadius,
                outerRadius,
                slices
            )
        )
    }

    @Test
    fun `findSliceAtPoint handles angle wrapping`() {
        val centerX = 100f
        val centerY = 100f
        val innerRadius = 30f
        val outerRadius = 50f

        // Create slice that wraps around 360°/0°
        val slices = listOf(
            PieSliceArc(
                startAngle = 350f,
                sweepAngle = 20f,
                dataIndex = 0
            )  // 350° to 10° (wraps around)
        )

        // Tap at 355° (within wrapped slice)
        assertEquals(
            0,
            ChartMath.findSliceAtPoint(
                102f,
                51f,
                centerX,
                centerY,
                innerRadius,
                outerRadius,
                slices
            )
        )

        // Tap at 5° (within wrapped slice)
        assertEquals(
            0,
            ChartMath.findSliceAtPoint(
                102f,
                52f,
                centerX,
                centerY,
                innerRadius,
                outerRadius,
                slices
            )
        )

        // Tap at 180° (outside slice)
        assertNull(
            ChartMath.findSliceAtPoint(
                100f,
                140f,
                centerX,
                centerY,
                innerRadius,
                outerRadius,
                slices
            )
        )
    }
}

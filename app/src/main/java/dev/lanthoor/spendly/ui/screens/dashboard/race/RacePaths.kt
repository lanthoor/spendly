package dev.lanthoor.spendly.ui.screens.dashboard.race

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.PathParser
import kotlin.math.hypot
import kotlin.math.min

internal fun path(data: String): Path = PathParser().parsePathString(data).toPath()

internal fun points(vararg values: Float): List<Offset> =
    values.toList().chunked(2) { Offset(it[0], it[1]) }

/** Closed curve through every point (Catmull-Rom), so there are no kinks. */
internal fun smoothPath(points: List<Offset>): Path = Path().apply {
    val count = points.size
    moveTo(points[0].x, points[0].y)
    points.indices.forEach { i ->
        val before = points[(i + count - 1) % count]
        val from = points[i]
        val to = points[(i + 1) % count]
        val after = points[(i + 2) % count]
        cubicTo(
            from.x + (to.x - before.x) / 6, from.y + (to.y - before.y) / 6,
            to.x - (after.x - from.x) / 6, to.y - (after.y - from.y) / 6,
            to.x, to.y
        )
    }
    close()
}

/** Polygon with every corner rounded. */
internal fun roundedPolygon(radius: Float, points: List<Offset>): Path = Path().apply {
    val count = points.size
    points.indices.forEach { i ->
        val before = points[(i + count - 1) % count]
        val corner = points[i]
        val after = points[(i + 1) % count]
        val toBefore = hypot(before.x - corner.x, before.y - corner.y)
        val toAfter = hypot(after.x - corner.x, after.y - corner.y)
        val cut = min(radius, min(toBefore, toAfter) / 2)
        val start = corner + (before - corner) * (cut / toBefore)
        val end = corner + (after - corner) * (cut / toAfter)
        if (i == 0) moveTo(start.x, start.y) else lineTo(start.x, start.y)
        quadraticTo(corner.x, corner.y, end.x, end.y)
    }
    close()
}

/** Every fixed shape in the scene, built once. */
internal object RacePaths {
    val hareThigh = smoothPath(
        points(
            -6.5f, -2f, -5f, -7f, 0f, -8.4f, 5f, -6.2f, 6.8f, -1f,
            5.6f, 5f, 3.3f, 11f, 0f, 14.6f, -3.2f, 11.5f, -5.3f, 5f
        )
    )
    val hareThighLine = path("M-6 -2C-5 -7.5 3 -8 6 -3C7.5 1 6.5 6 4 9")
    val hareEar = path("M-3 2C-7.5 -7 -9.5 -17 -7 -24C-6 -28.5 -2.5 -29 -0.5 -25C3.5 -18 4 -7 3 2z")
    val hareEarInner = path(
        "M-1.5 -3C-4.5 -9 -6 -16 -4.9 -21C-4.3 -23.5 -2.8 -23.5 -1.8 -21.5" +
            "C0.8 -16 1.5 -9 1 -3C0.8 -1.5 -0.8 -1.5 -1.5 -3z"
    )
    val hareFace = smoothPath(
        points(
            -8.5f, -1.5f, -5.5f, -8.5f, 2f, -10.8f, 9f, -8.6f, 14f, -4.7f,
            16.3f, -0.6f, 13.5f, 4.4f, 6.5f, 7f, -1f, 7.6f, -6.5f, 4.5f
        )
    )
    val hareMuzzle = path("M6 0.8C9 -0.8 14 -0.8 15.3 0.8C16 3 12 6.3 7 6.3C3 6.3 2.5 2.5 6 0.8z")
    val hareWhiskers = path("M10 2.5l8 -1M10 3.8l7.5 1.5")
    val hareSmile = path("M10 4q3 1.5 5 -1")
    val hareBody = smoothPath(
        points(
            -22f, 0f, -18.5f, -7.5f, -10f, -11f, 0f, -10.3f, 10f, -10.6f, 18.5f, -8f,
            22.5f, -1.5f, 19f, 5f, 10f, 7.3f, 0f, 7.3f, -10f, 9f, -18.5f, 7.5f
        )
    )
    val hareBelly = path("M-7 7.2Q3 5.4 13 6")
    val hareBack = path("M-19 -5C-15 -10 -8 -10 -3 -9")
    val hareNeck = path("M-5 6Q-1 1 4 -4")

    val tortoiseNails = path("M4 8.5v1.5M6 8v1.5")
    val tortoiseNeck = path("M-3 8Q4 6 6 -2")
    val tortoiseFace = path(
        "M1 -5C1 -12 7 -13.5 11 -13C17 -12.5 20 -8.5 19.5 -5C19 0 14 3 9 3C4 3 1 0 1 -5z"
    )
    val tortoiseChin = path(
        "M9 -0.6C13 0.2 16.5 -1 18.6 -3.2C19.4 -3.6 19.3 -2.5 18.8 -1.8" +
            "C16.8 1.3 13 2.6 9.5 2.5C6.5 2.3 6.8 -0.8 9 -0.6z"
    )
    val tortoiseSmile = path("M10 -1.5q5 2.5 8 -1.5")
    val tortoiseTail = path("M2 -2.5Q-4 -1.5 -9 2Q-3 3.5 2 3.5z")
    val shell = path("M-26 2C-27 -27 -11 -33 0 -33C12 -33 27 -26 26 2z")
    val shellTopPlate = roundedPolygon(
        4f,
        points(-8f, -28.5f, 7f, -28.5f, 12.5f, -17.5f, 5f, -8f, -7f, -8f, -13f, -17.5f)
    )
    val shellSidePlates = listOf(
        points(-11f, -29f, -15.5f, -18.5f, -25f, -13f, -25f, -26f),
        points(10f, -29f, 15f, -18.5f, 25f, -13f, 25f, -26f),
        points(-15f, -15.5f, -9f, -6.5f, -11f, -1.5f, -27f, -1.5f, -27f, -10f),
        points(14.5f, -15.5f, 7.5f, -6.5f, 9.5f, -1.5f, 27f, -1.5f, 27f, -10f)
    ).map { roundedPolygon(3.5f, it) }
    val shellShine = path("M-12 -28.5C-7 -31 -1 -31.3 4 -30.7")

    val hills = path(
        buildString {
            append("M0 118V110")
            listOf(0, 150, 300).forEach { x ->
                append("C${x + 22} 110 ${x + 22} 88 ${x + 45} 88")
                append("S${x + 68} 110 ${x + 90} 110S${x + 100} 97.9 ${x + 120} 97.9")
                append("S${x + 140} 110 ${x + 150} 110")
            }
            append("V118z")
        }
    )
    val drop = path("M0 1c4 5.5 4.5 9.5 0 9.5s-4 -4 0 -9.5z")
}

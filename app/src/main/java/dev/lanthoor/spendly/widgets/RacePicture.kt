package dev.lanthoor.spendly.widgets

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import dev.lanthoor.spendly.domain.usecase.dashboard.PeriodTotals
import dev.lanthoor.spendly.ui.screens.dashboard.race.LANE_HEIGHT
import dev.lanthoor.spendly.ui.screens.dashboard.race.LANE_WIDTH
import dev.lanthoor.spendly.ui.screens.dashboard.race.drawScene
import dev.lanthoor.spendly.ui.screens.dashboard.race.raceMood
import dev.lanthoor.spendly.ui.screens.dashboard.race.racePositions
import dev.lanthoor.spendly.ui.screens.dashboard.race.sceneColors
import kotlin.math.roundToInt

private const val SIDE_PADDING = 28
private const val NARROWEST = 100

/** A wider picture than the card ever draws would only take memory, which a widget has little of. */
private const val WIDEST = 420

/** Room above the lane for what reaches out of it, such as ears and hearts, which the card lets hang over. */
private const val HEADROOM = 34f

/** The race as the dashboard draws it when it stands still. */
internal fun racePicture(context: Context, totals: PeriodTotals, hero: Color, widgetWidth: Int): Bitmap {
    val density = context.resources.displayMetrics.density
    val width = ((widgetWidth - SIDE_PADDING).coerceIn(NARROWEST, WIDEST) * density).roundToInt()
    val height = (width * (LANE_HEIGHT + HEADROOM) / LANE_WIDTH).roundToInt()
    val picture = ImageBitmap(width, height)
    CanvasDrawScope().draw(
        Density(density),
        LayoutDirection.Ltr,
        Canvas(picture),
        Size(width.toFloat(), height.toFloat())
    ) {
        translate(top = HEADROOM * width / LANE_WIDTH) {
            drawScene(
                raceMood(totals.income, totals.expenses),
                racePositions(totals.income, totals.expenses),
                sceneColors(hero),
                seconds = null
            )
        }
    }
    return picture.asAndroidBitmap()
}

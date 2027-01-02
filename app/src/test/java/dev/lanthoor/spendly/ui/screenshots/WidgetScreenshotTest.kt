package dev.lanthoor.spendly.ui.screenshots

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import dev.lanthoor.spendly.core.model.preferences.AppColorScheme
import dev.lanthoor.spendly.core.model.preferences.AppTheme
import dev.lanthoor.spendly.domain.usecase.dashboard.PeriodTotals
import dev.lanthoor.spendly.widgets.WidgetCard
import dev.lanthoor.spendly.widgets.WidgetLook
import dev.lanthoor.spendly.widgets.WidgetSize
import dev.lanthoor.spendly.widgets.cardViews
import java.util.Locale
import kotlin.math.roundToInt
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private val USUAL = WidgetSize(width = 320, height = 240)
private val SPENDING_LESS = PeriodTotals(income = 8_200_000, expenses = 2_083_000)
private val SPENDING_MORE = PeriodTotals(income = 123_456_700, expenses = 158_000_000)
private val NOTHING = PeriodTotals(income = 0, expenses = 0)

/** The home screen widget as pictures. See [ScreenshotTest] for how they are taken again. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class WidgetScreenshotTest(private val size: String) {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var locale: Locale

    @Before
    fun setLocale() {
        locale = Locale.getDefault()
        Locale.setDefault(Locale.forLanguageTag("en-IN"))
    }

    @After
    fun resetLocale() = Locale.setDefault(locale)

    private fun capture(
        name: String,
        totals: PeriodTotals?,
        room: WidgetSize = USUAL,
        look: WidgetLook = WidgetLook(AppColorScheme.INDIGO, AppTheme.LIGHT),
        title: String = "March 2026",
        subtitle: String = "This month"
    ) {
        val widget = cardViews(context, WidgetCard(title, subtitle, totals), look, room)
            .apply(context, FrameLayout(context))
        val density = context.resources.displayMetrics.density
        fun exactly(dp: Int) =
            View.MeasureSpec.makeMeasureSpec((dp * density).roundToInt(), View.MeasureSpec.EXACTLY)
        widget.measure(exactly(room.width), exactly(room.height))
        widget.layout(0, 0, widget.measuredWidth, widget.measuredHeight)
        val picture = Bitmap.createBitmap(widget.measuredWidth, widget.measuredHeight, Bitmap.Config.ARGB_8888)
        widget.draw(Canvas(picture))
        picture.captureRoboImage("src/test/screenshots/widget_${name}_$size.png")
    }

    @Test
    fun spendingLess() = capture("month", SPENDING_LESS)

    @Test
    fun spendingMore() = capture("month_overspent", SPENDING_MORE, look = WidgetLook(AppColorScheme.LIME, AppTheme.DARK))

    @Test
    fun nothing() = capture("month_empty", NOTHING, look = WidgetLook(AppColorScheme.TEAL, AppTheme.LIGHT))

    @Test
    fun locked() = capture("month_locked", totals = null, look = WidgetLook(AppColorScheme.PLUM, AppTheme.DARK))

    @Test
    fun financialYear() = capture(
        "financial_year",
        PeriodTotals(income = 98_400_000, expenses = 41_250_000),
        title = "2025-26",
        subtitle = "Financial year"
    )

    @Test
    fun calendarYear() = capture(
        "calendar_year",
        PeriodTotals(income = 24_600_000, expenses = 31_875_000),
        look = WidgetLook(AppColorScheme.TEAL, AppTheme.DARK),
        title = "2026",
        subtitle = "Calendar year"
    )

    @Test
    fun narrow() = capture("month_small", SPENDING_MORE, WidgetSize(width = 180, height = 110))
}

@Config(qualifiers = "w360dp-h640dp-xhdpi")
class PhoneWidgetScreenshotTest : WidgetScreenshotTest("phone")

@Config(qualifiers = "w360dp-h640dp-xhdpi", fontScale = 2f)
class LargeTextWidgetScreenshotTest : WidgetScreenshotTest("large_text")

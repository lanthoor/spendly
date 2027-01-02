package dev.lanthoor.spendly.widgets

import android.content.Context
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.model.preferences.AppColorScheme
import dev.lanthoor.spendly.core.model.preferences.AppTheme
import dev.lanthoor.spendly.domain.usecase.dashboard.PeriodTotals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private val LOOK = WidgetLook(AppColorScheme.INDIGO, AppTheme.LIGHT)
private val ROOMY = WidgetSize(width = 300, height = 260)
private val SPENDING_LESS = PeriodTotals(income = 8_000_000, expenses = 2_000_000)

@RunWith(RobolectricTestRunner::class)
class CardViewsTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun widget(totals: PeriodTotals?, size: WidgetSize = ROOMY, look: WidgetLook = LOOK): View =
        cardViews(context, WidgetCard("December 2026", "This month", totals), look, size)
            .apply(context, FrameLayout(context))

    private fun View.textOf(id: Int) = findViewById<TextView>(id).text.toString()

    private fun View.isShown(id: Int) = findViewById<View>(id).visibility == View.VISIBLE

    @Test
    fun cardViews_unlocked_showsWhatTheDashboardCardDoes() {
        val widget = widget(SPENDING_LESS)

        assertEquals("December 2026", widget.textOf(R.id.widget_title))
        assertEquals("₹60,000", widget.textOf(R.id.widget_balance))
        assertEquals("75% kept", widget.textOf(R.id.widget_note))
        // The hare is behind, so the expenses are on the left
        assertEquals("₹20,000", widget.textOf(R.id.widget_left_amount))
        assertEquals("₹80,000", widget.textOf(R.id.widget_right_amount))
        assertEquals(
            "December 2026, This month. Balance ₹60,000. 75% kept. Income ₹80,000. Expenses ₹20,000",
            widget.contentDescription.toString()
        )
        assertEquals(true, widget.findViewById<ImageView>(R.id.widget_race).drawable != null)
    }

    @Test
    fun cardViews_spendingMore_putsTheExpensesWithTheHareOnTheRight() {
        val widget = widget(PeriodTotals(income = 100_000, expenses = 250_000))

        assertEquals("₹1,000", widget.textOf(R.id.widget_left_amount))
        assertEquals("₹2,500", widget.textOf(R.id.widget_right_amount))
        assertEquals("", widget.textOf(R.id.widget_note))
    }

    @Test
    fun cardViews_nothingRecorded_saysSo() {
        val widget = widget(PeriodTotals(income = 0, expenses = 0), look = LOOK.copy(theme = AppTheme.SYSTEM))

        assertEquals("No transactions yet", widget.textOf(R.id.widget_note))
    }

    @Test
    fun cardViews_locked_putsNoAmountIntoTheWidget() {
        val widget = widget(totals = null, look = LOOK.copy(theme = AppTheme.DARK))

        assertEquals(true, widget.isShown(R.id.widget_locked))
        assertFalse(widget.isShown(R.id.widget_balance))
        assertFalse(widget.isShown(R.id.widget_amounts))
        assertFalse(widget.isShown(R.id.widget_race))
        assertEquals("", widget.textOf(R.id.widget_balance))
        assertEquals("December 2026, This month. Amounts hidden. Opens Spendly.", widget.contentDescription.toString())
    }

    @Test
    fun cardViews_lessRoom_leavesOutTheRaceAndThenTheAmounts() {
        val medium = widget(SPENDING_LESS, WidgetSize(width = 250, height = 160))
        val small = widget(SPENDING_LESS, WidgetSize(width = 180, height = 70))

        assertEquals(true, medium.isShown(R.id.widget_amounts))
        assertFalse(medium.isShown(R.id.widget_race))
        assertFalse(small.isShown(R.id.widget_amounts))
        assertFalse(small.isShown(R.id.widget_balance_label_row))
        assertEquals(true, small.isShown(R.id.widget_balance))
    }
}

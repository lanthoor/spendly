package dev.lanthoor.spendly.widgets

import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.model.preferences.YearType
import dev.lanthoor.spendly.core.time.AppClock
import dev.lanthoor.spendly.testing.FakeExpenses
import dev.lanthoor.spendly.testing.FakeIncomes
import dev.lanthoor.spendly.testing.FakePreferences
import dev.lanthoor.spendly.testing.expense
import dev.lanthoor.spendly.testing.income
import java.time.Clock
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.TimeZone
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLooper

private val ZONE = ZoneId.of("Asia/Kolkata")
private val NOW = ZonedDateTime.of(2026, 3, 31, 22, 0, 0, 0, ZONE)
private fun at(moment: ZonedDateTime) = moment.toInstant().toEpochMilli()

@RunWith(RobolectricTestRunner::class)
class WidgetUpdaterTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val manager = AppWidgetManager.getInstance(context)
    private val alarms = shadowOf(context.getSystemService(AlarmManager::class.java))
    private val preferences = FakePreferences()
    private val expenses = FakeExpenses(expense(1, rupees = 2_000, date = at(NOW.minusDays(3))))
    private val incomes = FakeIncomes(income(2, rupees = 8_000, date = at(NOW.minusDays(9))))
    private val updater =
        WidgetUpdater(context, expenses, incomes, preferences, CoroutineScope(Dispatchers.Unconfined))

    private lateinit var zone: TimeZone

    @Before
    fun stopTheClock() {
        // Midnight is the phone's midnight, which on another machine would be another moment
        zone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone(ZONE))
        AppClock.stopped = Clock.fixed(NOW.toInstant(), ZONE)
    }

    @After
    fun startTheClock() {
        TimeZone.setDefault(zone)
        AppClock.stopped = null
    }

    private fun addWidget(
        id: Int = 7,
        provider: Class<out CardWidgetProvider> = MonthWidgetProvider::class.java
    ): Int {
        shadowOf(manager).setAllowedToBindAppWidgets(true)
        manager.bindAppWidgetIdIfAllowed(id, ComponentName(context, provider))
        return id
    }

    private fun shown(id: Int, view: Int): String {
        ShadowLooper.idleMainLooper()
        return shadowOf(manager).getViewFor(id).findViewById<TextView>(view).text.toString()
    }

    @Test
    fun refresh_noWidgets_setsNoAlarm() {
        var isDone = false

        updater.refresh { isDone = true }

        assertEquals(true, isDone)
        assertNull(alarms.peekNextScheduledAlarm())
    }

    @Test
    fun refresh_aWidget_drawsTheMonthAndAsksToBeWokenAtMidnight() {
        val id = addWidget()

        updater.refresh()

        assertEquals("March 2026", shown(id, R.id.widget_title))
        assertEquals("₹6,000", shown(id, R.id.widget_balance))
        assertEquals(
            at(NOW.toLocalDate().plusDays(1).atStartOfDay(ZONE)),
            alarms.peekNextScheduledAlarm()?.triggerAtMs
        )
    }

    @Test
    fun watching_aNewRecordOrTheLock_drawsTheWidgetAgain() {
        val id = addWidget()
        updater.refresh()

        expenses.table.add(expense(3, rupees = 1_000, date = at(NOW)))
        assertEquals("₹5,000", shown(id, R.id.widget_balance))

        preferences.isLockOn.value = true
        assertEquals("", shown(id, R.id.widget_balance))
    }

    @Test
    fun refresh_nextMonth_showsTheNewMonth() {
        val id = addWidget()
        updater.refresh()

        AppClock.stopped = Clock.fixed(NOW.plusHours(3).toInstant(), ZONE)
        updater.refresh()

        assertEquals("April 2026", shown(id, R.id.widget_title))
        assertEquals("₹0", shown(id, R.id.widget_balance))
    }

    @Test
    fun refresh_financialYearWidget_showsTheYearTheSettingAsksFor() {
        val id = addWidget(provider = FinancialYearWidgetProvider::class.java)

        updater.refresh()
        assertEquals("2025-26", shown(id, R.id.widget_title))
        assertEquals("Financial year", shown(id, R.id.widget_subtitle))
        assertEquals("₹6,000", shown(id, R.id.widget_balance))

        preferences.year.value = YearType.CALENDAR
        assertEquals("2026", shown(id, R.id.widget_title))
    }

    @Test
    fun refresh_calendarYearWidget_showsTheYearWhateverTheSetting() {
        val id = addWidget(provider = CalendarYearWidgetProvider::class.java)
        incomes.table.add(income(3, rupees = 500, date = at(NOW.minusMonths(3))))

        CalendarYearWidgetProvider { updater }.onUpdate(context, manager, intArrayOf(id))

        assertEquals("2026", shown(id, R.id.widget_title))
        assertEquals("Calendar year", shown(id, R.id.widget_subtitle))
        // The income of December 2025 belongs to the year before
        assertEquals("₹6,000", shown(id, R.id.widget_balance))
    }

    @Test
    fun refresh_bothWidgets_drawsEachWithItsOwnPeriod() {
        val month = addWidget()
        val year = addWidget(8, FinancialYearWidgetProvider::class.java)
        incomes.table.add(income(3, rupees = 500, date = at(NOW.minusMonths(2))))

        FinancialYearWidgetProvider { updater }.onUpdate(context, manager, intArrayOf(year))

        assertEquals("₹6,000", shown(month, R.id.widget_balance))
        assertEquals("₹6,500", shown(year, R.id.widget_balance))
    }

    @Test
    fun stopIfNone_noWidgetLeft_cancelsTheAlarm() {
        val id = addWidget()
        updater.refresh()

        updater.stopIfNone()
        assertEquals(1, alarms.scheduledAlarms.size)
    }

    @Test
    fun provider_eachReasonToRedraw_drawsTheWidget() {
        val id = addWidget()
        val provider = MonthWidgetProvider { updater }

        provider.onReceive(context, Intent(Intent.ACTION_TIME_CHANGED))
        assertEquals("March 2026", shown(id, R.id.widget_title))

        provider.onUpdate(context, manager, intArrayOf(id))
        provider.onAppWidgetOptionsChanged(context, manager, id, Bundle())
        provider.onDisabled(context)
        provider.onReceive(context, Intent(AppWidgetManager.ACTION_APPWIDGET_DISABLED))

        assertEquals("₹6,000", shown(id, R.id.widget_balance))
    }
}

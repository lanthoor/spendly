package dev.lanthoor.spendly.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

const val ACTION_REFRESH_WIDGETS = "dev.lanthoor.spendly.ACTION_REFRESH_WIDGETS"

/** Besides the app's own alarm: what changes the day, the words or the code a widget is drawn with. */
private val REDRAW_ON = setOf(
    ACTION_REFRESH_WIDGETS,
    Intent.ACTION_TIME_CHANGED,
    Intent.ACTION_TIMEZONE_CHANGED,
    Intent.ACTION_LOCALE_CHANGED,
    Intent.ACTION_MY_PACKAGE_REPLACED
)

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun widgetUpdater(): WidgetUpdater
}

internal fun widgetUpdater(context: Context): WidgetUpdater =
    EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java).widgetUpdater()

/** A dashboard card on the home screen. Every widget is drawn by the one updater, whichever asks. */
abstract class CardWidgetProvider(private val updater: (Context) -> WidgetUpdater) : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action in REDRAW_ON) redraw(context) else super.onReceive(context, intent)
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) =
        redraw(context)

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) = redraw(context)

    override fun onDisabled(context: Context) = updater(context).stopIfNone()

    private fun redraw(context: Context) {
        // Keeps the app running until the widgets have been drawn
        val pending = goAsync()
        updater(context).refresh { pending?.finish() }
    }
}

/** The current month's card. */
class MonthWidgetProvider(updater: (Context) -> WidgetUpdater = ::widgetUpdater) : CardWidgetProvider(updater)

/** The current financial year's card. */
class FinancialYearWidgetProvider(updater: (Context) -> WidgetUpdater = ::widgetUpdater) :
    CardWidgetProvider(updater)

/** The current calendar year's card. */
class CalendarYearWidgetProvider(updater: (Context) -> WidgetUpdater = ::widgetUpdater) :
    CardWidgetProvider(updater)

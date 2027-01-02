package dev.lanthoor.spendly.widgets

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import android.util.SizeF
import android.widget.RemoteViews
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.time.AppClock
import dev.lanthoor.spendly.core.ui.format.formatMonthYear
import dev.lanthoor.spendly.core.ui.format.startMillis
import dev.lanthoor.spendly.di.ApplicationScope
import dev.lanthoor.spendly.domain.model.Expense
import dev.lanthoor.spendly.domain.model.Income
import dev.lanthoor.spendly.domain.repository.ExpenseRepository
import dev.lanthoor.spendly.domain.repository.IncomeRepository
import dev.lanthoor.spendly.domain.repository.PreferencesRepository
import dev.lanthoor.spendly.domain.usecase.widgets.monthWidgetTotals
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val TAG = "WidgetUpdater"
private val UNKNOWN_SIZE = WidgetSize(width = 250, height = 180)

/** What the widgets are drawn from. The records are null while the widgets hide their amounts. */
private data class WidgetData(val look: WidgetLook, val records: Pair<List<Expense>, List<Income>>?)

/**
 * Draws the home screen widgets, and draws them again when what they show changes: the records or the
 * settings while the app is running, and the day through an alarm at midnight.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class WidgetUpdater @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val expenses: ExpenseRepository,
    private val incomes: IncomeRepository,
    private val preferences: PreferencesRepository,
    @param:ApplicationScope private val scope: CoroutineScope
) {
    private val manager: AppWidgetManager? by lazy { AppWidgetManager.getInstance(context) }
    private val drawing = Mutex()
    private var watching: Job? = null

    /** Draws the widgets now and keeps them up to date. [done] is called when they have been drawn. */
    fun refresh(done: () -> Unit = {}) {
        scope.launch {
            try {
                if (ids().isEmpty()) return@launch
                logFailure { drawing.withLock { draw(data().first()) } }
                watch()
            } finally {
                done()
            }
        }
    }

    /** Called when the last widget may have been taken off the home screen. */
    @Synchronized
    fun stopIfNone() {
        if (ids().isNotEmpty()) return
        watching?.cancel()
        watching = null
        context.getSystemService(AlarmManager::class.java).cancel(midnightRefresh())
    }

    @Synchronized
    private fun watch() {
        if (watching?.isActive == true) return
        watching = scope.launch {
            logFailure { data().conflate().collect { drawing.withLock { draw(it) } } }
        }
    }

    private fun data(): Flow<WidgetData> = combine(
        preferences.getColorScheme(),
        preferences.getTheme(),
        preferences.getAppLockEnabled()
    ) { scheme, theme, isLocked -> WidgetLook(scheme, theme) to isLocked }
        .flatMapLatest { (look, isLocked) ->
            if (isLocked) {
                flowOf(WidgetData(look, records = null))
            } else {
                combine(expenses.getAllExpenses(), incomes.getAllIncome()) { spent, received ->
                    WidgetData(look, spent to received)
                }
            }
        }

    private fun draw(data: WidgetData) {
        val manager = manager ?: return
        val month = AppClock.thisMonth()
        val card = WidgetCard(
            title = formatMonthYear(month),
            subtitle = context.getString(R.string.label_this_month),
            totals = data.records?.let { (spent, received) -> monthWidgetTotals(spent, received, month) }
        )
        ids().forEach { id ->
            val (portrait, landscape) = sizes(manager, id)
            manager.updateAppWidget(
                id,
                RemoteViews(
                    cardViews(context, card, data.look, landscape),
                    cardViews(context, card, data.look, portrait)
                )
            )
        }
        drawAgainAfterMidnight()
    }

    private fun ids(): IntArray =
        manager?.getAppWidgetIds(ComponentName(context, MonthWidgetProvider::class.java)) ?: IntArray(0)

    /** The room a widget has with the phone upright and on its side. */
    private fun sizes(manager: AppWidgetManager, id: Int): Pair<WidgetSize, WidgetSize> {
        val options = manager.getAppWidgetOptions(id)
        fun size(widthKey: String, heightKey: String) = WidgetSize(
            width = options.getInt(widthKey).takeIf { it > 0 } ?: UNKNOWN_SIZE.width,
            height = options.getInt(heightKey).takeIf { it > 0 } ?: UNKNOWN_SIZE.height
        )
        return size(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT) to
            size(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
    }

    /** The month and the year a widget shows can only change at midnight. The alarm wakes nothing up. */
    private fun drawAgainAfterMidnight() {
        context.getSystemService(AlarmManager::class.java)
            .set(AlarmManager.RTC, AppClock.today().plusDays(1).startMillis(), midnightRefresh())
    }

    private fun midnightRefresh(): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, MonthWidgetProvider::class.java).setAction(ACTION_REFRESH_WIDGETS),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    /** A widget that can't be drawn keeps what it showed, rather than closing the app. */
    private suspend fun logFailure(block: suspend () -> Unit) {
        try {
            block()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.e(TAG, "Couldn't draw the widgets", error)
        }
    }
}

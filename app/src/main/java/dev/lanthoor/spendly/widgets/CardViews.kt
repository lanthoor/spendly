package dev.lanthoor.spendly.widgets

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import dev.lanthoor.spendly.MainActivity
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.model.preferences.AppTheme
import dev.lanthoor.spendly.core.ui.format.formatRupees
import dev.lanthoor.spendly.domain.usecase.dashboard.PeriodTotals
import dev.lanthoor.spendly.ui.screens.dashboard.race.RaceMood
import dev.lanthoor.spendly.ui.screens.dashboard.race.raceMood
import dev.lanthoor.spendly.ui.theme.SpendlyColors
import dev.lanthoor.spendly.ui.theme.colors

// What each part takes in dp: the text grows with the phone's text size, the rest doesn't
private const val PADDING = 20
private const val TITLE_TEXT = 22
private const val BALANCE = 40
private const val LABEL_TEXT = 20
private const val CALLOUT_PADDING = 12
private const val CALLOUT_TEXT = 38
private const val SHORTEST_RACE = 48

// Widths below which, at the usual text size, there is no room beside the title or the balance label
private const val SUBTITLE_FROM = 230
private const val BOTH_NOTES_FROM = 260

/** The dashboard card as a still picture for the home screen, as much of it as [size] has room for. */
fun cardViews(context: Context, card: WidgetCard, look: WidgetLook, size: WidgetSize): RemoteViews {
    val views = RemoteViews(context.packageName, R.layout.widget_card)
    val colors = look.scheme.colors(context.isDark(look.theme)).spendly
    views.paint(colors)
    views.setTextViewText(R.id.widget_title, card.title)
    views.setTextViewText(R.id.widget_subtitle, card.subtitle)
    views.show(R.id.widget_subtitle, size.width >= SUBTITLE_FROM * context.resources.configuration.fontScale)
    views.setOnClickPendingIntent(android.R.id.background, openApp(context))

    val totals = card.totals
    views.show(R.id.widget_locked, totals == null)
    views.show(R.id.widget_balance_label_row, totals != null)
    views.show(R.id.widget_balance, totals != null)
    views.show(R.id.widget_amounts, false)
    views.show(R.id.widget_race, false)
    if (totals == null) {
        // The home screen redraws over what it had, so the amounts are wiped and not only hidden
        listOf(R.id.widget_balance, R.id.widget_note, R.id.widget_left_amount, R.id.widget_right_amount).forEach {
            views.setTextViewText(it, "")
        }
        views.setImageViewBitmap(R.id.widget_race, null)
        views.setContentDescription(
            android.R.id.background,
            context.getString(R.string.widget_speech_locked, card.title, card.subtitle)
        )
        return views
    }

    val note = note(context, totals)
    views.setTextViewText(R.id.widget_balance, formatRupees(totals.balance))
    views.setTextViewText(R.id.widget_note, note.orEmpty())
    views.amounts(context, totals)

    val textSize = context.resources.configuration.fontScale
    val withLabel = PADDING + BALANCE + (TITLE_TEXT + LABEL_TEXT) * textSize
    val withAmounts = withLabel + CALLOUT_PADDING + CALLOUT_TEXT * textSize
    views.show(R.id.widget_balance_label_row, size.height >= withLabel)
    // When both don't fit beside each other, the note says more: it is only there when there is something to say
    views.show(R.id.widget_balance_label, note == null || size.width >= BOTH_NOTES_FROM * textSize)
    views.show(R.id.widget_amounts, size.height >= withAmounts)
    if (size.height >= withAmounts + SHORTEST_RACE) {
        views.setImageViewBitmap(R.id.widget_race, racePicture(context, totals, colors.hero, size.width))
        views.show(R.id.widget_race, true)
    }
    views.setContentDescription(
        android.R.id.background,
        listOfNotNull(
            context.getString(
                R.string.widget_speech, card.title, card.subtitle, formatRupees(totals.balance)
            ),
            note,
            context.getString(
                R.string.widget_speech_amounts, formatRupees(totals.income), formatRupees(totals.expenses)
            )
        ).joinToString(". ")
    )
    return views
}

private fun note(context: Context, totals: PeriodTotals): String? = if (totals.isEmpty) {
    context.getString(R.string.empty_no_transactions_title)
} else {
    totals.keptPercent?.let { context.getString(R.string.percent_kept, it) }
}

/** Each amount goes on the side its animal is on, as in the race below them. */
private fun RemoteViews.amounts(context: Context, totals: PeriodTotals) {
    val income = context.getString(R.string.widget_income) to formatRupees(totals.income)
    val expenses = context.getString(R.string.widget_expenses) to formatRupees(totals.expenses)
    val tortoiseTrails = raceMood(totals.income, totals.expenses) == RaceMood.EXPENSES_AHEAD
    val (left, right) = if (tortoiseTrails) income to expenses else expenses to income
    val incomeColor = context.getColor(R.color.widget_income)
    val expenseColor = context.getColor(R.color.widget_expense)

    setTextViewText(R.id.widget_left_label, left.first)
    setTextViewText(R.id.widget_left_amount, left.second)
    setTextColor(R.id.widget_left_amount, if (tortoiseTrails) incomeColor else expenseColor)
    setTextViewText(R.id.widget_right_label, right.first)
    setTextViewText(R.id.widget_right_amount, right.second)
    setTextColor(R.id.widget_right_amount, if (tortoiseTrails) expenseColor else incomeColor)
}

private fun RemoteViews.paint(colors: SpendlyColors) {
    setInt(R.id.widget_background, "setColorFilter", colors.hero.toArgb())
    listOf(R.id.widget_title, R.id.widget_balance, R.id.widget_locked).forEach {
        setTextColor(it, colors.onHero.toArgb())
    }
    listOf(R.id.widget_subtitle, R.id.widget_balance_label).forEach {
        setTextColor(it, colors.heroSecondary.toArgb())
    }
    setTextColor(R.id.widget_note, colors.heroTertiary.toArgb())
}

private fun RemoteViews.show(id: Int, isShown: Boolean) =
    setViewVisibility(id, if (isShown) View.VISIBLE else View.GONE)

private fun Context.isDark(theme: AppTheme): Boolean = when (theme) {
    AppTheme.LIGHT -> false
    AppTheme.DARK -> true
    AppTheme.SYSTEM ->
        resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
}

private fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
    context,
    0,
    Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
)

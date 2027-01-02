package dev.lanthoor.spendly.widgets

import dev.lanthoor.spendly.core.model.preferences.AppColorScheme
import dev.lanthoor.spendly.core.model.preferences.AppTheme
import dev.lanthoor.spendly.domain.usecase.dashboard.PeriodTotals

/** What a card widget says. [totals] is null while the widget is locked, so that no amount gets into it. */
data class WidgetCard(val title: String, val subtitle: String, val totals: PeriodTotals?)

/** The colours the app was told to use. */
data class WidgetLook(val scheme: AppColorScheme, val theme: AppTheme)

/** The room a widget has on the home screen, in dp. */
data class WidgetSize(val width: Int, val height: Int)

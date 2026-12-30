package dev.lanthoor.spendly.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.time.AppClock
import dev.lanthoor.spendly.core.ui.format.formatDayMonth
import dev.lanthoor.spendly.core.ui.format.formatLongDay
import java.time.LocalDate

/** "Today", "Yesterday" or "Sunday 20 December". */
@Composable
fun dayHeading(day: LocalDate, today: LocalDate = AppClock.today()): String =
    nearDay(day, today) ?: formatLongDay(day, today)

/** "Today", "Yesterday" or "20 Dec". */
@Composable
fun shortDay(day: LocalDate, today: LocalDate = AppClock.today()): String =
    nearDay(day, today) ?: formatDayMonth(day)

@Composable
private fun nearDay(day: LocalDate, today: LocalDate): String? = when (day) {
    today -> stringResource(R.string.label_today)
    today.minusDays(1) -> stringResource(R.string.label_yesterday)
    else -> null
}

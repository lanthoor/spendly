package dev.lanthoor.spendly.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.time.AppClock
import dev.lanthoor.spendly.core.ui.format.formatDate
import dev.lanthoor.spendly.core.ui.format.formatLongDay
import dev.lanthoor.spendly.core.ui.format.formatMonthYear
import dev.lanthoor.spendly.core.ui.format.formatPickerTitle
import dev.lanthoor.spendly.core.ui.format.formatTime
import dev.lanthoor.spendly.core.ui.format.toLocalDate
import dev.lanthoor.spendly.core.ui.format.toLocalDateTime
import dev.lanthoor.spendly.core.ui.format.withDate
import dev.lanthoor.spendly.core.ui.format.withTime
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

/** Pair of fields for the day and time of a transaction, each opening its own picker. */
@Composable
fun DateTimeFields(
    timestamp: Long,
    onChange: (Long) -> Unit,
    modifier: Modifier = Modifier,
    surface: FieldSurface = FieldSurface.PAGE
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        DatePickerField(timestamp, onChange, Modifier.weight(1f), surface = surface)
        TimePickerField(timestamp, onChange, Modifier.weight(1f), surface = surface)
    }
}

@Composable
fun DatePickerField(
    timestamp: Long,
    onChange: (Long) -> Unit,
    modifier: Modifier = Modifier,
    label: String = stringResource(R.string.label_date),
    surface: FieldSurface = FieldSurface.PAGE
) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    PickerField(
        label = label,
        value = formatDate(timestamp.toLocalDate()),
        onClick = { isOpen = true },
        icon = SpendlyIcons.Calendar,
        showArrow = false,
        surface = surface,
        modifier = modifier
    )
    if (isOpen) {
        DatePickerPopup(
            initial = timestamp.toLocalDate(),
            onPick = { onChange(timestamp.withDate(it)) },
            onDismiss = { isOpen = false }
        )
    }
}

@Composable
fun TimePickerField(
    timestamp: Long,
    onChange: (Long) -> Unit,
    modifier: Modifier = Modifier,
    surface: FieldSurface = FieldSurface.PAGE
) {
    var isOpen by rememberSaveable { mutableStateOf(false) }
    PickerField(
        label = stringResource(R.string.label_time),
        value = formatTime(timestamp),
        onClick = { isOpen = true },
        icon = SpendlyIcons.Clock,
        showArrow = false,
        surface = surface,
        modifier = modifier
    )
    if (isOpen) {
        TimePickerPopup(timestamp, onPick = onChange, onDismiss = { isOpen = false })
    }
}

@Composable
fun DatePickerPopup(initial: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    var selected by rememberSaveable { mutableStateOf(initial) }
    SpendlyDialog(
        title = formatPickerTitle(selected),
        onDismiss = onDismiss,
        // Seven days need the width
        sideMargin = PickerSideMargin,
        buttons = {
            QuietButton(stringResource(R.string.button_cancel), onDismiss)
            QuietButton(
                text = stringResource(R.string.button_ok),
                onClick = {
                    onPick(selected)
                    onDismiss()
                }
            )
        }
    ) {
        MonthCalendar(start = selected, end = selected, onDayClick = { selected = it })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimePickerPopup(timestamp: Long, onPick: (Long) -> Unit, onDismiss: () -> Unit) {
    val time = timestamp.toLocalDateTime()
    val state = rememberTimePickerState(time.hour, time.minute, is24Hour = false)
    val scheme = MaterialTheme.colorScheme
    SpendlyDialog(
        title = stringResource(R.string.title_choose_time),
        onDismiss = onDismiss,
        buttons = {
            QuietButton(stringResource(R.string.button_cancel), onDismiss)
            QuietButton(
                text = stringResource(R.string.button_ok),
                onClick = {
                    onPick(timestamp.withTime(state.hour, state.minute))
                    onDismiss()
                }
            )
        }
    ) {
        Spacer(Modifier.height(16.dp))
        TimePicker(
            state = state,
            colors = TimePickerDefaults.colors(
                clockDialColor = scheme.background,
                timeSelectorSelectedContainerColor = scheme.primaryContainer,
                timeSelectorContainerColor = scheme.background,
                periodSelectorSelectedContainerColor = scheme.primaryContainer,
                periodSelectorSelectedContentColor = scheme.onPrimaryContainer
            ),
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
    }
}

/** Sheet for choosing the first and last day to show. Both days are included. */
@Composable
fun DateRangeSheet(
    start: LocalDate?,
    end: LocalDate?,
    onApply: (LocalDate, LocalDate) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    var range by rememberSaveable { mutableStateOf(PickedRange(start, end)) }
    val (from, to) = range
    val notSet = stringResource(R.string.label_not_set)
    val startDay = stringResource(R.string.cd_day_start)
    val endDay = stringResource(R.string.cd_day_end)
    val onlyDay = stringResource(R.string.cd_day_start_and_end)
    SpendlySheet(
        title = stringResource(R.string.title_select_date_range),
        onDismiss = onDismiss,
        buttons = {
            SecondaryButton(stringResource(R.string.button_clear), onClear, Modifier.weight(1f))
            PrimaryButton(
                text = stringResource(R.string.button_apply),
                enabled = from != null,
                onClick = { from?.let { onApply(it, to ?: it) } },
                modifier = Modifier.weight(1f)
            )
        }
    ) {
        Row(
            modifier = Modifier.padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            RangeEnd(stringResource(R.string.label_start), from?.let(::formatDate) ?: notSet, Modifier.weight(1f))
            RangeEnd(stringResource(R.string.label_end), to?.let(::formatDate) ?: notSet, Modifier.weight(1f))
        }
        MonthCalendar(
            start = from,
            end = to ?: from,
            onDayClick = { range = range.tap(it) },
            describe = { day, date ->
                when {
                    day == from && day == to -> onlyDay.format(date)
                    day == from -> startDay.format(date)
                    day == to -> endDay.format(date)
                    else -> date
                }
            }
        )
    }
}

@Composable
private fun RangeEnd(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        // Spoken in one go, so the date isn't heard without its end of the range
        modifier = modifier
            .semantics(mergeDescendants = true) {}
            .background(MaterialTheme.colorScheme.background, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 9.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(value, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 2.dp))
    }
}

/**
 * One month of days. Days from [start] to [end] are highlighted.
 * [describe] words what is spoken for a day, given its date written out.
 */
@Composable
fun MonthCalendar(
    start: LocalDate?,
    end: LocalDate?,
    onDayClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    describe: (LocalDate, String) -> String = { _, date -> date }
) {
    var month by rememberSaveable { mutableStateOf(YearMonth.from(end ?: start ?: AppClock.today())) }
    val locale = LocalConfiguration.current.locales[0]
    val firstWeekday = remember(locale) { WeekFields.of(locale).firstDayOfWeek }
    Column(modifier.intoTheMargins(CalendarBleed)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SpendlyIconButton(
                SpendlyIcons.Previous,
                stringResource(R.string.cd_previous_month),
                { month = month.minusMonths(1) }
            )
            Text(
                text = formatMonthYear(month),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
            SpendlyIconButton(
                SpendlyIcons.Next,
                stringResource(R.string.cd_next_month),
                { month = month.plusMonths(1) }
            )
        }
        WeekdayLabels(firstWeekday, locale)
        weeksOf(month, firstWeekday).forEach { week ->
            Row {
                week.forEach { day ->
                    if (day != null) {
                        DayCell(
                            day = day,
                            start = start,
                            end = end,
                            spoken = describe(day, formatLongDay(day)),
                            onClick = { onDayClick(day) },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

private val PickerSideMargin = 12.dp

/** How far the calendar reaches into the sheet's side margins, so that a day is 48dp wide. */
private val CalendarBleed = 12.dp

private fun Modifier.intoTheMargins(by: Dp) = layout { measurable, constraints ->
    val extra = by.roundToPx()
    val placeable = measurable.measure(constraints.offset(horizontal = extra * 2))
    layout(placeable.width - extra * 2, placeable.height) { placeable.place(-extra, 0) }
}

@Composable
private fun WeekdayLabels(firstWeekday: DayOfWeek, locale: Locale) {
    Row(Modifier.clearAndSetSemantics { }) {
        repeat(DAYS_PER_WEEK) { index ->
            Text(
                text = firstWeekday.plus(index.toLong()).getDisplayName(TextStyle.NARROW_STANDALONE, locale),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun DayCell(
    day: LocalDate,
    start: LocalDate?,
    end: LocalDate?,
    spoken: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val isEnd = day == start || day == end
    val isBetween = start != null && end != null && day > start && day < end
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(if (isBetween) RoundedCornerShape(0.dp) else CircleShape)
            .selectable(selected = isEnd || isBetween, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = spoken }
            .padding(vertical = 2.dp)
            .background(
                color = when {
                    isEnd -> scheme.primary
                    isBetween -> scheme.primaryContainer
                    else -> Color.Transparent
                },
                shape = if (isBetween) RoundedCornerShape(0.dp) else CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        FittedText(
            text = day.dayOfMonth.toString(),
            style = if (isEnd) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            color = if (isEnd) scheme.onPrimary else scheme.onSurface,
            textAlign = TextAlign.Center,
            // The number is already in what is spoken for the day. Kept apart from the days beside it.
            modifier = Modifier
                .padding(horizontal = 3.dp)
                .clearAndSetSemantics { }
        )
    }
}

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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.lanthoor.spendly.R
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
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale

private const val DAYS_PER_WEEK = 7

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
    var isOpen by remember { mutableStateOf(false) }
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
    var isOpen by remember { mutableStateOf(false) }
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
    var selected by remember { mutableStateOf(initial) }
    SpendlyDialog(
        title = formatPickerTitle(selected),
        onDismiss = onDismiss,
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
    var from by remember { mutableStateOf(start) }
    var to by remember { mutableStateOf(end) }
    val notSet = stringResource(R.string.label_not_set)
    SpendlySheet(
        title = stringResource(R.string.title_select_date_range),
        onDismiss = onDismiss,
        buttons = {
            SecondaryButton(stringResource(R.string.button_clear), onClear, Modifier.weight(1f))
            PrimaryButton(
                text = stringResource(R.string.button_apply),
                enabled = from != null,
                onClick = { from?.let { first -> onApply(first, to ?: first) } },
                modifier = Modifier.weight(1f)
            )
        }
    ) {
        Row(
            modifier = Modifier.padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            RangeEnd(stringResource(R.string.label_from), from?.let(::formatDate) ?: notSet, Modifier.weight(1f))
            RangeEnd(stringResource(R.string.label_to), to?.let(::formatDate) ?: notSet, Modifier.weight(1f))
        }
        MonthCalendar(
            start = from,
            end = to ?: from,
            onDayClick = { day ->
                val first = from
                if (first == null || to != null || day < first) {
                    from = day
                    to = null
                } else {
                    to = day
                }
            }
        )
    }
}

@Composable
private fun RangeEnd(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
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

/** One month of days. Days from [start] to [end] are highlighted. */
@Composable
fun MonthCalendar(
    start: LocalDate?,
    end: LocalDate?,
    onDayClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    var month by remember { mutableStateOf(YearMonth.from(end ?: start ?: LocalDate.now())) }
    val locale = LocalConfiguration.current.locales[0]
    val firstWeekday = remember(locale) { WeekFields.of(locale).firstDayOfWeek }
    Column(modifier) {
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
                color = MaterialTheme.colorScheme.onSurface
            )
            SpendlyIconButton(
                SpendlyIcons.Next,
                stringResource(R.string.cd_next_month),
                { month = month.plusMonths(1) }
            )
        }
        WeekdayLabels(firstWeekday, locale)
        val gridStart = month.atDay(1).with(TemporalAdjusters.previousOrSame(firstWeekday))
        generateSequence(gridStart) { it.plusWeeks(1) }
            .takeWhile { it <= month.atEndOfMonth() }
            .forEach { weekStart ->
                Row {
                    repeat(DAYS_PER_WEEK) { index ->
                        val day = weekStart.plusDays(index.toLong())
                        if (YearMonth.from(day) == month) {
                            DayCell(day, start, end, { onDayClick(day) }, Modifier.weight(1f))
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
    }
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
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val isEnd = day == start || day == end
    val isBetween = start != null && end != null && day > start && day < end
    val spoken = formatLongDay(day)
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
            textAlign = TextAlign.Center
        )
    }
}

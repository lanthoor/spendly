package dev.lanthoor.spendly.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.ui.format.formatMonthYear
import dev.lanthoor.spendly.core.ui.format.formatShortMonth
import java.time.YearMonth

private const val MONTHS_PER_ROW = 4
private const val MONTHS_PER_ROW_WHEN_SHORT = 6
private const val MONTHS_PER_YEAR = 12
private const val DISABLED_ALPHA = 0.38f

/** Lets someone jump to any month. */
@Composable
fun MonthPickerDialog(
    selectedYear: Int,
    selectedMonth: Int,
    onMonthSelected: (year: Int, month: Int) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    latest: YearMonth? = null
) {
    var year by rememberSaveable { mutableIntStateOf(selectedYear) }
    var month by rememberSaveable { mutableIntStateOf(selectedMonth) }

    // On a phone on its side, two rows of six show the whole year at once
    val perRow = if (isWindowShort()) MONTHS_PER_ROW_WHEN_SHORT else MONTHS_PER_ROW
    SpendlyDialog(
        title = stringResource(R.string.title_select_month),
        onDismiss = onDismiss,
        modifier = modifier,
        buttons = {
            QuietButton(stringResource(R.string.button_cancel), onDismiss)
            QuietButton(
                text = stringResource(R.string.button_ok),
                onClick = {
                    // Another year can leave a month chosen that is past the limit
                    val chosen = YearMonth.of(year, month)
                    val allowed = if (latest != null && chosen > latest) latest else chosen
                    onMonthSelected(allowed.year, allowed.monthValue)
                    onDismiss()
                }
            )
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SpendlyIconButton(SpendlyIcons.Previous, stringResource(R.string.cd_previous_year), { year-- })
            Text(year.toString(), style = MaterialTheme.typography.titleLarge)
            SpendlyIconButton(
                SpendlyIcons.Next,
                stringResource(R.string.cd_next_year),
                { year++ },
                enabled = latest == null || year < latest.year
            )
        }
        (1..MONTHS_PER_YEAR).chunked(perRow).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(if (perRow > MONTHS_PER_ROW) 4.dp else 8.dp)) {
                row.forEach { value ->
                    MonthCell(
                        month = YearMonth.of(year, value),
                        isSelected = value == month,
                        onClick = { month = value },
                        isEnabled = latest == null || YearMonth.of(year, value) <= latest,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthCell(
    month: YearMonth,
    isSelected: Boolean,
    onClick: () -> Unit,
    isEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    val spoken = formatMonthYear(month)
    Box(
        modifier = modifier
            .clip(shape)
            .selectable(selected = isSelected, enabled = isEnabled, role = Role.RadioButton, onClick = onClick)
            .alpha(if (isEnabled) 1f else DISABLED_ALPHA)
            .semantics { contentDescription = spoken }
            .heightIn(min = 52.dp)
            .padding(vertical = 4.dp)
            .background(if (isSelected) scheme.primary else scheme.surface, shape)
            .border(1.dp, if (isSelected) scheme.primary else scheme.outlineVariant, shape)
            .heightIn(min = 44.dp),
        contentAlignment = Alignment.Center
    ) {
        FittedText(
            text = formatShortMonth(month),
            style = MaterialTheme.typography.titleSmall,
            color = if (isSelected) scheme.onPrimary else scheme.onSurface,
            textAlign = TextAlign.Center,
            smallest = smallestLabel
        )
    }
}

/** The shown month as an outlined button, with arrows to the months beside it. */
@Composable
fun MonthBar(
    month: YearMonth,
    onChange: (YearMonth) -> Unit,
    modifier: Modifier = Modifier,
    /** The newest month that can be shown, when there is a limit. */
    latest: YearMonth? = null
) {
    var isPickerOpen by rememberSaveable { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    val name = formatMonthYear(month)
    val spoken = stringResource(R.string.cd_choose_month, name)
    val shape = RoundedCornerShape(24.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        SpendlyIconButton(
            SpendlyIcons.Previous,
            stringResource(R.string.cd_previous_month),
            { onChange(month.minusMonths(1)) }
        )
        Box(
            modifier = Modifier
                .weight(1f, fill = false)
                .clip(shape)
                .clickable(role = Role.Button) { isPickerOpen = true }
                .semantics(mergeDescendants = true) { contentDescription = spoken }
                .heightIn(min = 48.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .background(scheme.surface, shape)
                    .border(1.5.dp, scheme.outline, shape)
                    .padding(start = 14.dp, end = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(SpendlyIcons.Calendar, null, tint = scheme.primary, modifier = Modifier.size(20.dp))
                // With large text the year goes on a second line
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
        }
        SpendlyIconButton(
            SpendlyIcons.Next,
            stringResource(R.string.cd_next_month),
            { onChange(month.plusMonths(1)) },
            enabled = latest == null || month < latest
        )
    }

    if (isPickerOpen) {
        MonthPickerDialog(
            selectedYear = month.year,
            selectedMonth = month.monthValue,
            onMonthSelected = { year, value -> onChange(YearMonth.of(year, value)) },
            onDismiss = { isPickerOpen = false },
            latest = latest
        )
    }
}

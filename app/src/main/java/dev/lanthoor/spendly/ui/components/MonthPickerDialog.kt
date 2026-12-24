package dev.lanthoor.spendly.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
private const val MONTHS_PER_YEAR = 12

/** Lets someone jump to any month. */
@Composable
fun MonthPickerDialog(
    selectedYear: Int,
    selectedMonth: Int,
    onMonthSelected: (year: Int, month: Int) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var year by rememberSaveable { mutableIntStateOf(selectedYear) }
    var month by rememberSaveable { mutableIntStateOf(selectedMonth) }

    SpendlyDialog(
        title = stringResource(R.string.title_select_month),
        onDismiss = onDismiss,
        modifier = modifier,
        buttons = {
            QuietButton(stringResource(R.string.button_cancel), onDismiss)
            QuietButton(
                text = stringResource(R.string.button_ok),
                onClick = {
                    onMonthSelected(year, month)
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
            SpendlyIconButton(SpendlyIcons.Next, stringResource(R.string.cd_next_year), { year++ })
        }
        (1..MONTHS_PER_YEAR).chunked(MONTHS_PER_ROW).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { value ->
                    MonthCell(
                        month = YearMonth.of(year, value),
                        isSelected = value == month,
                        onClick = { month = value },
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
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    val spoken = formatMonthYear(month)
    Box(
        modifier = modifier
            .clip(shape)
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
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
            textAlign = TextAlign.Center
        )
    }
}

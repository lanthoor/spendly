package dev.lanthoor.spendly.ui.screens.transactions.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.ui.format.formatRupees
import dev.lanthoor.spendly.ui.components.CardShape
import dev.lanthoor.spendly.ui.components.FittedText
import dev.lanthoor.spendly.ui.components.NoticeCard
import dev.lanthoor.spendly.ui.components.PrimaryButton
import dev.lanthoor.spendly.ui.components.QuietButton
import dev.lanthoor.spendly.ui.components.SpendlyIcons
import dev.lanthoor.spendly.ui.components.WordsAndAmount
import dev.lanthoor.spendly.ui.theme.spendlyColors
import kotlinx.coroutines.delay

/** Heads the transactions read from bank SMS that nobody has checked yet. */
@Composable
fun SmsReviewHeader(count: Int, onConfirmAll: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.spendlyColors
    // With large text the button drops below the words
    FlowRow(
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.padding(end = 8.dp).semantics(mergeDescendants = true) { heading() },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(SpendlyIcons.Sms, null, tint = colors.noticeTitle, modifier = Modifier.size(17.dp))
            Column {
                Text(
                    text = stringResource(R.string.title_new_from_sms),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = pluralStringResource(R.plurals.sms_to_check, count, count),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (count > 1) PrimaryButton(stringResource(R.string.button_all_look_right), onConfirmAll)
    }
}

/** One transaction to check. */
@Composable
fun SmsReviewRow(
    title: String,
    amount: Long,
    isIncome: Boolean,
    details: String,
    onConfirm: () -> Unit,
    onChange: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.spendlyColors
    val spokenAmount = amountWords(amount, isIncome)

    // Says which transaction a button is for, as every row has the same three. A screen reader
    // reads this and then the button's own words.
    val rowName = stringResource(R.string.cd_sms_row, title, spokenAmount)
    val named = Modifier.semantics { contentDescription = rowName }

    NoticeCard(modifier) {
        WordsAndAmount(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            FittedText(
                text = spokenAmount,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = if (isIncome) colors.positive else MaterialTheme.colorScheme.onSurface
            )
        }
        Text(details, style = MaterialTheme.typography.bodySmall, color = colors.noticeBody)
        FlowRow(
            modifier = Modifier.padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val looksRight = stringResource(R.string.button_looks_right)
            PrimaryButton(looksRight, onConfirm, named)
            val change = stringResource(R.string.button_change)
            OutlinedButton(
                onClick = onChange,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, colors.noticeOutline),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.noticeButton),
                modifier = named.heightIn(min = 48.dp)
            ) {
                Text(change, style = MaterialTheme.typography.labelLarge)
            }
            val skip = stringResource(R.string.button_skip)
            TextButton(
                onClick = onSkip,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = colors.noticeButton),
                modifier = named.heightIn(min = 48.dp)
            ) {
                Text(skip, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun amountWords(amount: Long, isIncome: Boolean): String = if (isIncome) {
    stringResource(R.string.amount_received, formatRupees(amount))
} else {
    formatRupees(amount)
}

/**
 * Says whether a tap may count. The next row takes the place of a checked one at once, so for a
 * moment after [rows] changes a second quick tap must not reach it.
 */
@Composable
fun rememberTapGuard(rows: Any): () -> Boolean {
    var settled by remember { mutableStateOf(rows) }
    val latest by rememberUpdatedState(rows)
    val doubleTapMillis = LocalViewConfiguration.current.doubleTapTimeoutMillis
    LaunchedEffect(rows) {
        if (settled != rows) {
            delay(doubleTapMillis)
            settled = rows
        }
    }
    return remember { { settled == latest } }
}

/** Shown once nothing is left to check, so a slip can be taken back. */
@Composable
fun SmsReviewFinishedCard(
    skipped: Int,
    onUndo: () -> Unit,
    onReviewSkipped: () -> Unit,
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primaryContainer, CardShape)
            .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.End,
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (skipped > 0) {
                pluralStringResource(R.plurals.sms_skipped, skipped, skipped)
            } else {
                stringResource(R.string.msg_all_sms_checked)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.weight(1f)
        )
        if (skipped > 0) QuietButton(stringResource(R.string.button_review_skipped), onReviewSkipped)
        QuietButton(stringResource(R.string.button_undo), onUndo)
    }
}

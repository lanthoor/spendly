package dev.lanthoor.spendly.ui.screens.transactions.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.ui.format.formatRupees
import dev.lanthoor.spendly.ui.components.CardShape
import dev.lanthoor.spendly.ui.components.NoticeCard
import dev.lanthoor.spendly.ui.components.PrimaryButton
import dev.lanthoor.spendly.ui.components.QuietButton
import dev.lanthoor.spendly.ui.components.SpendlyIcons
import dev.lanthoor.spendly.ui.theme.spendlyColors
import kotlinx.coroutines.delay

/** Asks someone to check a transaction that was read from a bank SMS. */
@Composable
fun SmsReviewCard(
    id: String,
    title: String,
    amount: Long,
    isIncome: Boolean,
    details: String,
    position: Int,
    total: Int,
    onConfirm: () -> Unit,
    onChange: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.spendlyColors
    // The next transaction takes this one's place at once, so a second quick tap must not reach it
    var settled by remember { mutableStateOf(id) }
    val doubleTapMillis = LocalViewConfiguration.current.doubleTapTimeoutMillis
    LaunchedEffect(id) {
        if (settled != id) {
            delay(doubleTapMillis)
            settled = id
        }
    }
    NoticeCard(modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(SpendlyIcons.Sms, null, tint = colors.noticeTitle, modifier = Modifier.size(17.dp))
            Text(
                text = stringResource(R.string.title_new_from_sms),
                style = MaterialTheme.typography.labelMedium,
                color = colors.noticeTitle,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = stringResource(R.string.position_of_total, position, total),
                style = MaterialTheme.typography.bodySmall,
                color = colors.noticeTitle
            )
        }
        Row(
            modifier = Modifier
                .padding(top = 8.dp)
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = if (isIncome) {
                    stringResource(R.string.amount_received, formatRupees(amount))
                } else {
                    formatRupees(amount)
                },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = if (isIncome) colors.positive else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
        Text(details, style = MaterialTheme.typography.bodySmall, color = colors.noticeBody)
        Row(
            modifier = Modifier.padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PrimaryButton(
                stringResource(R.string.button_looks_right),
                { if (settled == id) onConfirm() },
                Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = { if (settled == id) onChange() },
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, colors.noticeOutline),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.noticeButton),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.button_change), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** Shown once the last SMS transaction is checked, so a slip can be taken back. */
@Composable
fun SmsReviewFinishedCard(onUndo: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primaryContainer, CardShape)
            .padding(start = 16.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.msg_all_sms_checked),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.weight(1f)
        )
        QuietButton(stringResource(R.string.button_undo), onUndo)
    }
}

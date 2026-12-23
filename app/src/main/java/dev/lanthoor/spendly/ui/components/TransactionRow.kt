package dev.lanthoor.spendly.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.ui.format.formatRupees
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.ui.theme.spendlyColors

/** One expense or income in a list. */
@Composable
fun TransactionRow(
    title: String,
    subtitle: String,
    amount: Long,
    isIncome: Boolean,
    category: Category?,
    modifier: Modifier = Modifier,
    isFromSms: Boolean = false,
    horizontalPadding: Dp = 0.dp,
    onClick: (() -> Unit)? = null
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                }
            )
            .heightIn(min = 56.dp)
            .padding(horizontal = horizontalPadding, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CategoryTile(category)
        Column(Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isFromSms) {
                    Icon(
                        imageVector = SpendlyIcons.Sms,
                        contentDescription = stringResource(R.string.cd_from_sms),
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        Text(
            text = if (isIncome) {
                stringResource(R.string.amount_received, formatRupees(amount))
            } else {
                formatRupees(amount)
            },
            style = MaterialTheme.typography.labelLarge,
            color = if (isIncome) MaterialTheme.spendlyColors.positive else scheme.onSurface,
            maxLines = 1,
            softWrap = false
        )
    }
}

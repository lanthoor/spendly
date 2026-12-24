package dev.lanthoor.spendly.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.domain.model.Account
import dev.lanthoor.spendly.domain.model.Category

private const val GRID_COLUMNS = 4
private val GridTileShape = RoundedCornerShape(18.dp)

/** Lays tiles out in rows of four. */
@Composable
fun <T> TileGrid(items: List<T>, modifier: Modifier = Modifier, tile: @Composable (T, Modifier) -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(GRID_COLUMNS).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { tile(it, Modifier.weight(1f)) }
                repeat(GRID_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
fun GridTile(
    text: String,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconColor: Color = MaterialTheme.colorScheme.primary,
    surface: FieldSurface = FieldSurface.PAGE
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .clip(GridTileShape)
            .background(if (isSelected) scheme.primaryContainer else fieldColor(surface))
            .border(2.dp, if (isSelected) scheme.primary else Color.Transparent, GridTileShape)
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 74.dp)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isSelected) scheme.primary else iconColor,
            modifier = Modifier.size(22.dp)
        )
        FittedText(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = scheme.onSurface,
            textAlign = TextAlign.Center,
            smallest = SMALLEST_LABEL
        )
    }
}

@Composable
fun CategorySheet(
    categories: List<Category>,
    selectedId: Long?,
    onPick: (Category) -> Unit,
    onDismiss: () -> Unit
) {
    SpendlySheet(title = stringResource(R.string.label_category), onDismiss = onDismiss) {
        TileGrid(categories) { category, modifier ->
            GridTile(
                text = category.name,
                icon = IconMapper.getIcon(category.icon),
                isSelected = category.id == selectedId,
                onClick = { onPick(category) },
                iconColor = categoryColor(category),
                surface = FieldSurface.SHEET,
                modifier = modifier
            )
        }
    }
}

@Composable
fun AccountSheet(
    accounts: List<Account>,
    selectedId: Long?,
    onPick: (Account) -> Unit,
    onDismiss: () -> Unit
) {
    SpendlySheet(title = stringResource(R.string.label_account), onDismiss = onDismiss) {
        accounts.forEach { account ->
            OptionRow(
                title = account.name,
                subtitle = if (account.id == Account.DEFAULT_ACCOUNT_ID) {
                    stringResource(R.string.label_default)
                } else {
                    account.type.label()
                },
                isSelected = account.id == selectedId,
                onClick = { onPick(account) },
                leading = { AccountTile(account, size = 36.dp) }
            )
        }
    }
}

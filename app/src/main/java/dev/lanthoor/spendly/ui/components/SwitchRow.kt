package dev.lanthoor.spendly.ui.components

import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import dev.lanthoor.spendly.ui.theme.spendlyColors

/** A setting that is on or off. The whole row can be tapped. */
@Composable
fun SwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isOn: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    ListRow(
        title = title,
        subtitle = subtitle,
        leading = { IconTile(icon) },
        modifier = modifier.toggleable(value = isOn, role = Role.Switch, onValueChange = onChange),
        trailing = {
            Switch(
                checked = isOn,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = scheme.primary,
                    checkedThumbColor = scheme.onPrimary,
                    uncheckedTrackColor = MaterialTheme.spendlyColors.track,
                    uncheckedThumbColor = scheme.onSurfaceVariant,
                    uncheckedBorderColor = Color.Transparent
                )
            )
        }
    )
}

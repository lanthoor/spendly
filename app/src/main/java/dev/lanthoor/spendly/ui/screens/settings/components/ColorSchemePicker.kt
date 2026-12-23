package dev.lanthoor.spendly.ui.screens.settings.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.model.preferences.AppColorScheme
import dev.lanthoor.spendly.ui.components.SectionLabel
import dev.lanthoor.spendly.ui.components.SpendlyIcons
import dev.lanthoor.spendly.ui.components.label
import dev.lanthoor.spendly.ui.theme.isDark
import dev.lanthoor.spendly.ui.theme.palette

private val RingShape = RoundedCornerShape(17.dp)
private val SwatchShape = RoundedCornerShape(13.dp)

/** One button per colour scheme, split into its two colours. The name of the chosen one is on the right. */
@Composable
fun ColorSchemePicker(selected: AppColorScheme, onSelect: (AppColorScheme) -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.Bottom) {
            SectionLabel(stringResource(R.string.label_colour_scheme), Modifier.weight(1f))
            Text(
                text = selected.label(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp, end = 4.dp, bottom = 8.dp)
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AppColorScheme.entries.forEach { scheme ->
                SplitButton(scheme, scheme == selected, { onSelect(scheme) }, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SplitButton(
    scheme: AppColorScheme,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val name = scheme.label()
    Box(
        modifier = modifier
            .height(56.dp)
            .clip(RingShape)
            .border(2.5.dp, if (isSelected) colors.primary else Color.Transparent, RingShape)
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = name }
            .padding(5.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            Modifier
                .fillMaxSize()
                .clip(SwatchShape)
                // Keeps the deep colours apart from a dark page
                .border(1.dp, if (colors.isDark) colors.outline else Color.Transparent, SwatchShape)
        ) {
            listOf(scheme.palette.brand, scheme.palette.accent).forEach { color ->
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(color)
                )
            }
        }
        if (isSelected) {
            Icon(
                imageVector = SpendlyIcons.Check,
                contentDescription = null,
                tint = colors.onSurface,
                modifier = Modifier
                    .size(24.dp)
                    .background(colors.surface, CircleShape)
                    .padding(5.dp)
            )
        }
    }
}

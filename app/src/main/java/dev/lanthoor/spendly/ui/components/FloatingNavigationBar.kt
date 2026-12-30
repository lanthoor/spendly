package dev.lanthoor.spendly.ui.components

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.lanthoor.spendly.R

private val BarHeight = 58.dp
private val BarShape = RoundedCornerShape(29.dp)
private val LabelGap = 5.dp
private const val FADE_SOLID_FROM = 0.62f

/** The four main screens, in bar order. */
enum class MainDestination(@param:StringRes val label: Int) {
    DASHBOARD(R.string.nav_dashboard),
    TRANSACTIONS(R.string.nav_transactions),
    ANALYTICS(R.string.nav_analytics),
    SETTINGS(R.string.nav_settings);

    val icon: ImageVector
        get() = when (this) {
            DASHBOARD -> SpendlyIcons.Dashboard
            TRANSACTIONS -> SpendlyIcons.Transactions
            ANALYTICS -> SpendlyIcons.Analytics
            SETTINGS -> SpendlyIcons.Settings
        }
}

/** Room a scrolling screen leaves at the bottom, so its last item can clear the floating bar. */
@Composable
fun floatingBarPadding(): PaddingValues {
    val system = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return PaddingValues(bottom = system + 92.dp)
}

/** Floating pill with the four main screens and the round Add button beside it. */
@Composable
fun FloatingNavigationBar(
    current: MainDestination,
    onSelect: (MainDestination) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0f to scheme.background.copy(alpha = 0f),
                    FADE_SOLID_FROM to scheme.background
                )
            )
            .padding(top = 22.dp)
            .navigationBarsPadding(),
        contentAlignment = Alignment.BottomCenter
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(BarHeight)
                    .shadow(8.dp, BarShape, clip = false)
                    .background(scheme.surface, BarShape)
                    .padding(horizontal = 3.dp)
                    .selectableGroup(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MainDestination.entries.forEach { destination ->
                    BarItem(
                        destination = destination,
                        isCurrent = destination == current,
                        onClick = { onSelect(destination) },
                        // Measured last, so a long label shrinks instead of squeezing the other icons
                        modifier = if (destination == current) Modifier.weight(1f, fill = false) else Modifier
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(BarHeight)
                    .shadow(8.dp, CircleShape, clip = false)
                    .clip(CircleShape)
                    .background(scheme.tertiary)
                    .clickable(role = Role.Button, onClick = onAdd),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = SpendlyIcons.Add,
                    contentDescription = stringResource(R.string.cd_add_transaction),
                    tint = scheme.onTertiary,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

@Composable
private fun BarItem(
    destination: MainDestination,
    isCurrent: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val label = stringResource(destination.label)
    val background by animateColorAsState(
        if (isCurrent) scheme.primary else Color.Transparent,
        label = "tab background"
    )
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .selectable(selected = isCurrent, role = Role.Tab, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = label }
            .heightIn(min = 48.dp)
            // The others are this much wider than their 44dp pill, to make 48dp
            .padding(horizontal = if (isCurrent) 0.dp else 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .height(44.dp)
                .background(background, RoundedCornerShape(22.dp))
                .padding(horizontal = if (isCurrent) 10.dp else 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = destination.icon,
                contentDescription = null,
                tint = if (isCurrent) scheme.onPrimary else scheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            AnimatedVisibility(
                visible = isCurrent,
                enter = fadeIn() + expandHorizontally(),
                exit = fadeOut() + shrinkHorizontally()
            ) {
                FittedText(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onPrimary,
                    smallest = SMALLEST_LABEL,
                    modifier = Modifier
                        .onlyWhereWhole(label, MaterialTheme.typography.labelMedium.copy(fontSize = SMALLEST_LABEL))
                        .padding(start = LabelGap)
                )
            }
        }
    }
}

/**
 * Leaves [label] out where not even its smallest size fits, as half a word says less than the icon
 * alone. The tab is still named for screen readers.
 */
@Composable
private fun Modifier.onlyWhereWhole(label: String, smallest: TextStyle): Modifier {
    val measurer = rememberTextMeasurer()
    val needed = measurer.measure(label, smallest, softWrap = false).size.width
    return layout { measurable, constraints ->
        if (constraints.maxWidth < needed + LabelGap.roundToPx()) {
            layout(0, 0) {}
        } else {
            val placeable = measurable.measure(constraints)
            layout(placeable.width, placeable.height) { placeable.placeRelative(0, 0) }
        }
    }
}

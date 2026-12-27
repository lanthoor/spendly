package dev.lanthoor.spendly.ui.screens.analytics.components.canvas

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.dp

/** The chosen month's amounts, beside the point that was tapped. A tap on them puts them away. */
@Composable
internal fun LineChartTooltip(
    month: String,
    amounts: List<String>,
    at: Offset,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Layout(
        modifier = modifier,
        content = {
            Card(
                modifier = Modifier.pointerInput(Unit) { detectTapGestures { onDismiss() } },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Text(month, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                    amounts.forEach {
                        Text(it.replace("−", "−\u2060"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    ) { measurables, constraints ->
        val card = measurables.first().measure(constraints.copy(minWidth = 0, minHeight = 0, maxHeight = Int.MAX_VALUE))
        layout(constraints.maxWidth, constraints.maxHeight) {
            card.place(tooltipPosition(at, card.width, card.height, constraints.maxWidth, 12.dp.roundToPx()))
        }
    }
}

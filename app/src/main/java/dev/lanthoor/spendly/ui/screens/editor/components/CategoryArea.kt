package dev.lanthoor.spendly.ui.screens.editor.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.dp
import dev.lanthoor.spendly.core.model.finance.TransactionType
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.ui.components.GridTile
import dev.lanthoor.spendly.ui.components.IconMapper
import dev.lanthoor.spendly.ui.components.TileGrid
import dev.lanthoor.spendly.ui.components.categoryColor

/** A row and a half of tiles, so it is clear that there are more below. */
private val SmallestCategoryHeight = 124.dp
private val FadeHeight = 32.dp

/**
 * Puts [categories] between [top] and [bottom] and gives it the height they leave, where it scrolls by
 * itself. When that is too little, on small screens or with large text, everything scrolls together.
 */
@Composable
internal fun CategoryLayout(
    top: @Composable () -> Unit,
    categories: @Composable () -> Unit,
    bottom: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier) {
        val screen = constraints.maxHeight
        Layout(
            contents = listOf(top, categories, bottom),
            modifier = Modifier.verticalScroll(rememberScrollState())
        ) { (topParts, categoryParts, bottomParts), constraints ->
            val loose = constraints.copy(minHeight = 0)
            val above = topParts.map { it.measure(loose) }
            val below = bottomParts.map { it.measure(loose) }
            val left = screen - above.sumOf { it.height } - below.sumOf { it.height }
            val room = maxOf(left, SmallestCategoryHeight.roundToPx())
            val middle = categoryParts.map { it.measure(loose.copy(maxHeight = room)) }
            val parts = above + middle + below
            layout(constraints.maxWidth, parts.sumOf { it.height }) {
                var y = 0
                parts.forEach {
                    it.placeRelative(0, y)
                    y += it.height
                }
            }
        }
    }
}

/**
 * Every category for [type], as tiles in an area that scrolls and fades where there is more to see.
 * Without [scrollsItself] it takes the height of all of them, to scroll with what is around it.
 */
@Composable
internal fun CategoryTiles(
    type: TransactionType,
    categories: List<Category>,
    selectedId: Long?,
    onPick: (Category) -> Unit,
    scrollsItself: Boolean = true
) {
    // Each type starts at its first row
    key(type) {
        val scroll = rememberScrollState()
        Column(
            if (scrollsItself) {
                Modifier
                    .fadeWhereMore(scroll, MaterialTheme.colorScheme.background)
                    .verticalScroll(scroll)
            } else {
                Modifier
            }
        ) {
            TileGrid(categories) { category, modifier ->
                GridTile(
                    text = category.name,
                    icon = IconMapper.getIcon(category.icon),
                    iconColor = categoryColor(category),
                    isSelected = category.id == selectedId,
                    onClick = { onPick(category) },
                    modifier = modifier
                )
            }
        }
    }
}

private fun Modifier.fadeWhereMore(scroll: ScrollState, background: Color): Modifier = drawWithContent {
    drawContent()
    val clear = background.copy(alpha = 0f)
    val fade = FadeHeight.toPx()
    val height = Size(size.width, fade)
    if (scroll.canScrollBackward) {
        drawRect(Brush.verticalGradient(listOf(background, clear), 0f, fade), size = height)
    }
    if (scroll.canScrollForward) {
        val start = size.height - fade
        drawRect(Brush.verticalGradient(listOf(clear, background), start, size.height), Offset(0f, start), height)
    }
}

package dev.lanthoor.spendly.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent

/**
 * Keeps [content] in place but draws only the background while [isHidden]. The lock screen has a window of
 * its own, which can come a moment later, so without this a locked app would show until then.
 */
@Composable
fun HiddenWhile(isHidden: Boolean, content: @Composable () -> Unit) {
    val background = MaterialTheme.colorScheme.background
    Box(if (isHidden) Modifier.drawWithContent { drawRect(background) } else Modifier) { content() }
}

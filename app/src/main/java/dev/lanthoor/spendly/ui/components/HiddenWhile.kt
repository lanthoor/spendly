package dev.lanthoor.spendly.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent

/**
 * True inside hidden content. A sheet, dialog or camera has a window of its own, which would sit on top of
 * the lock screen, so none is shown while this is true.
 */
val LocalIsHidden = compositionLocalOf { false }

/**
 * Keeps [content] in place but draws only the background while [isHidden]. The lock screen has a window of
 * its own, which can come a moment later, so without this a locked app would show until then.
 */
@Composable
fun HiddenWhile(isHidden: Boolean, content: @Composable () -> Unit) {
    val background = MaterialTheme.colorScheme.background
    Box(if (isHidden) Modifier.drawWithContent { drawRect(background) } else Modifier) {
        CompositionLocalProvider(LocalIsHidden provides isHidden) { content() }
    }
}

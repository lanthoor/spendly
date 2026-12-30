package dev.lanthoor.spendly.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity

/** How things are brought into view where no bar is in the way. */
@OptIn(ExperimentalFoundationApi::class)
private val LocalUsualSpec = compositionLocalOf<BringIntoViewSpec?> { null }

/**
 * Goes around a list that runs under the floating bar. A row reached with a keyboard or a screen
 * reader is then scrolled clear of the bar, rather than counting as in view while it is behind it.
 * Popups and anything scrolling sideways inside need [WithoutFloatingBar].
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
@NonRestartableComposable
fun ClearOfFloatingBar(content: @Composable () -> Unit) {
    val covered = with(LocalDensity.current) { floatingBarPadding().calculateBottomPadding().toPx() }
    val usual = LocalBringIntoViewSpec.current
    val spec = remember(covered, usual) {
        object : BringIntoViewSpec {
            override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float) =
                usual.calculateScrollDistance(offset, size, containerSize - covered)
        }
    }
    CompositionLocalProvider(LocalBringIntoViewSpec provides spec, LocalUsualSpec provides usual, content = content)
}

/** For what the bar does not cover: popups, and rows that scroll sideways, as the bar only takes height. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
@NonRestartableComposable
fun WithoutFloatingBar(content: @Composable () -> Unit) {
    val usual = LocalUsualSpec.current ?: LocalBringIntoViewSpec.current
    CompositionLocalProvider(LocalBringIntoViewSpec provides usual, content = content)
}

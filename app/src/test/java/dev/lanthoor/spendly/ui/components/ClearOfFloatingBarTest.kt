package dev.lanthoor.spendly.ui.components

import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import dev.lanthoor.spendly.testing.ScreenTest
import org.junit.Assert.assertTrue
import org.junit.Test

class ClearOfFloatingBarTest : ScreenTest() {

    @Composable
    private fun Cell(name: String) = Box(
        Modifier
            .size(100.dp)
            .testTag(name)
            .focusable()
    )

    private fun focus(name: String) {
        compose.onNodeWithTag(name).performSemanticsAction(SemanticsActions.RequestFocus)
        compose.waitForIdle()
    }

    @Test
    fun aRowBehindTheBar_isScrolledClearOfIt_whenFocused() {
        show {
            ClearOfFloatingBar {
                Column(
                    Modifier
                        .size(100.dp, 300.dp)
                        .testTag("list")
                        .verticalScroll(rememberScrollState())
                ) {
                    repeat(6) { Cell("row $it") }
                }
            }
        }

        // The third row ends at the foot of the list, which the bar covers
        focus("row 2")

        val list = compose.onNodeWithTag("list").getBoundsInRoot()
        val row = compose.onNodeWithTag("row 2").getBoundsInRoot()
        assertTrue("${row.bottom} in $list", row.bottom.value <= list.bottom.value - 92f + 1f)
    }

    @Test
    fun somethingWithoutFloatingBar_usesItsWholeWidth() {
        show {
            ClearOfFloatingBar {
                WithoutFloatingBar {
                    Row(
                        Modifier
                            .size(300.dp, 100.dp)
                            .testTag("chips")
                            .horizontalScroll(rememberScrollState())
                    ) {
                        repeat(6) { Cell("chip $it") }
                    }
                }
            }
        }

        // Already in full view, so it stays where it is
        focus("chip 2")

        val first = compose.onNodeWithTag("chip 0").getBoundsInRoot()
        val chips = compose.onNodeWithTag("chips").getBoundsInRoot()
        assertTrue("${first.left} in $chips", first.left == chips.left)
    }
}

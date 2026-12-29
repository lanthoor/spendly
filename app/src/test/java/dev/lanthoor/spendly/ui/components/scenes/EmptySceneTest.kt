package dev.lanthoor.spendly.ui.components.scenes

import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.testing.ScreenTest
import dev.lanthoor.spendly.ui.components.EmptyState
import dev.lanthoor.spendly.ui.components.LoadFailedState
import dev.lanthoor.spendly.ui.components.PrimaryButton
import org.junit.Assert.assertEquals
import org.junit.Test

class EmptySceneTest : ScreenTest() {

    private val descriptions = listOf(
        R.string.cd_scene_nap,
        R.string.cd_scene_juggle,
        R.string.cd_scene_kite,
        R.string.cd_scene_hide_and_seek,
        R.string.cd_scene_seesaw,
        R.string.cd_scene_umbrella,
        R.string.cd_scene_board_game,
        R.string.cd_scene_carrot_tower
    ).map { text(it) }

    private fun openPage(height: Int) = show {
        DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(360.dp, height.dp))) {
            EmptyState(title = "Nothing here", description = "Add something.") {
                PrimaryButton("Add", {})
            }
        }
    }

    @Test
    fun anEmptyPage_hasOneSceneWithItsDescription() {
        openPage(height = 640)

        sees("Nothing here", "Add")
        compose.waitForIdle()
        assertEquals(1, descriptions.sumOf { compose.onAllNodes(hasContentDescription(it)).fetchSemanticsNodes().size })
    }

    @Test
    fun aShortPage_keepsTheWordsAndDropsThePicture() {
        openPage(height = 260)

        sees("Nothing here", "Add")
        doesNotSee(*descriptions.toTypedArray())
    }

    @Test
    fun aPageThatFailed_hasNoAnimals() {
        show { LoadFailedState("Couldn’t load", onRetry = {}) }

        sees("Couldn’t load", text(R.string.button_try_again))
        doesNotSee(*descriptions.toTypedArray())
    }
}

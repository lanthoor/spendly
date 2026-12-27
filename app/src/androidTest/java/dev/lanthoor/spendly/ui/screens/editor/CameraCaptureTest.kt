package dev.lanthoor.spendly.ui.screens.editor

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.net.toFile
import androidx.test.platform.app.InstrumentationRegistry
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.ui.screens.editor.components.CameraCapture
import dev.lanthoor.spendly.ui.screens.editor.components.CameraMessage
import dev.lanthoor.spendly.ui.theme.SpendlyTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Uses the phone's real camera, so it is skipped on phones without one. */
class CameraCaptureTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext

    @get:Rule
    val compose = createComposeRule()

    @Before
    fun allowCamera() {
        assumeTrue(app.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY))
        instrumentation.uiAutomation.grantRuntimePermission(app.packageName, Manifest.permission.CAMERA)
    }

    @Test
    fun aPhotoIsTakenAndHandedOver() {
        var photo: Uri? = null
        compose.setContent { SpendlyTheme { CameraCapture({ photo = it }, {}, {}) } }
        compose.onNodeWithText(app.getString(R.string.hint_fit_receipt)).assertIsDisplayed()

        // The camera needs a moment after the screen opens. Until then a photo fails and can be tried again.
        val shutter = compose.onNodeWithContentDescription(app.getString(R.string.cd_capture))
        compose.waitUntil(30_000) {
            if (photo == null) runCatching { shutter.assertIsEnabled().performClick() }
            photo != null
        }

        val file = photo!!.toFile()
        assertTrue(file.length() > 0)
        file.delete()
    }

    @Test
    fun anError_isSpoken_andTheHintIsNot() {
        var error by mutableStateOf<Int?>(null)
        compose.setContent { SpendlyTheme { CameraMessage(error) } }
        val isSpoken = SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion)
        compose.onNode(isSpoken).assertDoesNotExist()

        error = R.string.error_take_photo
        compose.waitForIdle()
        compose.onNode(isSpoken).assert(hasText(app.getString(R.string.error_take_photo)))
    }

    @Test
    fun aFileCanBeChosenInstead() {
        var chosen = 0
        compose.setContent { SpendlyTheme { CameraCapture({}, {}, { chosen++ }) } }
        compose.onNodeWithText(app.getString(R.string.choose_from_files)).assertIsDisplayed().performClick()
        assertEquals(1, chosen)
    }

    @Test
    fun itCanBeClosedWithoutAPhoto() {
        var closed = 0
        compose.setContent { SpendlyTheme { CameraCapture({}, { closed++ }, {}) } }
        compose.onNodeWithContentDescription(app.getString(R.string.cd_cancel)).performClick()
        assertEquals(1, closed)
    }
}

package dev.lanthoor.spendly.ui.components

import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import dev.lanthoor.spendly.testing.ScreenTest
import org.junit.Test

class HiddenWhileTest : ScreenTest() {
    @Test
    fun aSheetOrDialog_isNotShownWhileTheScreenIsHidden() {
        val isHidden = mutableStateOf(true)
        show {
            HiddenWhile(isHidden.value) {
                SpendlySheet(title = "Half-filled sheet", onDismiss = {}) { Text("In the sheet") }
                SpendlyDialog(title = "Open dialog", onDismiss = {}, buttons = {})
            }
        }
        doesNotSee("Half-filled sheet", "In the sheet", "Open dialog")

        compose.runOnIdle { isHidden.value = false }

        sees("Half-filled sheet", "In the sheet", "Open dialog")
    }
}

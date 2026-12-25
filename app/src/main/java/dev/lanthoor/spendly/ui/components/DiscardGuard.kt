package dev.lanthoor.spendly.ui.components

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Stands between a form and leaving it, so that nothing typed is dropped without a yes. */
class DiscardGuard(
    private val isChanged: () -> Boolean,
    private val close: () -> Unit,
    /** Whether the question is open, kept by the screen so it stays when the phone's theme or size changes. */
    asking: MutableState<Boolean> = mutableStateOf(false)
) {
    var isAsking by asking
        private set

    val hasChanges: Boolean get() = isChanged()

    /** True when the form can go now. Otherwise the question opens and the form stays. */
    fun mayClose(): Boolean {
        if (hasChanges) isAsking = true
        return !hasChanges
    }

    fun leave() {
        if (mayClose()) close()
    }

    fun keepEditing() {
        isAsking = false
    }

    fun discard() {
        isAsking = false
        close()
    }
}

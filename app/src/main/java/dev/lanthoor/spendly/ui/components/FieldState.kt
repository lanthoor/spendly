package dev.lanthoor.spendly.ui.components

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow

/**
 * The state of a text field whose text is held elsewhere, in a form or a view model. What is typed
 * goes to [onValueChange], and a [value] that did not come from the field replaces its text.
 * The holder is what keeps the text across a turn of the phone, so the state is not saved here.
 */
@Composable
fun rememberFieldState(value: String, onValueChange: (String) -> Unit): TextFieldState {
    val state = remember { TextFieldState(value) }
    val sync = remember { FieldSync(value) }
    val report by rememberUpdatedState(onValueChange)
    LaunchedEffect(value) {
        if (sync.replaces(value)) state.setTextAndPlaceCursorAtEnd(value)
    }
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect { if (sync.isNew(it)) report(it) }
    }
    return state
}

/**
 * Tells an edit apart from its own echo. A holder can be a few letters behind the typing, and
 * what it says then must not undo the letters typed since.
 */
internal class FieldSync(private var agreed: String) {
    private val sent = ArrayDeque<String>()

    /** Whether [text], now in the field, still has to be told to the holder. */
    fun isNew(text: String): Boolean {
        if (text == (sent.lastOrNull() ?: agreed)) return false
        sent.addLast(text)
        return true
    }

    /** Whether [value], now held, has to replace the text in the field. */
    fun replaces(value: String): Boolean {
        val echo = sent.indexOf(value)
        if (echo >= 0) {
            repeat(echo + 1) { agreed = sent.removeFirst() }
            return false
        }
        if (value == agreed) return false
        sent.clear()
        agreed = value
        return true
    }
}

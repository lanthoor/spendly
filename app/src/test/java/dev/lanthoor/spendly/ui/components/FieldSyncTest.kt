package dev.lanthoor.spendly.ui.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FieldSyncTest {

    private val sync = FieldSync("1")

    @Test
    fun typingIsToldOnce_andItsEchoChangesNothing() {
        assertTrue(sync.isNew("12"))
        assertFalse(sync.isNew("12"))
        assertFalse(sync.replaces("12"))
        assertFalse(sync.replaces("12"))
    }

    @Test
    fun aHolderBehindTheTyping_doesNotUndoIt() {
        sync.isNew("12")
        sync.isNew("123")

        assertFalse(sync.replaces("12"))
        assertFalse(sync.replaces("123"))
    }

    @Test
    fun aValueFromElsewhere_replacesTheText_andIsNotToldBack() {
        sync.isNew("12")

        assertTrue(sync.replaces(""))
        assertFalse(sync.isNew(""))
    }
}

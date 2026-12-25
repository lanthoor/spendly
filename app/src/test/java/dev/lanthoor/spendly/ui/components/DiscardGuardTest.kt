package dev.lanthoor.spendly.ui.components

import androidx.compose.runtime.mutableStateOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiscardGuardTest {
    private var changed = false
    private var closed = 0
    private val guard = DiscardGuard({ changed }, { closed++ })

    @Test
    fun `an untouched form closes without a question`() {
        assertFalse(guard.hasChanges)
        assertTrue(guard.mayClose())
        guard.leave()

        assertFalse(guard.isAsking)
        assertEquals(1, closed)
    }

    @Test
    fun `a changed form asks and stays`() {
        changed = true

        assertTrue(guard.hasChanges)
        assertFalse(guard.mayClose())
        guard.leave()

        assertTrue(guard.isAsking)
        assertEquals(0, closed)
    }

    @Test
    fun `keeping on editing closes the question only`() {
        changed = true
        guard.leave()

        guard.keepEditing()

        assertFalse(guard.isAsking)
        assertEquals(0, closed)
    }

    @Test
    fun `discarding closes the form`() {
        changed = true
        guard.leave()

        guard.discard()

        assertFalse(guard.isAsking)
        assertEquals(1, closed)
    }

    @Test
    fun `a question that was open is still open for the next guard`() {
        val asking = mutableStateOf(false)
        changed = true
        DiscardGuard({ changed }, { closed++ }, asking).leave()

        assertTrue(DiscardGuard({ changed }, { closed++ }, asking).isAsking)
    }
}

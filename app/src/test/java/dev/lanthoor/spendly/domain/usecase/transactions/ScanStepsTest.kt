package dev.lanthoor.spendly.domain.usecase.transactions

import dev.lanthoor.spendly.testing.FakePreferences
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class ScanStepsTest {
    private val preferences = FakePreferences()

    @Test
    fun `turning bank SMS off ends the scan before the next message`() = runBlocking {
        preferences.readsSms.value = true
        var inbox = 5
        var read = 0

        while (preferences.nextWhileReadingSms { inbox-- > 0 }) {
            if (++read == 2) preferences.readsSms.value = false
        }

        assertEquals(2 to 3, read to inbox)
    }

    @Test
    fun `the scan ends with the last message`() = runBlocking {
        preferences.readsSms.value = true
        var inbox = 2
        var read = 0

        while (preferences.nextWhileReadingSms { inbox-- > 0 }) read++

        assertEquals(2, read)
    }
}

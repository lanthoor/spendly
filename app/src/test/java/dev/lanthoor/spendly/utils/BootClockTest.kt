package dev.lanthoor.spendly.utils

import android.os.SystemClock
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
class BootClockTest {
    @Test
    fun `moves with the time since the phone started`() {
        val clock = BootClock()
        val before = clock.millis()

        SystemClock.sleep(Duration.ofMinutes(1).toMillis())

        assertEquals(Duration.ofMinutes(1).toMillis(), clock.millis() - before)
    }
}

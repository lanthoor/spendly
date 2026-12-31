package dev.lanthoor.spendly

import android.os.StrictMode
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StrictModeChecksTest {
    private val threadPolicy = StrictMode.getThreadPolicy()
    private val vmPolicy = StrictMode.getVmPolicy()

    @After
    fun restore() {
        StrictMode.setThreadPolicy(threadPolicy)
        StrictMode.setVmPolicy(vmPolicy)
    }

    @Test
    fun `a release build keeps the policies it had`() {
        StrictMode.setThreadPolicy(StrictMode.ThreadPolicy.LAX)

        reportStrictModeViolations(debugBuild = false)

        assertEquals(StrictMode.ThreadPolicy.LAX.toString(), StrictMode.getThreadPolicy().toString())
    }

    @Test
    fun `a debug build watches the main thread`() {
        StrictMode.setThreadPolicy(StrictMode.ThreadPolicy.LAX)

        reportStrictModeViolations(debugBuild = true)

        assertNotEquals(StrictMode.ThreadPolicy.LAX.toString(), StrictMode.getThreadPolicy().toString())
    }
}

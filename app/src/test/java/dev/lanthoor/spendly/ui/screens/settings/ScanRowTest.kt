package dev.lanthoor.spendly.ui.screens.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class ScanRowTest {

    @Test
    fun `scanning is off with bank SMS off, whether or not there is access`() {
        assertEquals(ScanRow.OFF, ScanRow.of(readsSms = false, hasAccess = true))
        assertEquals(ScanRow.OFF, ScanRow.of(readsSms = false, hasAccess = false))
        assertEquals(false, ScanRow.OFF.canScan)
    }

    @Test
    fun `without access the button stays on to ask for it`() {
        assertEquals(ScanRow.NEEDS_ACCESS, ScanRow.of(readsSms = true, hasAccess = false))
        assertEquals(true, ScanRow.NEEDS_ACCESS.canScan)
    }

    @Test
    fun `with both, the scan is ready`() {
        assertEquals(ScanRow.READY, ScanRow.of(readsSms = true, hasAccess = true))
        assertEquals(true, ScanRow.READY.canScan)
    }
}

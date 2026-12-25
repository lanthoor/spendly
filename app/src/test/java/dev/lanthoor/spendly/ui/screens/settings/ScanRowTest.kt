package dev.lanthoor.spendly.ui.screens.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class ScanRowTest {

    @Test
    fun `scanning is off with bank SMS off, whether or not there is access`() {
        assertEquals(ScanRow.OFF, ScanRow.of(readsSms = false, hasAccess = true, isScanning = false))
        assertEquals(ScanRow.OFF, ScanRow.of(readsSms = false, hasAccess = false, isScanning = false))
        assertEquals(false, ScanRow.OFF.canScan)
    }

    @Test
    fun `without access the button stays on to ask for it`() {
        assertEquals(ScanRow.NEEDS_ACCESS, ScanRow.of(readsSms = true, hasAccess = false, isScanning = false))
        assertEquals(true, ScanRow.NEEDS_ACCESS.canScan)
    }

    @Test
    fun `with both, the scan is ready`() {
        assertEquals(ScanRow.READY, ScanRow.of(readsSms = true, hasAccess = true, isScanning = false))
        assertEquals(true, ScanRow.READY.canScan)
    }

    @Test
    fun `the button is off while a scan runs`() {
        assertEquals(ScanRow.SCANNING, ScanRow.of(readsSms = true, hasAccess = true, isScanning = true))
        assertEquals(false, ScanRow.SCANNING.canScan)
        assertEquals(ScanRow.OFF, ScanRow.of(readsSms = false, hasAccess = true, isScanning = true))
    }
}

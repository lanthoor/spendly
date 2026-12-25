package dev.lanthoor.spendly.ui.screens.settings

import androidx.annotation.StringRes
import dev.lanthoor.spendly.R

/** What "Scan older messages" says about itself, and whether its button works. */
internal enum class ScanRow(@param:StringRes val note: Int, val canScan: Boolean) {
    /** With "Read bank SMS" off, Spendly reads no bank messages at all. */
    OFF(R.string.settings_scan_needs_reading_on, false),
    SCANNING(R.string.settings_scan_running, false),

    /** The button asks for the access, so it stays on. */
    NEEDS_ACCESS(R.string.settings_scan_needs_access, true),
    READY(R.string.settings_scan_historical_sms_desc, true);

    companion object {
        fun of(readsSms: Boolean, hasAccess: Boolean, isScanning: Boolean): ScanRow = when {
            !readsSms -> OFF
            isScanning -> SCANNING
            !hasAccess -> NEEDS_ACCESS
            else -> READY
        }
    }
}

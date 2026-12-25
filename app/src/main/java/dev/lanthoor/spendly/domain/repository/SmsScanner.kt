package dev.lanthoor.spendly.domain.repository

import kotlinx.coroutines.flow.Flow

/** The scan of older messages, of which there is never more than one. */
interface SmsScanner {

    /** True from the moment a scan is asked for until it finishes, fails or is cancelled. */
    val isScanning: Flow<Boolean>

    /** Starts a scan, unless one is already waiting or running. */
    fun start()
}

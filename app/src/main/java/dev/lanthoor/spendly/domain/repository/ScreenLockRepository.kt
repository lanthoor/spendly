package dev.lanthoor.spendly.domain.repository

/** Knows whether the phone itself is protected. */
fun interface ScreenLockRepository {
    /** True with a PIN, pattern or password, which a fingerprint or face also needs. */
    fun hasScreenLock(): Boolean
}

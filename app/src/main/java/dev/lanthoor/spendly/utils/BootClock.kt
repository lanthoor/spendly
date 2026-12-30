package dev.lanthoor.spendly.utils

import android.os.SystemClock
import javax.inject.Inject

/**
 * The time since the phone started, including sleep. Unlike the time of day it cannot be set, so it
 * measures how long something took. It starts again from zero when the phone restarts.
 */
open class BootClock @Inject constructor() {
    open fun millis(): Long = SystemClock.elapsedRealtime()
}

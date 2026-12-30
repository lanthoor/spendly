package dev.lanthoor.spendly.core.time

import androidx.annotation.VisibleForTesting
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth

/** The time the screens go by. Screenshot tests stop it, so their pictures don't change with the day. */
object AppClock {
    @VisibleForTesting
    var stopped: Clock? = null

    // Asked for each time, so that a change of time zone is followed
    private val clock: Clock get() = stopped ?: Clock.systemDefaultZone()

    fun today(): LocalDate = LocalDate.now(clock)

    fun thisMonth(): YearMonth = YearMonth.now(clock)

    fun millis(): Long = clock.millis()
}

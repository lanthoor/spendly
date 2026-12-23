package dev.lanthoor.spendly.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.TimeZone

class BudgetNotificationServiceTest {

    private val kolkata = ZoneId.of("Asia/Kolkata")

    @Test
    fun `month range includes the early hours of the first day in India`() {
        val (start, end) = BudgetNotificationService.monthRangeMillis(2026, 6, kolkata)

        assertTrue(millisAt(2026, 6, 1, hour = 0, minute = 30) in start..end)
        assertTrue(millisAt(2026, 6, 30, hour = 23, minute = 59) in start..end)
    }

    @Test
    fun `month range excludes the early hours of the next month in India`() {
        val (start, end) = BudgetNotificationService.monthRangeMillis(2026, 6, kolkata)

        assertFalse(millisAt(2026, 7, 1, hour = 0, minute = 30) in start..end)
        assertFalse(millisAt(2026, 5, 31, hour = 23, minute = 59) in start..end)
    }

    @Test
    fun `consecutive months have no gap or overlap across the year end`() {
        val (_, decemberEnd) = BudgetNotificationService.monthRangeMillis(2026, 12, kolkata)
        val (januaryStart, _) = BudgetNotificationService.monthRangeMillis(2027, 1, kolkata)

        assertEquals(decemberEnd + 1, januaryStart)
        assertEquals(Instant.parse("2026-12-31T18:30:00Z").toEpochMilli(), januaryStart)
    }

    @Test
    fun `month range uses the device time zone by default`() {
        val deviceZone = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone(kolkata))

            assertEquals(
                BudgetNotificationService.monthRangeMillis(2026, 6, kolkata),
                BudgetNotificationService.monthRangeMillis(2026, 6)
            )
        } finally {
            TimeZone.setDefault(deviceZone)
        }
    }

    private fun millisAt(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(year, month, day, hour, minute).atZone(kolkata).toInstant().toEpochMilli()
}

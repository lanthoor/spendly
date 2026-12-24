package dev.lanthoor.spendly.core.ui.format

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale
import java.util.TimeZone

class DateFormatTest {
    private val india = ZoneId.of("Asia/Kolkata")
    private val day = LocalDate.of(2026, 12, 23)
    private val afternoon = millis("2026-12-23T13:12")
    private val defaultLocale = Locale.getDefault()
    private val defaultZone = TimeZone.getDefault()

    private fun millis(time: String) = LocalDateTime.parse(time).atZone(india).toInstant().toEpochMilli()

    @Before
    fun useIndia() {
        Locale.setDefault(Locale.forLanguageTag("en-IN"))
        TimeZone.setDefault(TimeZone.getTimeZone(india))
    }

    @After
    fun restore() {
        Locale.setDefault(defaultLocale)
        TimeZone.setDefault(defaultZone)
    }

    @Test
    fun `dates read the way the screens show them`() {
        assertEquals("23 Dec 2026", formatDate(day))
        assertEquals("23 Dec", formatDayMonth(day))
        assertEquals("Wed 23 Dec", formatWeekdayDate(day))
        assertEquals("Wed, 23 December", formatPickerTitle(day))
        assertEquals("1:12 pm", formatTime(afternoon).lowercase())
    }

    @Test
    fun `a long date names the year only when it is another one`() {
        assertEquals("Wednesday 23 December", formatLongDay(day, today = LocalDate.of(2026, 1, 1)))
        assertEquals("Wednesday 23 December 2026", formatLongDay(day, today = LocalDate.of(2027, 1, 1)))
    }

    @Test
    fun `months have a full and a short name`() {
        val month = YearMonth.of(2026, 12)
        assertEquals("December 2026", formatMonthYear(month))
        assertEquals("December", formatMonthName(month))
        assertEquals("Dec", formatShortMonth(month))
    }

    @Test
    fun `a day runs from its first to its last millisecond in the phone's time zone`() {
        assertEquals(millis("2026-12-23T00:00"), day.startMillis())
        assertEquals(millis("2026-12-24T00:00") - 1, day.endMillis())
        assertEquals(day, day.startMillis().toLocalDate())
        assertEquals(day, day.endMillis().toLocalDate())
        assertEquals(day.minusDays(1), day.startMillis(india).toLocalDate(ZoneId.of("UTC")))
    }

    @Test
    fun `changing the date keeps the time, and the other way round`() {
        assertEquals(millis("2026-11-02T13:12"), afternoon.withDate(LocalDate.of(2026, 11, 2)))
        assertEquals(millis("2026-12-23T00:05"), afternoon.withTime(0, 5))
    }
}

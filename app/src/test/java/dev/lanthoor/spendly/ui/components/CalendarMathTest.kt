package dev.lanthoor.spendly.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

class CalendarMathTest {
    private val fifth = LocalDate.of(2026, 12, 5)
    private val ninth = LocalDate.of(2026, 12, 9)

    @Test
    fun `every day of the month appears once, under its weekday`() {
        for (firstWeekday in listOf(DayOfWeek.SUNDAY, DayOfWeek.MONDAY)) {
            for (month in 1..12) {
                val weeks = weeksOf(YearMonth.of(2026, month), firstWeekday)
                val days = weeks.flatten().filterNotNull()
                assertEquals((1..YearMonth.of(2026, month).lengthOfMonth()).toList(), days.map { it.dayOfMonth })
                assertTrue(weeks.all { it.size == DAYS_PER_WEEK && it.any { day -> day != null } })
                weeks.forEach { week ->
                    week.forEachIndexed { index, day ->
                        if (day != null) assertEquals(firstWeekday.plus(index.toLong()), day.dayOfWeek)
                    }
                }
            }
        }
    }

    @Test
    fun `places outside the month stay empty`() {
        // 1 December 2026 is a Tuesday
        val first = weeksOf(YearMonth.of(2026, 12), DayOfWeek.SUNDAY).first()
        assertEquals(listOf(null, null, 1, 2, 3, 4, 5), first.map { it?.dayOfMonth })
    }

    @Test
    fun `two taps make a range, which can be a single day`() {
        val started = PickedRange(null, null).tap(fifth)
        assertEquals(PickedRange(fifth, null), started)
        assertEquals(PickedRange(fifth, ninth), started.tap(ninth))
        assertEquals(PickedRange(fifth, fifth), started.tap(fifth))
    }

    @Test
    fun `an earlier day or a third tap starts again`() {
        assertEquals(PickedRange(fifth, null), PickedRange(ninth, null).tap(fifth))
        assertEquals(PickedRange(ninth, null), PickedRange(fifth, ninth).tap(ninth))
    }
}

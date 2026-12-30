package dev.lanthoor.spendly.core.ui.format

import dev.lanthoor.spendly.core.time.AppClock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private fun formatter(pattern: String) = DateTimeFormatter.ofPattern(pattern, Locale.getDefault())

fun Long.toLocalDate(zone: ZoneId = ZoneId.systemDefault()): LocalDate =
    Instant.ofEpochMilli(this).atZone(zone).toLocalDate()

fun Long.toLocalDateTime(zone: ZoneId = ZoneId.systemDefault()): LocalDateTime =
    Instant.ofEpochMilli(this).atZone(zone).toLocalDateTime()

fun LocalDate.startMillis(zone: ZoneId = ZoneId.systemDefault()): Long =
    atStartOfDay(zone).toInstant().toEpochMilli()

/** The last millisecond of the day. */
fun LocalDate.endMillis(zone: ZoneId = ZoneId.systemDefault()): Long =
    plusDays(1).startMillis(zone) - 1

/** Moves a moment to another day, keeping its time. */
fun Long.withDate(date: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Long =
    date.atTime(toLocalDateTime(zone).toLocalTime()).atZone(zone).toInstant().toEpochMilli()

/** Moves a moment to another time of the same day. */
fun Long.withTime(hour: Int, minute: Int, zone: ZoneId = ZoneId.systemDefault()): Long =
    toLocalDate(zone).atTime(LocalTime.of(hour, minute)).atZone(zone).toInstant().toEpochMilli()

/** "23 Dec 2026" */
fun formatDate(date: LocalDate): String = date.format(formatter("d MMM yyyy"))

/** "23 Dec" */
fun formatDayMonth(date: LocalDate): String = date.format(formatter("d MMM"))

/** "Sat 26 Dec" */
fun formatWeekdayDate(date: LocalDate): String = date.format(formatter("EEE d MMM"))

/** "Sunday 20 December", with the year when it isn't this one. */
fun formatLongDay(date: LocalDate, today: LocalDate = AppClock.today()): String =
    date.format(formatter(if (date.year == today.year) "EEEE d MMMM" else "EEEE d MMMM yyyy"))

/** "Wed, 23 December" */
fun formatPickerTitle(date: LocalDate): String = date.format(formatter("EEE, d MMMM"))

/** "1:12 pm" */
fun formatTime(millis: Long): String = millis.toLocalDateTime().format(formatter("h:mm a"))

/** "December 2026" */
fun formatMonthYear(month: YearMonth): String = month.format(formatter("LLLL yyyy"))

/** "December" */
fun formatMonthName(month: YearMonth): String =
    month.month.getDisplayName(TextStyle.FULL_STANDALONE, Locale.getDefault())

/** "Dec" */
fun formatShortMonth(month: YearMonth): String =
    month.month.getDisplayName(TextStyle.SHORT_STANDALONE, Locale.getDefault())

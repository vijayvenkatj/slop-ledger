package com.paperledger.core.date

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

object Dates {

    private val LOCALE = Locale.US

    fun today(zone: ZoneId = ZoneId.systemDefault()): LocalDate = LocalDate.now(zone)

    fun dateOfMillis(millis: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

    fun timeOfMillis(millis: Long, zone: ZoneId = ZoneId.systemDefault()): LocalTime =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalTime()

    fun millisOf(date: LocalDate, time: LocalTime, zone: ZoneId = ZoneId.systemDefault()): Long =
        date.atTime(time).atZone(zone).toInstant().toEpochMilli()

    fun dateForDay(year: Int, month: Int, billingDay: Int): LocalDate {
        val length = YearMonth.of(year, month).lengthOfMonth()
        return LocalDate.of(year, month, billingDay.coerceIn(1, length))
    }

    fun nextDueOnOrAfter(today: LocalDate, billingDay: Int): LocalDate {
        val thisMonth = dateForDay(today.year, today.monthValue, billingDay)
        if (!thisMonth.isBefore(today)) return thisMonth
        val ym = YearMonth.from(today).plusMonths(1)
        return dateForDay(ym.year, ym.monthValue, billingDay)
    }

    fun advanceOneMonth(scheduledDue: LocalDate, billingDay: Int): LocalDate =
        advanceByInterval(scheduledDue, billingDay, 1)

    fun advanceByInterval(scheduledDue: LocalDate, billingDay: Int, intervalMonths: Int): LocalDate {
        val months = intervalMonths.coerceIn(1, 60)
        val ym = YearMonth.from(scheduledDue).plusMonths(months.toLong())
        return dateForDay(ym.year, ym.monthValue, billingDay.coerceIn(1, 31))
    }

    fun firstDueFrom(scheduledDue: LocalDate, billingDay: Int, today: LocalDate, intervalMonths: Int = 1): LocalDate {
        var due = scheduledDue
        var guard = 0
        while (due.isBefore(today) && guard < 240) {
            due = advanceByInterval(due, billingDay, intervalMonths)
            guard++
        }
        return due
    }

    fun nextDueAfterHandled(
        scheduledDue: LocalDate,
        billingDay: Int,
        today: LocalDate,
        intervalMonths: Int = 1,
    ): LocalDate {
        var next = advanceByInterval(scheduledDue, billingDay, intervalMonths)
        var guard = 0
        while (!next.isAfter(today) && guard < 240) {
            next = advanceByInterval(next, billingDay, intervalMonths)
            guard++
        }
        return next
    }

    fun daysUntil(from: LocalDate, to: LocalDate): Long = ChronoUnit.DAYS.between(from, to)

    fun prevMonth(year: Int, month: Int): Pair<Int, Int> {
        val ym = YearMonth.of(year, month).minusMonths(1)
        return ym.year to ym.monthValue
    }

    fun nextMonth(year: Int, month: Int): Pair<Int, Int> {
        val ym = YearMonth.of(year, month).plusMonths(1)
        return ym.year to ym.monthValue
    }

    fun ordinal(n: Int): String {
        val mod100 = n % 100
        val suffix = if (mod100 in 11..13) "th" else when (n % 10) {
            1 -> "st"
            2 -> "nd"
            3 -> "rd"
            else -> "th"
        }
        return "$n$suffix"
    }

    fun monthName(month: Int): String = java.time.Month.of(month).getDisplayName(TextStyle.FULL, LOCALE)

    fun monthShort(month: Int): String = java.time.Month.of(month).getDisplayName(TextStyle.SHORT, LOCALE)

    fun weekdayLong(date: LocalDate): String =
        date.dayOfWeek.getDisplayName(TextStyle.FULL, LOCALE)

    fun formatTime(timestamp: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val t = timeOfMillis(timestamp, zone)
        val hour = t.hour.let { if (it == 0) 12 else if (it > 12) it - 12 else it }
        val minute = t.minute.toString().padStart(2, '0')
        val suffix = if (t.hour < 12) "AM" else "PM"
        return "$hour:$minute $suffix"
    }

    fun formatMinutesOfDay(minutes: Int): String {
        val h = (minutes / 60).coerceIn(0, 23)
        val m = (minutes % 60).coerceIn(0, 59)
        val hour = if (h == 0) 12 else if (h > 12) h - 12 else h
        val suffix = if (h < 12) "AM" else "PM"
        return "$hour:${m.toString().padStart(2, '0')} $suffix"
    }

    fun formatContext(timestamp: Long, today: LocalDate, zone: ZoneId = ZoneId.systemDefault()): String {
        val d = dateOfMillis(timestamp, zone)
        val time = formatTime(timestamp, zone)
        val day = when {
            d == today -> "Today"
            d == today.minusDays(1) -> "Yesterday"
            d.year != today.year -> "${d.dayOfMonth} ${monthShort(d.monthValue)} ${d.year}"
            else -> "${d.dayOfMonth} ${monthShort(d.monthValue)}"
        }
        return "$day, $time"
    }

    fun formatReceiptDate(timestamp: Long, today: LocalDate, zone: ZoneId = ZoneId.systemDefault()): String {
        val d = dateOfMillis(timestamp, zone)
        val suffix = if (d.year != today.year) " ${d.year}" else ""
        val prefix = when (d) {
            today -> "Today, "
            today.minusDays(1) -> "Yesterday, "
            else -> ""
        }
        return "$prefix${d.dayOfMonth} ${monthName(d.monthValue)}$suffix"
    }

    fun formatShortDate(timestamp: Long, today: LocalDate, zone: ZoneId = ZoneId.systemDefault()): String {
        val d = dateOfMillis(timestamp, zone)
        val suffix = if (d.year != today.year) " ${d.year}" else ""
        return "${d.dayOfMonth} ${monthShort(d.monthValue)}$suffix"
    }

    fun formatShort(date: LocalDate, today: LocalDate? = null): String {
        val suffix = if (today != null && date.year != today.year) " ${date.year}" else ""
        return "${date.dayOfMonth} ${monthShort(date.monthValue)}$suffix"
    }

    fun formatDayMonth(date: LocalDate): String = "${date.dayOfMonth} ${monthName(date.monthValue)}"

    fun formatDayHeader(date: LocalDate, today: LocalDate): String = when (date) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> formatShort(date, today).uppercase(LOCALE)
    }

    fun nextOccurrenceOfTime(now: LocalDateTime, minutesOfDay: Int): LocalDateTime {
        val target = LocalDateTime.of(now.toLocalDate(), LocalTime.of(minutesOfDay / 60, minutesOfDay % 60))
        return if (target.isAfter(now)) target else target.plusDays(1)
    }
}

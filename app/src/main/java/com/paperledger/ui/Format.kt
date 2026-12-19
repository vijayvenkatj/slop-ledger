package com.paperledger.ui

import com.paperledger.core.date.Dates
import java.time.LocalDate

fun countWord(n: Int): String = when (n) {
    0 -> "no"
    1 -> "one"
    2 -> "two"
    3 -> "three"
    4 -> "four"
    5 -> "five"
    6 -> "six"
    7 -> "seven"
    8 -> "eight"
    9 -> "nine"
    10 -> "ten"
    11 -> "eleven"
    12 -> "twelve"
    else -> n.toString()
}

fun daysUntil(dueEpochDay: Long, today: LocalDate): Long = dueEpochDay - today.toEpochDay()

fun duePhrase(days: Long, income: Boolean = false): String {
    val verb = if (income) "expected" else "due"
    return when {
        days < 0 -> "$verb ${-days} ${if (-days == 1L) "day" else "days"} ago"
        days == 0L -> "$verb today"
        days == 1L -> "$verb tomorrow"
        else -> "$verb in $days days"
    }
}

fun nextRenewalLabel(next: LocalDate, today: LocalDate): String = Dates.formatDayMonth(next)

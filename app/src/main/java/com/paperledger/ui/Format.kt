package com.paperledger.ui

import com.paperledger.core.date.Dates
import com.paperledger.core.model.Autopay
import java.time.LocalDate
import java.util.Locale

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

fun plansPhrase(n: Int): String = when (n) {
    0 -> "no active plans"
    1 -> "one active plan"
    in 2..12 -> "${countWord(n)} active plans"
    else -> "$n active plans"
}

/** Days from today to the due date (negative when overdue). */
fun daysUntil(dueEpochDay: Long, today: LocalDate): Long = dueEpochDay - today.toEpochDay()

fun dueSubtitle(days: Long, due: LocalDate): String = when {
    days < 0 -> "due ${-days} ${if (-days == 1L) "day" else "days"} ago · renews on the ${Dates.ordinal(due.dayOfMonth)}"
    days == 0L -> "due today · renews on the ${Dates.ordinal(due.dayOfMonth)}"
    days == 1L -> "due tomorrow · renews on the ${Dates.ordinal(due.dayOfMonth)}"
    else -> "due in $days days · renews on the ${Dates.ordinal(due.dayOfMonth)}"
}

/** Income plans say "expected" and "repeats" instead of "due" and "renews". */
fun incomeSubtitle(days: Long, due: LocalDate): String = when {
    days < 0 -> "expected ${-days} ${if (-days == 1L) "day" else "days"} ago · repeats on the ${Dates.ordinal(due.dayOfMonth)}"
    days == 0L -> "expected today · repeats on the ${Dates.ordinal(due.dayOfMonth)}"
    days == 1L -> "expected tomorrow · repeats on the ${Dates.ordinal(due.dayOfMonth)}"
    else -> "expected in $days days · repeats on the ${Dates.ordinal(due.dayOfMonth)}"
}

/** "every 3 months", "every year"; null for monthly plans, which stay quiet. */
fun cadenceLabel(intervalMonths: Int): String? = when {
    intervalMonths <= 0 -> "one-time"
    intervalMonths == 1 -> null
    intervalMonths == 3 -> "every 3 months"
    intervalMonths == 12 -> "every year"
    else -> "every $intervalMonths months"
}

/** "due today", "expected in 12 days", "due 5 days ago" — the verb follows expense vs income. */
fun duePhrase(days: Long, income: Boolean = false): String {
    val verb = if (income) "expected" else "due"
    return when {
        days < 0 -> "$verb ${-days} ${if (-days == 1L) "day" else "days"} ago"
        days == 0L -> "$verb today"
        days == 1L -> "$verb tomorrow"
        else -> "$verb in $days days"
    }
}

/** True when a plan should show the MARK PAID pill (overdue, due today, or within 7 days). */
fun isDueSoon(days: Long): Boolean = days <= 7

/** Pill above the Active list: NEXT · NETFLIX IN 2 DAYS / TOMORROW / TODAY / ON 5 JAN / DUE 15 DEC. */
fun nextPillText(plan: Autopay, today: LocalDate): String {
    val due = LocalDate.ofEpochDay(plan.nextDueEpochDay)
    val days = daysUntil(plan.nextDueEpochDay, today)
    val name = plan.name.uppercase(Locale.ROOT)
    val relative = when {
        days < 0 -> "DUE ${Dates.formatShort(due, today).uppercase(Locale.ROOT)}"
        days == 0L -> "TODAY"
        days == 1L -> "TOMORROW"
        days <= 7 -> "IN $days DAYS"
        else -> "ON ${Dates.formatShort(due, today).uppercase(Locale.ROOT)}"
    }
    return "NEXT · $name $relative"
}

/** Fine print on the Mark paid sheet: "19 January". */
fun nextRenewalLabel(next: LocalDate, today: LocalDate): String = Dates.formatDayMonth(next)

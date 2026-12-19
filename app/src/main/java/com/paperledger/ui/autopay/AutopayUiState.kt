package com.paperledger.ui.autopay

import androidx.compose.runtime.Immutable
import com.paperledger.core.data.LedgerSettings
import com.paperledger.core.date.Dates
import com.paperledger.core.model.Autopay
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.model.TxnType
import com.paperledger.core.money.Money
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

@Immutable
data class AutopayPlanRow(
    val id: String,
    val name: String,
    val initial: String,
    val amountPaise: Long,
    val metaPrefix: String?,
    val metaPhrase: String,
    val metaHighlight: Boolean,
    val showActionPill: Boolean,
    val pillLabel: String,
)

@Immutable
data class AutopayPausedRow(
    val id: String,
    val name: String,
    val initial: String,
    val metaPrefix: String?,
    val metaPhrase: String,
)

@Immutable
data class AutopayDoneRow(
    val id: String,
    val name: String,
    val initial: String,
    val meta: String,
)

@Immutable
data class AutopayUiState(
    val totalMonthlyPaise: Long,
    val overviewMeta: String,
    val nextBadge: String?,
    val activeExpense: List<AutopayPlanRow>,
    val activeIncome: List<AutopayPlanRow>,
    val paused: List<AutopayPausedRow>,
    val done: List<AutopayDoneRow>,
    val remindersEnabled: Boolean,
    val isEmpty: Boolean,
)

internal fun autopayUiState(
    snapshot: LedgerSnapshot,
    settings: LedgerSettings,
    today: LocalDate,
    zone: ZoneId,
): AutopayUiState {
    val completed = snapshot.autopays
        .filter { it.completedAt != null }
        .sortedByDescending { it.completedAt }
    val activeAll = snapshot.autopays
        .filter { !it.paused && it.completedAt == null }
        .sortedBy { it.nextDueEpochDay }
    val activeExpense = activeAll.filter { it.type == TxnType.EXPENSE }
    val activeIncome = activeAll.filter { it.type == TxnType.INCOME }
    val paused = snapshot.autopays
        .filter { it.paused && it.completedAt == null }
        .sortedBy { it.nextDueEpochDay }
    val recurringExpense = activeExpense.filter { it.intervalMonths > 0 }
    val total = recurringExpense.sumOf { Money.monthlyEquivalent(it.amountPaise, it.intervalMonths) }
    val overviewMeta = buildString {
        if (activeExpense.isEmpty()) {
            append("No active plans")
        } else {
            append("Across ")
            append(activePlanPhrase(activeExpense.size))
        }
        if (paused.isNotEmpty()) {
            append(" · ")
            append(paused.size)
            append(" paused")
        }
    }
    val nextBadge = activeExpense.firstOrNull()?.let { plan ->
        val due = LocalDate.ofEpochDay(plan.nextDueEpochDay)
        val days = due.toEpochDay() - today.toEpochDay()
        when {
            days < 0L -> "NEXT · DUE ${Dates.formatShort(due, today).uppercase(Locale.ROOT)}"
            days == 0L -> "NEXT · TODAY"
            days == 1L -> "NEXT · TOMORROW"
            days <= 7L -> "NEXT · IN $days DAYS"
            else -> "NEXT · ON ${Dates.formatShort(due, today).uppercase(Locale.ROOT)}"
        }
    }
    return AutopayUiState(
        totalMonthlyPaise = total,
        overviewMeta = overviewMeta,
        nextBadge = nextBadge,
        activeExpense = activeExpense.map { plan -> planRow(plan, today) },
        activeIncome = activeIncome.map { plan -> planRow(plan, today) },
        paused = paused.map { plan ->
            val cadence = cadenceWord(plan.intervalMonths)
            AutopayPausedRow(
                id = plan.id,
                name = plan.name,
                initial = planInitial(plan.name),
                metaPrefix = cadence,
                metaPhrase = if (cadence == null) "Paused" else "paused",
            )
        },
        done = completed.map { plan ->
            val done = Dates.dateOfMillis(plan.completedAt ?: 0L, zone)
            val label = "${done.dayOfMonth} ${Dates.monthShort(done.monthValue)} ${done.year}"
            AutopayDoneRow(
                id = plan.id,
                name = plan.name,
                initial = planInitial(plan.name),
                meta = "Once · completed $label",
            )
        },
        remindersEnabled = settings.autopayRemindersEnabled,
        isEmpty = snapshot.autopays.isEmpty(),
    )
}

private fun planRow(plan: Autopay, today: LocalDate): AutopayPlanRow {
    val due = LocalDate.ofEpochDay(plan.nextDueEpochDay)
    val days = due.toEpochDay() - today.toEpochDay()
    val income = plan.type == TxnType.INCOME
    val cadence = cadenceWord(plan.intervalMonths)
    val highlight = days <= 2L
    val phrase = if (highlight) duePhrase(days, income) else "next ${Dates.formatShort(due, today)}"
    return AutopayPlanRow(
        id = plan.id,
        name = plan.name,
        initial = planInitial(plan.name),
        amountPaise = plan.amountPaise,
        metaPrefix = cadence,
        metaPhrase = phrase,
        metaHighlight = highlight,
        showActionPill = days <= 7L,
        pillLabel = if (income) "Mark received" else "Mark paid",
    )
}

private fun cadenceWord(intervalMonths: Int): String? = when (intervalMonths) {
    0 -> null
    1 -> "Monthly"
    3 -> "Quarterly"
    12 -> "Yearly"
    else -> "Every $intervalMonths months"
}

private fun planInitial(name: String): String =
    name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "·"

private fun duePhrase(days: Long, income: Boolean): String {
    val verb = if (income) "expected" else "due"
    return when {
        days < 0L -> "$verb ${-days} ${if (-days == 1L) "day" else "days"} ago"
        days == 0L -> "$verb today"
        days == 1L -> "$verb tomorrow"
        else -> "$verb in $days days"
    }
}

private fun countWord(n: Int): String = when (n) {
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

private fun activePlanPhrase(n: Int): String = when (n) {
    1 -> "one active plan"
    in 2..12 -> "${countWord(n)} active plans"
    else -> "$n active plans"
}

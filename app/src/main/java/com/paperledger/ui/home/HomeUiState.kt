package com.paperledger.ui.home

import androidx.compose.runtime.Immutable
import com.paperledger.core.data.LedgerSettings
import com.paperledger.core.date.Dates
import com.paperledger.core.domain.MonthMath
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.model.Txn
import com.paperledger.core.model.TxnType
import com.paperledger.core.model.displayName
import com.paperledger.core.model.merchantKey
import com.paperledger.core.money.Money
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

@Immutable
data class HomeRepeatChip(
    val txnId: String,
    val label: String,
)

@Immutable
data class HomeUpcomingPlan(
    val id: String,
    val name: String,
    val initial: String,
    val amountPaise: Long,
    val dueText: String,
    val dueHighlight: Boolean,
)

@Immutable
data class HomeTodayRow(
    val id: String,
    val title: String,
    val initial: String,
    val meta: String,
    val amountPaise: Long,
    val income: Boolean,
)

@Immutable
data class HomeBudget(
    val fillFraction: Float,
    val leftLabel: String,
    val percentLabel: String,
    val over: Boolean,
)

@Immutable
data class HomeUiState(
    val year: Int,
    val month: Int,
    val periodTag: String,
    val monthName: String,
    val firstRun: Boolean,
    val hasExpenses: Boolean,
    val totalPaise: Long,
    val previousMonthName: String,
    val deltaPercent: Int?,
    val deltaFavourable: Boolean,
    val budget: HomeBudget?,
    val dailyTotals: List<Long>,
    val dailyCounts: List<Int>,
    val elapsedDays: Int,
    val avgPerElapsedDayPaise: Long,
    val todayDay: Int,
    val repeats: List<HomeRepeatChip>,
    val upcoming: List<HomeUpcomingPlan>,
    val todayRows: List<HomeTodayRow>,
    val todaySummaryText: String,
)

internal fun homeUiState(
    snapshot: LedgerSnapshot,
    settings: LedgerSettings,
    today: LocalDate,
    zone: ZoneId,
): HomeUiState {
    val ym = YearMonth.from(today)
    val report = MonthMath.buildReport(
        year = ym.year,
        month = ym.monthValue,
        transactions = snapshot.transactions,
        categories = snapshot.categories,
        today = today,
        zone = zone,
    )
    val firstRun = snapshot.transactions.isEmpty() && snapshot.autopays.isEmpty()
    val pct = report.comparisonPct?.takeIf { report.prevTotalPaise > 0L }
    val budget = if (settings.monthlyBudgetPaise > 0L) {
        val limit = settings.monthlyBudgetPaise
        val left = limit - report.totalPaise
        val over = left < 0L
        val fraction = (report.totalPaise.toDouble() / limit.toDouble()).toFloat().coerceIn(0f, 1f)
        val percent = Math.round(report.totalPaise * 100.0 / limit).toInt()
        HomeBudget(
            fillFraction = fraction,
            leftLabel = if (over) {
                "${Money.formatRupees(-left)} over"
            } else {
                "${Money.formatRupees(left)} left of ${Money.formatRupees(limit)}"
            },
            percentLabel = "$percent%",
            over = over,
        )
    } else {
        null
    }

    val repeats = snapshot.transactions
        .asSequence()
        .filter { it.type == TxnType.EXPENSE && it.merchant.isNotBlank() }
        .sortedByDescending { it.timestamp }
        .groupBy { merchantKey(it.merchant) }
        .mapNotNull { (_, list) ->
            list.firstOrNull()?.let { txn -> Triple(txn, list.size, txn.timestamp) }
        }
        .filter { it.second >= 2 }
        .sortedWith(
            compareByDescending<Triple<Txn, Int, Long>> { it.second }
                .thenByDescending { it.third },
        )
        .take(3)
        .map { entry ->
            val txn = entry.first
            HomeRepeatChip(
                txnId = txn.id,
                label = "${txn.displayName(snapshot.categories)} · ${Money.formatRupees(txn.amountPaise)}",
            )
        }
        .toList()

    val upcoming = snapshot.autopays
        .filter { !it.paused && it.completedAt == null && it.type == TxnType.EXPENSE }
        .sortedBy { it.nextDueEpochDay }
        .take(2)
        .map { plan ->
            val due = LocalDate.ofEpochDay(plan.nextDueEpochDay)
            val days = due.toEpochDay() - today.toEpochDay()
            val dueText = if (days <= 7L) duePhrase(days) else "renews on the ${Dates.ordinal(due.dayOfMonth)}"
            HomeUpcomingPlan(
                id = plan.id,
                name = plan.name,
                initial = initialOf(plan.name),
                amountPaise = plan.amountPaise,
                dueText = dueText,
                dueHighlight = days <= 2L,
            )
        }

    val names = snapshot.categories.associate { it.id to it.name }
    val todayTxns = snapshot.transactions
        .filter { Dates.dateOfMillis(it.timestamp, zone) == today }
        .sortedByDescending { it.timestamp }
    val todayRows = todayTxns.map { txn ->
        val title = txn.displayName(snapshot.categories)
        HomeTodayRow(
            id = txn.id,
            title = title,
            initial = initialOf(title),
            meta = "${names[txn.categoryId] ?: "Other"} · ${Dates.formatTime(txn.timestamp, zone)}",
            amountPaise = txn.amountPaise,
            income = txn.type == TxnType.INCOME,
        )
    }
    val todayExpense = todayTxns.filter { it.type == TxnType.EXPENSE }.sumOf { it.amountPaise }
    val todayIncome = todayTxns.filter { it.type == TxnType.INCOME }.sumOf { it.amountPaise }
    val todayTotalText = when {
        todayExpense > 0L || todayIncome == 0L -> Money.formatRupees(todayExpense)
        else -> "+" + Money.formatRupees(todayIncome)
    }
    val todayCount = if (todayExpense > 0L) todayTxns.count { it.type == TxnType.EXPENSE } else todayTxns.size
    val todaySummaryText = "$todayCount ${if (todayCount == 1) "payment" else "payments"} · $todayTotalText"

    return HomeUiState(
        year = ym.year,
        month = ym.monthValue,
        periodTag = "${Dates.monthShort(ym.monthValue)} ${ym.year}",
        monthName = Dates.monthName(ym.monthValue),
        firstRun = firstRun,
        hasExpenses = report.hasExpenses,
        totalPaise = report.totalPaise,
        previousMonthName = Dates.monthName(report.prevMonth),
        deltaPercent = pct,
        deltaFavourable = pct != null && pct < 0,
        budget = budget,
        dailyTotals = report.dailyTotals,
        dailyCounts = report.dailyCounts,
        elapsedDays = report.elapsedDays,
        avgPerElapsedDayPaise = report.avgPerElapsedDayPaise,
        todayDay = today.dayOfMonth,
        repeats = repeats,
        upcoming = upcoming,
        todayRows = todayRows,
        todaySummaryText = todaySummaryText,
    )
}

private fun duePhrase(days: Long): String = when {
    days < 0L -> "due ${-days} ${if (-days == 1L) "day" else "days"} ago"
    days == 0L -> "due today"
    days == 1L -> "due tomorrow"
    else -> "due in $days days"
}

private fun initialOf(name: String): String =
    name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "·"

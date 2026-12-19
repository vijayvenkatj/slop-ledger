package com.paperledger.ui.month

import androidx.compose.runtime.Immutable
import com.paperledger.core.data.LedgerSettings
import com.paperledger.core.date.Dates
import com.paperledger.core.domain.ChartMath
import com.paperledger.core.domain.MonthMath
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.model.TxnType
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

@Immutable
data class MonthShareUi(
    val categoryId: String?,
    val label: String,
    val paise: Long,
    val percent: Int,
    val count: Int,
    val budgetPaise: Long?,
)

@Immutable
data class MonthMerchantUi(
    val name: String,
    val paise: Long,
    val count: Int,
)

@Immutable
data class MonthUiState(
    val year: Int,
    val month: Int,
    val monthName: String,
    val label: String,
    val isCurrentMonth: Boolean,
    val isPastMonth: Boolean,
    val isFutureMonth: Boolean,
    val totalPaise: Long,
    val hasExpenses: Boolean,
    val deltaPercent: Int?,
    val prevMonthName: String,
    val receivedPaise: Long,
    val monthlyBudgetPaise: Long,
    val projectedTotalPaise: Long,
    val elapsedDays: Int,
    val dayCount: Int,
    val dailyTotals: List<Long>,
    val dailyCounts: List<Int>,
    val averageDayPaise: Long,
    val heaviestDay: Int?,
    val heaviestDayPaise: Long,
    val todayDay: Int?,
    val shares: List<MonthShareUi>,
    val shareCountText: String,
    val noSpendDays: Int,
    val hasCommitted: Boolean,
    val committedPaise: Long,
    val everydayPaise: Long,
    val committedPercent: Int,
    val committedCount: Int,
    val everydayCount: Int,
    val merchants: List<MonthMerchantUi>,
    val zeroTitle: String,
    val zeroBody: String,
    val showAddAction: Boolean,
    val prevYear: Int,
    val prevMonth: Int,
    val nextYear: Int,
    val nextMonth: Int,
    val canGoNext: Boolean,
)

internal fun monthUiState(
    snapshot: LedgerSnapshot,
    settings: LedgerSettings,
    today: LocalDate,
    zone: ZoneId,
    year: Int,
    month: Int,
): MonthUiState {
    val ym = YearMonth.of(year, month)
    val currentYm = YearMonth.from(today)
    val isCurrentMonth = ym == currentYm
    val isPastMonth = ym.isBefore(currentYm)
    val isFutureMonth = ym.isAfter(currentYm)
    val report = MonthMath.buildReport(year, month, snapshot.transactions, snapshot.categories, today, zone)
    val totalPaise = if (isFutureMonth) 0L else report.totalPaise
    val hasExpenses = !isFutureMonth && report.hasExpenses
    val monthName = Dates.monthName(month)
    val range = MonthMath.monthRange(ym, zone)
    val receivedPaise = snapshot.transactions
        .filter { it.type == TxnType.INCOME && it.timestamp in range }
        .sumOf { it.amountPaise }
    val shares = ChartMath.mergeTailShares(report.shares, 6).map { share ->
        val budget = if (share.isMerged) {
            null
        } else {
            share.category?.let { settings.categoryBudgets[it.id] }?.takeIf { it > 0L }
        }
        MonthShareUi(
            categoryId = if (share.isMerged) null else share.category?.id,
            label = share.label,
            paise = share.paise,
            percent = share.percent,
            count = share.count,
            budgetPaise = budget,
        )
    }
    val expenses = snapshot.transactions.filter { it.type == TxnType.EXPENSE && it.timestamp in range }
    val merchants = MonthMath.merchantShares(expenses, snapshot.categories, 4).map { share ->
        MonthMerchantUi(name = share.name, paise = share.paise, count = share.count)
    }
    val prev = ym.minusMonths(1)
    val next = ym.plusMonths(1)
    val pct = report.comparisonPct?.takeIf { hasExpenses && report.prevTotalPaise > 0L }
    val zeroTitle = if (isFutureMonth) "Nothing planned yet." else "A quiet month."
    val zeroBody = when {
        isFutureMonth -> "When the month arrives, its days will fill in here."
        isPastMonth -> "No payments were logged in this month."
        else -> "Once you add a payment, the month takes shape here — day by day, category by category."
    }
    return MonthUiState(
        year = year,
        month = month,
        monthName = monthName,
        label = if (isFutureMonth) "Planned for $monthName" else "Spent in $monthName",
        isCurrentMonth = isCurrentMonth,
        isPastMonth = isPastMonth,
        isFutureMonth = isFutureMonth,
        totalPaise = totalPaise,
        hasExpenses = hasExpenses,
        deltaPercent = pct,
        prevMonthName = Dates.monthName(report.prevMonth),
        receivedPaise = receivedPaise,
        monthlyBudgetPaise = settings.monthlyBudgetPaise.coerceAtLeast(0L),
        projectedTotalPaise = if (isCurrentMonth) report.projectedTotalPaise else 0L,
        elapsedDays = report.elapsedDays,
        dayCount = report.dayCount,
        dailyTotals = report.dailyTotals,
        dailyCounts = report.dailyCounts,
        averageDayPaise = report.avgPerElapsedDayPaise,
        heaviestDay = report.heaviest?.day,
        heaviestDayPaise = report.heaviest?.paise ?: 0L,
        todayDay = if (isCurrentMonth) today.dayOfMonth else null,
        shares = shares,
        shareCountText = "${report.shares.size} ${if (report.shares.size == 1) "category" else "categories"}",
        noSpendDays = report.noSpendDays,
        hasCommitted = hasExpenses && report.hasCommitted,
        committedPaise = report.committedPaise,
        everydayPaise = report.everydayPaise,
        committedPercent = report.committedPercent,
        committedCount = report.committedCount,
        everydayCount = report.everydayCount,
        merchants = merchants,
        zeroTitle = zeroTitle,
        zeroBody = zeroBody,
        showAddAction = isCurrentMonth,
        prevYear = prev.year,
        prevMonth = prev.monthValue,
        nextYear = next.year,
        nextMonth = next.monthValue,
        canGoNext = ym.isBefore(currentYm) && !isFutureMonth,
    )
}

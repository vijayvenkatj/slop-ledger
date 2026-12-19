package com.paperledger.ui.year

import androidx.compose.runtime.Immutable
import com.paperledger.core.data.LedgerSettings
import com.paperledger.core.date.Dates
import com.paperledger.core.domain.ChartMath
import com.paperledger.core.domain.YearMath
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.money.Money
import java.time.LocalDate
import java.time.ZoneId

@Immutable
data class YearRibbonUi(
    val label: String,
    val paise: Long,
    val percent: Int,
)

@Immutable
data class YearStatCellUi(
    val label: String,
    val value: String,
    val detail: String,
)

@Immutable
data class YearMerchantUi(
    val name: String,
    val paise: Long,
    val count: Int,
)

@Immutable
data class YearUiState(
    val year: Int,
    val label: String,
    val hasExpenses: Boolean,
    val totalPaise: Long,
    val deltaPercent: Int?,
    val prevYear: Int,
    val budgetCaption: String?,
    val monthTotals: List<Long>,
    val monthCounts: List<Int>,
    val elapsedMonths: Int,
    val averageMonthPaise: Long,
    val heaviestMonth: Int?,
    val heaviestMonthPaise: Long,
    val currentMonth: Int?,
    val totalCount: Int,
    val hasIncome: Boolean,
    val incomePaise: Long,
    val keptPaise: Long,
    val savingsTargetPaise: Long,
    val shares: List<YearRibbonUi>,
    val shareCountText: String,
    val stats: List<YearStatCellUi>,
    val hasCommitted: Boolean,
    val committedPaise: Long,
    val everydayPaise: Long,
    val committedPercent: Int,
    val committedCount: Int,
    val everydayCount: Int,
    val merchants: List<YearMerchantUi>,
    val zeroTitle: String,
    val zeroBody: String,
    val nextYear: Int,
    val canGoNext: Boolean,
)

internal fun yearUiState(
    snapshot: LedgerSnapshot,
    settings: LedgerSettings,
    today: LocalDate,
    zone: ZoneId,
    year: Int,
): YearUiState {
    val report = YearMath.buildYearReport(
        year = year,
        transactions = snapshot.transactions,
        categories = snapshot.categories,
        today = today,
        zone = zone,
        monthlyBudgetPaise = settings.monthlyBudgetPaise,
        monthlySavingsTargetPaise = settings.monthlySavingsTargetPaise,
    )
    val isFutureYear = year > today.year
    val hasExpenses = !isFutureYear && report.hasExpenses
    val totalPaise = if (isFutureYear) 0L else report.totalPaise
    val pct = report.comparisonPct?.takeIf { hasExpenses && report.prevYearTotalPaise > 0L }
    val within = report.monthsWithinBudget
    val budgetCaption = if (
        hasExpenses && report.monthlyBudgetPaise > 0L && within != null && report.elapsedMonths > 0
    ) {
        val standing = if (within == report.elapsedMonths) {
            "within it every month"
        } else {
            "within it in $within of ${report.elapsedMonths} ${if (report.elapsedMonths == 1) "month" else "months"}"
        }
        "${Money.formatRupees(report.monthlyBudgetPaise)} monthly budget · $standing"
    } else {
        null
    }
    val shares = ChartMath.mergeTailShares(report.shares, 6).map { share ->
        YearRibbonUi(label = share.label, paise = share.paise, percent = share.percent)
    }
    val topShare = report.shares.firstOrNull()
    val heaviest = report.heaviestMonth
    val busiest = report.busiestMonth
    val topMerchant = report.merchants.firstOrNull()
    val largestMonth = report.largestTxnMonth
    val largestDay = report.largestTxnDay
    val largestDate = if (largestMonth != null && largestDay != null) {
        "$largestDay ${Dates.monthShort(largestMonth)}"
    } else {
        null
    }
    val stats = listOf(
        YearStatCellUi(
            label = "Heaviest month",
            value = heaviest?.let { Dates.monthName(it.month) } ?: "—",
            detail = heaviest?.let { Money.formatRupees(it.totalPaise) } ?: "—",
        ),
        YearStatCellUi(
            label = "Busiest month",
            value = busiest?.let { Dates.monthName(it.month) } ?: "—",
            detail = busiest?.let { "${it.count} ${if (it.count == 1) "payment" else "payments"}" } ?: "—",
        ),
        YearStatCellUi(
            label = "Monthly average",
            value = if (report.avgPerMonthPaise > 0L) Money.formatRupees(report.avgPerMonthPaise) else "—",
            detail = if (report.elapsedMonths > 0) {
                "over ${report.elapsedMonths} ${if (report.elapsedMonths == 1) "month" else "months"}"
            } else {
                "—"
            },
        ),
        YearStatCellUi(
            label = "Largest payment",
            value = if (report.largestTxnPaise > 0L) Money.formatRupees(report.largestTxnPaise) else "—",
            detail = listOfNotNull(report.largestTxnName, largestDate).joinToString(" · ").ifEmpty { "—" },
        ),
        YearStatCellUi(
            label = "Top category",
            value = topShare?.category?.name ?: "—",
            detail = topShare?.let { "${Money.formatRupees(it.paise)} · ${it.percent}%" } ?: "—",
        ),
        YearStatCellUi(
            label = "Top merchant",
            value = topMerchant?.name ?: report.topMerchantName ?: "—",
            detail = topMerchant?.let { "${Money.formatRupees(it.paise)} · ${it.count}×" } ?: "—",
        ),
    )
    return YearUiState(
        year = year,
        label = "Spent in $year",
        hasExpenses = hasExpenses,
        totalPaise = totalPaise,
        deltaPercent = pct,
        prevYear = year - 1,
        budgetCaption = budgetCaption,
        monthTotals = report.months.map { it.totalPaise },
        monthCounts = report.months.map { it.count },
        elapsedMonths = report.elapsedMonths,
        averageMonthPaise = report.avgPerMonthPaise,
        heaviestMonth = heaviest?.month,
        heaviestMonthPaise = heaviest?.totalPaise ?: 0L,
        currentMonth = if (year == today.year) today.monthValue else null,
        totalCount = report.count,
        hasIncome = hasExpenses && report.hasIncome,
        incomePaise = report.incomePaise,
        keptPaise = report.keptPaise,
        savingsTargetPaise = report.savingsTargetPaise,
        shares = shares,
        shareCountText = "${report.shares.size} ${if (report.shares.size == 1) "category" else "categories"}",
        stats = stats,
        hasCommitted = hasExpenses && report.hasCommitted,
        committedPaise = report.committedPaise,
        everydayPaise = report.everydayPaise,
        committedPercent = report.committedPercent,
        committedCount = report.committedCount,
        everydayCount = report.everydayCount,
        merchants = report.merchants.take(4).map { merchant ->
            YearMerchantUi(name = merchant.name, paise = merchant.paise, count = merchant.count)
        },
        zeroTitle = if (isFutureYear) "Nothing planned yet." else "A quiet year.",
        zeroBody = if (isFutureYear) {
            "When the year arrives, its months will fill in here."
        } else {
            "No expenses were logged in $year. Its months will take shape here once they are."
        },
        nextYear = year + 1,
        canGoNext = year < today.year,
    )
}

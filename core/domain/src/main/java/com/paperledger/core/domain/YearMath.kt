package com.paperledger.core.domain

import com.paperledger.core.date.Dates
import com.paperledger.core.model.Category
import com.paperledger.core.model.Txn
import com.paperledger.core.model.TxnType
import com.paperledger.core.money.Money
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** One month inside the year report. */
data class MonthSlice(val month: Int, val totalPaise: Long, val count: Int) {
    val hasSpending: Boolean get() = totalPaise > 0L
}

/** One merchant inside the year report: total spent and how many payments went to them. */
data class MerchantShare(val name: String, val paise: Long, val count: Int)

/** Everything The Year needs: totals, twelve month slices, leaders, income and the YoY line. */
data class YearReport(
    val year: Int,
    val totalPaise: Long,
    val count: Int,
    /** Twelve entries, January..December; months that have not happened yet are zero. */
    val months: List<MonthSlice>,
    val elapsedMonths: Int,
    val avgPerMonthPaise: Long,
    val heaviestMonth: MonthSlice?,
    val prevYearTotalPaise: Long,
    val comparisonPct: Int?,
    val shares: List<CategoryShare>,
    val topMerchantName: String?,
    val topMerchantPaise: Long,
    /** Up to five merchants, biggest total first. */
    val merchants: List<MerchantShare>,
    /** The single biggest payment of the year, for the "largest payment" stat. */
    val largestTxnPaise: Long,
    val largestTxnName: String?,
    val largestTxnMonth: Int?,
    val largestTxnDay: Int?,
    /** The month with the most payments (not necessarily the heaviest). */
    val busiestMonth: MonthSlice?,
    val incomePaise: Long,
    val incomeCount: Int,
    /** Income minus expenses for the year (negative when more went out than came in). */
    val keptPaise: Long,
    /** Share of income kept, 0..100; null when there is no income or nothing was kept. */
    val keptPct: Int?,
    /** Monthly budget supplied when building the report; 0 when none was given. */
    val monthlyBudgetPaise: Long = 0L,
    /**
     * Elapsed months whose spending stayed at or under [monthlyBudgetPaise]; null when no
     * budget was supplied or the year hasn't started yet.
     */
    val monthsWithinBudget: Int? = null,
    /** Expense total linked to autopay plans ("committed"); the rest is everyday spending. */
    val committedPaise: Long = 0L,
    /** Savings target for the elapsed months (monthly target × elapsed); 0 when none is set. */
    val savingsTargetPaise: Long = 0L,
    /** Kept amount as a percentage of the savings target, rounded; null when there is no target. */
    val savingsTargetPct: Int? = null,
    val committedCount: Int = 0,
    val everydayCount: Int = 0,
) {
    val hasExpenses: Boolean get() = totalPaise > 0L
    val hasIncome: Boolean get() = incomePaise > 0L

    /** Everyday spending: everything that wasn't logged from an autopay plan. */
    val everydayPaise: Long get() = totalPaise - committedPaise
    val hasCommitted: Boolean get() = committedPaise > 0L
    val committedPercent: Int get() = if (totalPaise > 0L) Math.round(committedPaise * 100.0 / totalPaise).toInt() else 0
}

/** Pure, read-only aggregation for the year view. Mirrors MonthMath's rules (largest-remainder shares). */
object YearMath {

    fun buildYearReport(
        year: Int,
        transactions: List<Txn>,
        categories: List<Category>,
        today: LocalDate,
        zone: ZoneId = ZoneId.systemDefault(),
        monthlyBudgetPaise: Long = 0L,
        monthlySavingsTargetPaise: Long = 0L,
    ): YearReport {
        val startMillis = Dates.millisOf(LocalDate.of(year, 1, 1), LocalTime.MIDNIGHT, zone)
        val endMillis = Dates.millisOf(LocalDate.of(year + 1, 1, 1), LocalTime.MIDNIGHT, zone)
        val prevStart = Dates.millisOf(LocalDate.of(year - 1, 1, 1), LocalTime.MIDNIGHT, zone)
        val elapsed = when {
            year < today.year -> 12
            year == today.year -> today.monthValue
            else -> 0
        }

        val totals = LongArray(12)
        val counts = IntArray(12)
        var total = 0L
        var count = 0
        var prevTotal = 0L
        var committed = 0L
        var committedCount = 0
        var income = 0L
        var incomeCount = 0
        val byCategory = LinkedHashMap<String, Long>()
        val categoryCounts = HashMap<String, Int>()
        val byMerchant = HashMap<String, Long>()
        val merchantCounts = HashMap<String, Int>()
        val categoryById = categories.associateBy { it.id }
        var largestPaise = 0L
        var largestName: String? = null
        var largestMonth: Int? = null
        var largestDay: Int? = null

        for (t in transactions) {
            if (t.type == TxnType.EXPENSE && t.timestamp >= prevStart && t.timestamp < startMillis) {
                prevTotal += t.amountPaise
                continue
            }
            if (t.timestamp < startMillis || t.timestamp >= endMillis) continue
            if (t.type == TxnType.INCOME) {
                income += t.amountPaise
                incomeCount++
                continue
            }
            if (t.type != TxnType.EXPENSE) continue
            val m = Dates.dateOfMillis(t.timestamp, zone).monthValue
            if (m !in 1..12) continue
            totals[m - 1] += t.amountPaise
            counts[m - 1] += 1
            total += t.amountPaise
            count += 1
            if (t.autopayId != null) {
                committed += t.amountPaise
                committedCount++
            }
            byCategory[t.categoryId] = (byCategory[t.categoryId] ?: 0L) + t.amountPaise
            categoryCounts[t.categoryId] = (categoryCounts[t.categoryId] ?: 0) + 1
            val name = t.merchant.trim().ifEmpty { categoryById[t.categoryId]?.name ?: "Payment" }
            byMerchant[name] = (byMerchant[name] ?: 0L) + t.amountPaise
            merchantCounts[name] = (merchantCounts[name] ?: 0) + 1
            if (t.amountPaise > largestPaise) {
                largestPaise = t.amountPaise
                largestName = name
                largestMonth = m
                largestDay = Dates.dateOfMillis(t.timestamp, zone).dayOfMonth
            }
        }

        val months = (1..12).map { m ->
            if (m <= elapsed) MonthSlice(m, totals[m - 1], counts[m - 1])
            else MonthSlice(m, 0L, 0)
        }
        val heaviest = months.take(elapsed).filter { it.hasSpending }
            .fold<MonthSlice, MonthSlice?>(null) { best, slice ->
                if (best == null || slice.totalPaise > best.totalPaise) slice else best
            }

        // Category shares, in the same style as The Month: "Other" stays last, largest first.
        val otherId = Categories.otherFor(TxnType.EXPENSE)
        val entries = byCategory.mapNotNull { (id, amount) -> categoryById[id]?.let { it to amount } }
        val sorted = entries.filter { it.first.id != otherId }
            .sortedWith(compareByDescending<Pair<Category, Long>> { it.second }.thenBy { it.first.sortOrder })
        val other = entries.firstOrNull { it.first.id == otherId }
        val ordered = if (other != null) sorted + other else sorted
        val percents = MonthMath.allocatePercents(ordered.map { it.second }, total)
        val shares = ordered.mapIndexed { i, (category, amount) ->
            CategoryShare(category, amount, percents[i], categoryCounts[category.id] ?: 0)
        }

        val topMerchant = byMerchant.maxByOrNull { it.value }
        val merchants = byMerchant.entries
            .sortedWith(
                compareByDescending<Map.Entry<String, Long>> { it.value }
                    .thenByDescending { merchantCounts[it.key] ?: 0 }
                    .thenBy { it.key },
            )
            .take(5)
            .map { MerchantShare(it.key, it.value, merchantCounts[it.key] ?: 0) }
        val busiest = months.take(elapsed).filter { it.count > 0 }
            .fold<MonthSlice, MonthSlice?>(null) { best, slice -> if (best == null || slice.count > best.count) slice else best }
        val pct = if (prevTotal > 0L) Math.round((total - prevTotal) * 100.0 / prevTotal).toInt() else null
        val kept = income - total
        val keptPct = if (income > 0L && kept >= 0L) Math.round(kept * 100.0 / income).toInt() else null
        val savingsTarget = if (monthlySavingsTargetPaise > 0L && elapsed > 0) monthlySavingsTargetPaise * elapsed else 0L
        val savingsTargetPct = if (savingsTarget > 0L) Math.round(kept * 100.0 / savingsTarget).toInt() else null

        return YearReport(
            year = year,
            totalPaise = total,
            count = count,
            months = months,
            elapsedMonths = elapsed,
            avgPerMonthPaise = if (elapsed > 0) Money.divideRoundedToRupee(total, elapsed) else 0L,
            heaviestMonth = heaviest,
            prevYearTotalPaise = prevTotal,
            comparisonPct = pct,
            shares = shares,
            topMerchantName = topMerchant?.key,
            topMerchantPaise = topMerchant?.value ?: 0L,
            merchants = merchants,
            largestTxnPaise = largestPaise,
            largestTxnName = largestName,
            largestTxnMonth = largestMonth,
            largestTxnDay = largestDay,
            busiestMonth = busiest,
            incomePaise = income,
            incomeCount = incomeCount,
            keptPaise = kept,
            keptPct = keptPct,
            monthlyBudgetPaise = monthlyBudgetPaise.coerceAtLeast(0L),
            monthsWithinBudget = if (monthlyBudgetPaise > 0L && elapsed > 0) {
                months.take(elapsed).count { it.totalPaise <= monthlyBudgetPaise }
            } else null,
            committedPaise = committed,
            savingsTargetPaise = savingsTarget,
            savingsTargetPct = savingsTargetPct,
            committedCount = committedCount,
            everydayCount = count - committedCount,
        )
    }

    /** Short month name for the twelve columns, e.g. ["Jan", "Feb", …]. */
    fun monthInitials(): List<String> = (1..12).map { Dates.monthShort(it) }
}

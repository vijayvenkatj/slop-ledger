package com.paperledger.core.domain

import com.paperledger.core.model.Category
import com.paperledger.core.model.Txn
import com.paperledger.core.model.TxnType
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.floor
import com.paperledger.core.money.Money

data class DaySpend(val day: Int, val paise: Long)

data class CategoryShare(
    val category: Category,
    val paise: Long,
    val percent: Int,
    val count: Int = 0,
)

data class MonthReport(
    val year: Int,
    val month: Int,
    val totalPaise: Long,
    val count: Int,
    /** Expense total for each day of the month (index 0 = day 1). */
    val dailyTotals: List<Long>,
    val prevYear: Int,
    val prevMonth: Int,
    val prevTotalPaise: Long,
    /** Whole-percent change vs previous month; null when previous month has no expenses. */
    val comparisonPct: Int?,
    /** Days elapsed so far (current month), full month (past), 0 (future). */
    val elapsedDays: Int,
    val avgPerElapsedDayPaise: Long,
    val noSpendDays: Int,
    val heaviest: DaySpend?,
    val maxDayPaise: Long,
    val shares: List<CategoryShare>,
    val dayCount: Int,
    /** Expense total linked to autopay plans ("committed"); the rest is everyday spending. */
    val committedPaise: Long = 0L,
    /** Projected month-end total from the pace so far (current month only; 0 otherwise). */
    val projectedTotalPaise: Long = 0L,
    val dailyCounts: List<Int> = List(dayCount) { 0 },
    val committedCount: Int = 0,
    val everydayCount: Int = 0,
) {
    val hasExpenses: Boolean get() = totalPaise > 0
    val isFutureMonth: Boolean get() = elapsedDays == 0

    /** Everyday spending: everything that wasn't logged from an autopay plan. */
    val everydayPaise: Long get() = totalPaise - committedPaise
    val hasCommitted: Boolean get() = committedPaise > 0L

    /** Share of the month's spending that came from autopay plans, 0..100. */
    val committedPercent: Int get() = if (totalPaise > 0L) Math.round(committedPaise * 100.0 / totalPaise).toInt() else 0

    fun barFor(day: Int): Long = dailyTotals.getOrElse(day - 1) { 0L }

    fun isFutureDay(day: Int): Boolean = day > elapsedDays
    fun isToday(day: Int): Boolean = day == elapsedDays && elapsedDays < dayCount
}

object MonthMath {

    fun currentMonth(today: LocalDate): Pair<Int, Int> = today.year to today.monthValue

    fun buildReport(
        year: Int,
        month: Int,
        transactions: List<Txn>,
        categories: List<Category>,
        today: LocalDate,
        zone: ZoneId = ZoneId.systemDefault(),
    ): MonthReport {
        val ym = YearMonth.of(year, month)
        val days = ym.lengthOfMonth()
        val currentYm = YearMonth.from(today)
        val elapsed = when {
            ym == currentYm -> today.dayOfMonth
            ym.isBefore(currentYm) -> days
            else -> 0
        }

        val curRange = monthRange(ym, zone)
        val expenseTxns = transactions.filter { it.type == TxnType.EXPENSE && it.timestamp in curRange }
        val daily = LongArray(days)
        val dailyCounts = IntArray(days)
        for (t in expenseTxns) {
            val d = dayOfMonth(t.timestamp, zone)
            if (d in 1..days) {
                daily[d - 1] += t.amountPaise
                dailyCounts[d - 1] += 1
            }
        }
        val total = expenseTxns.sumOf { it.amountPaise }
        val committed = expenseTxns.filter { it.autopayId != null }.sumOf { it.amountPaise }
        val committedCount = expenseTxns.count { it.autopayId != null }
        val everydayCount = expenseTxns.size - committedCount
        // Current month only: what the month is on track for at the pace so far.
        val projected = if (ym == currentYm && elapsed > 0 && total > 0L) {
            Money.roundToRupee(total * days / elapsed)
        } else 0L

        val prev = ym.minusMonths(1)
        val prevRange = monthRange(prev, zone)
        val prevTotal = transactions
            .filter { it.type == TxnType.EXPENSE && it.timestamp in prevRange }
            .sumOf { it.amountPaise }

        val pct = if (prevTotal > 0) {
            Math.round((total - prevTotal) * 100.0 / prevTotal).toInt()
        } else null

        var heaviest: DaySpend? = null
        for (d in 1..elapsed.coerceAtMost(days)) {
            val v = daily[d - 1]
            if (v > 0 && (heaviest == null || v > heaviest.paise)) heaviest = DaySpend(d, v)
        }
        val noSpend = (1..elapsed.coerceAtMost(days)).count { daily[it - 1] == 0L }

        // Category totals (expenses only), keyed by category id.
        val totalsByCategory = LinkedHashMap<String, Long>()
        val countsByCategory = HashMap<String, Int>()
        for (t in expenseTxns) {
            totalsByCategory[t.categoryId] = (totalsByCategory[t.categoryId] ?: 0L) + t.amountPaise
            countsByCategory[t.categoryId] = (countsByCategory[t.categoryId] ?: 0) + 1
        }

        val catById = categories.associateBy { it.id }
        val otherId = "cat_expense_other"
        val entries = totalsByCategory.mapNotNull { (id, amount) ->
            val c = catById[id] ?: return@mapNotNull null
            c to amount
        }
        val sorted = entries.filter { it.first.id != otherId }.sortedWith(
            compareByDescending<Pair<Category, Long>> { it.second }.thenBy { it.first.sortOrder }
        )
        val other = entries.firstOrNull { it.first.id == otherId }
        val ordered = if (other != null) sorted + other else sorted
        val percents = allocatePercents(ordered.map { it.second }, total)
        val shares = ordered.mapIndexed { i, (c, amount) ->
            CategoryShare(c, amount, percents[i], countsByCategory[c.id] ?: 0)
        }

        return MonthReport(
            year = year,
            month = month,
            totalPaise = total,
            count = expenseTxns.size,
            dailyTotals = daily.toList(),
            prevYear = prev.year,
            prevMonth = prev.monthValue,
            prevTotalPaise = prevTotal,
            comparisonPct = pct,
            elapsedDays = elapsed,
            avgPerElapsedDayPaise = if (elapsed > 0) com.paperledger.core.money.Money.divideRoundedToRupee(total, elapsed) else 0L,
            noSpendDays = noSpend,
            heaviest = heaviest,
            maxDayPaise = daily.maxOrNull() ?: 0L,
            shares = shares,
            dayCount = days,
            committedPaise = committed,
            projectedTotalPaise = projected,
            dailyCounts = dailyCounts.toList(),
            committedCount = committedCount,
            everydayCount = everydayCount,
        )
    }

    fun merchantShares(
        expenses: List<Txn>,
        categories: List<Category>,
        limit: Int = 4,
    ): List<MerchantShare> {
        if (limit <= 0) return emptyList()
        val categoryNames = categories.associate { it.id to it.name }
        val totals = HashMap<String, Long>()
        val counts = HashMap<String, Int>()
        for (t in expenses) {
            if (t.type != TxnType.EXPENSE) continue
            val name = t.merchant.trim().ifEmpty { categoryNames[t.categoryId] ?: "Payment" }
            totals[name] = (totals[name] ?: 0L) + t.amountPaise
            counts[name] = (counts[name] ?: 0) + 1
        }
        return totals.entries
            .sortedWith(
                compareByDescending<Map.Entry<String, Long>> { it.value }
                    .thenByDescending { counts[it.key] ?: 0 }
                    .thenBy { it.key },
            )
            .take(limit)
            .map { MerchantShare(it.key, it.value, counts[it.key] ?: 0) }
    }

    /**
     * Largest-remainder rounding: whole percentages that sum to exactly 100 when total > 0.
     */
    fun allocatePercents(amounts: List<Long>, total: Long): List<Int> {
        if (amounts.isEmpty() || total <= 0) return amounts.map { 0 }
        val exact = amounts.map { it * 100.0 / total }
        val floors = exact.map { floor(it).toInt() }.toMutableList()
        var remaining = 100 - floors.sum()
        if (remaining > 0) {
            val order = exact.indices.sortedWith(
                compareByDescending<Int> { exact[it] - floors[it] }
                    .thenByDescending { amounts[it] }
                    .thenBy { it }
            )
            var i = 0
            while (remaining > 0) {
                floors[order[i % order.size]] += 1
                remaining -= 1
                i += 1
            }
        }
        return floors
    }

    /**
     * Epoch-millis range covering a calendar month in [zone] (DST-safe: both ends are local
     * midnights). Compute it once per loop and test `timestamp in range` — no per-transaction
     * Instant.atZone conversion.
     */
    fun monthRange(ym: YearMonth, zone: ZoneId = ZoneId.systemDefault()): LongRange {
        val start = ym.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val end = ym.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return start until end
    }

    private fun dayOfMonth(timestamp: Long, zone: ZoneId): Int =
        com.paperledger.core.date.Dates.dateOfMillis(timestamp, zone).dayOfMonth

    /** Pulse foot labels, e.g. ["1 Dec", "8", "15", "22", "29", "31 Dec"]. */
    fun pulseFootLabels(year: Int, month: Int): List<String> {
        val last = YearMonth.of(year, month).lengthOfMonth()
        val short = com.paperledger.core.date.Dates.monthShort(month)
        return pulseFootDays(year, month).mapIndexed { i, d ->
            when {
                i == 0 -> "$d $short"
                d == last -> "$d $short"
                else -> "$d"
            }
        }
    }

    /** Days that carry a tick label on the pulse: 1, 8, 15, 22, 29 and the last day of the month. */
    fun pulseFootDays(year: Int, month: Int): List<Int> {
        val last = YearMonth.of(year, month).lengthOfMonth()
        return listOf(1, 8, 15, 22, 29).filter { it < last } + last
    }
}

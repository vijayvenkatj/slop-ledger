package com.paperledger.core.domain

import com.paperledger.core.model.Category
import java.time.YearMonth

data class ChartShare(
    val category: Category?,
    val label: String,
    val paise: Long,
    val percent: Int,
    val count: Int,
    val isMerged: Boolean,
) {
    val name: String get() = label
    val displayName: String get() = label
}

data class KeptPercents(val keptPercent: Int, val spentPercent: Int)

object ChartMath {

    fun mergeTailShares(shares: List<CategoryShare>, limit: Int = 6): List<ChartShare> {
        if (shares.isEmpty()) return emptyList()
        val effectiveLimit = limit.coerceAtLeast(1)
        if (shares.size <= effectiveLimit) {
            return shares.map { share ->
                ChartShare(
                    category = share.category,
                    label = share.category.name,
                    paise = share.paise,
                    percent = share.percent,
                    count = share.count,
                    isMerged = false,
                )
            }
        }
        val ranked = shares.withIndex()
            .sortedWith(
                compareByDescending<IndexedValue<CategoryShare>> { it.value.paise }
                    .thenBy { it.index },
            )
            .map { it.value }
        val retainedCount = effectiveLimit - 1
        val retained = ranked.take(retainedCount)
        val tail = ranked.drop(retainedCount)
        val mergedPaise = tail.sumOf { it.paise }
        val mergedCount = tail.sumOf { it.count }
        val realOtherInTail = tail.firstOrNull { it.category.id == Categories.OTHER }
        val realOtherRetained = retained.firstOrNull { it.category.id == Categories.OTHER }
        val mergedLabel = when {
            realOtherInTail != null && tail.size > 1 -> "Other + ${tail.size - 1}"
            realOtherRetained != null -> "Other + ${tail.size}"
            else -> "Other"
        }
        val amounts = retained.map { it.paise } + mergedPaise
        val percents = MonthMath.allocatePercents(amounts, amounts.sum())
        val kept = retained.mapIndexed { index, share ->
            ChartShare(
                category = share.category,
                label = share.category.name,
                paise = share.paise,
                percent = percents[index],
                count = share.count,
                isMerged = false,
            )
        }
        val merged = ChartShare(
            category = realOtherInTail?.category,
            label = mergedLabel,
            paise = mergedPaise,
            percent = percents.last(),
            count = mergedCount,
            isMerged = true,
        )
        return kept + merged
    }

    fun calendarLevel(frac: Float): Int = when {
        frac.isNaN() || frac <= 0f -> 0
        frac <= 0.25f -> 1
        frac <= 0.50f -> 2
        frac <= 0.75f -> 3
        else -> 4
    }

    fun calendarLevel(value: Long, max: Long): Int {
        if (max <= 0L || value <= 0L) return 0
        return calendarLevel((value.toDouble() / max.toDouble()).toFloat())
    }

    fun firstWeekdayOffset(yearMonth: YearMonth): Int = yearMonth.atDay(1).dayOfWeek.value - 1

    fun firstWeekdayOffset(year: Int, month: Int): Int = firstWeekdayOffset(YearMonth.of(year, month))

    fun monthGridCells(yearMonth: YearMonth): List<Int?> {
        val days = yearMonth.lengthOfMonth()
        val leading = firstWeekdayOffset(yearMonth)
        val total = ((leading + days + 6) / 7) * 7
        return List(total) { index ->
            val day = index - leading + 1
            if (day in 1..days) day else null
        }
    }

    fun monthGridCells(year: Int, month: Int): List<Int?> = monthGridCells(YearMonth.of(year, month))

    fun monthGridLeadingBlanks(yearMonth: YearMonth): Int = firstWeekdayOffset(yearMonth)

    fun monthGridTrailingBlanks(yearMonth: YearMonth): Int {
        val days = yearMonth.lengthOfMonth()
        val leading = firstWeekdayOffset(yearMonth)
        return (7 - (leading + days) % 7) % 7
    }

    fun barFraction(value: Long, maxValue: Long): Float {
        if (maxValue <= 0L || value <= 0L) return 0f
        return (value.toDouble() / maxValue.toDouble()).toFloat().coerceIn(0f, 1f)
    }

    fun barHeightPx(
        fraction: Float,
        plotHeightPx: Float,
        headroomPx: Float,
        minBarPx: Float = 0f,
    ): Float {
        if (plotHeightPx <= 0f || fraction.isNaN() || fraction <= 0f) return 0f
        val usable = (plotHeightPx - headroomPx).coerceAtLeast(0f)
        return maxOf(minBarPx, fraction.coerceIn(0f, 1f) * usable).coerceAtMost(plotHeightPx)
    }

    fun paceFraction(dayOfMonth: Int, daysInMonth: Int): Float {
        if (daysInMonth <= 0 || dayOfMonth <= 0) return 0f
        return (dayOfMonth.toFloat() / daysInMonth.toFloat()).coerceIn(0f, 1f)
    }

    fun keptPercents(incomePaise: Long, spentPaise: Long, keptPaise: Long): KeptPercents? {
        if (incomePaise <= 0L) return null
        if (keptPaise < 0L) {
            return KeptPercents(
                keptPercent = 0,
                spentPercent = Math.round(spentPaise * 100.0 / incomePaise).toInt(),
            )
        }
        val keptPercent = Math.round(keptPaise * 100.0 / incomePaise).toInt()
        return KeptPercents(keptPercent = keptPercent, spentPercent = 100 - keptPercent)
    }
}

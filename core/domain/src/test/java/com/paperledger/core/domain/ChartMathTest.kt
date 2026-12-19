package com.paperledger.core.domain

import com.paperledger.core.date.Dates
import com.paperledger.core.model.Category
import com.paperledger.core.model.Txn
import com.paperledger.core.model.TxnType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId

class ChartMathTest {

    private val zone = ZoneId.of("Asia/Kolkata")
    private val today = LocalDate.of(2026, 12, 17)

    private fun category(id: String, name: String, order: Int) =
        Category(id, name, TxnType.EXPENSE, false, order)

    private fun txn(
        id: String,
        merchant: String,
        categoryId: String,
        paise: Long,
        date: LocalDate = today,
        type: TxnType = TxnType.EXPENSE,
        autopayId: String? = null,
    ) = Txn(
        id = id,
        type = type,
        amountPaise = paise,
        merchant = merchant,
        categoryId = categoryId,
        note = "",
        timestamp = Dates.millisOf(date, LocalTime.NOON, zone),
        autopayId = autopayId,
    )

    @Test fun `bar fraction handles zero max, clamping and small values`() {
        assertEquals(0f, ChartMath.barFraction(500L, 0L), 0f)
        assertEquals(0f, ChartMath.barFraction(500L, -10L), 0f)
        assertEquals(0f, ChartMath.barFraction(0L, 1000L), 0f)
        assertEquals(0f, ChartMath.barFraction(-5L, 1000L), 0f)
        assertEquals(0.5f, ChartMath.barFraction(500L, 1000L), 0.0001f)
        assertEquals(1f, ChartMath.barFraction(2000L, 1000L), 0f)
        assertEquals(0.01f, ChartMath.barFraction(1L, 100L), 0.0001f)
        assertEquals(48f, ChartMath.barHeightPx(0.5f, 100f, 4f, 4f), 0.0001f)
        assertEquals(4f, ChartMath.barHeightPx(0.01f, 100f, 4f, 4f), 0.0001f)
        assertEquals(96f, ChartMath.barHeightPx(1f, 100f, 4f, 4f), 0.0001f)
    }

    @Test fun `calendar level boundaries and safe max`() {
        assertEquals(0, ChartMath.calendarLevel(0f))
        assertEquals(1, ChartMath.calendarLevel(0.01f))
        assertEquals(1, ChartMath.calendarLevel(0.25f))
        assertEquals(2, ChartMath.calendarLevel(0.2501f))
        assertEquals(2, ChartMath.calendarLevel(0.50f))
        assertEquals(3, ChartMath.calendarLevel(0.5001f))
        assertEquals(3, ChartMath.calendarLevel(0.75f))
        assertEquals(4, ChartMath.calendarLevel(0.7501f))
        assertEquals(4, ChartMath.calendarLevel(1f))
        assertEquals(4, ChartMath.calendarLevel(1.5f))
        assertEquals(0, ChartMath.calendarLevel(-0.2f))
        assertEquals(0, ChartMath.calendarLevel(500L, 0L))
        assertEquals(0, ChartMath.calendarLevel(500L, -5L))
        assertEquals(0, ChartMath.calendarLevel(0L, 1000L))
        assertEquals(1, ChartMath.calendarLevel(250L, 1000L))
        assertEquals(2, ChartMath.calendarLevel(500L, 1000L))
        assertEquals(3, ChartMath.calendarLevel(750L, 1000L))
        assertEquals(4, ChartMath.calendarLevel(751L, 1000L))
        assertEquals(4, ChartMath.calendarLevel(2000L, 1000L))
    }

    @Test fun `weekday offset and grid cells cover leap, short and all start weekdays`() {
        assertEquals(1, ChartMath.firstWeekdayOffset(YearMonth.of(2026, 12)))
        assertEquals(6, ChartMath.firstWeekdayOffset(YearMonth.of(2026, 2)))
        assertEquals(0, ChartMath.firstWeekdayOffset(YearMonth.of(2027, 2)))
        assertEquals(1, ChartMath.firstWeekdayOffset(2028, 2))

        val dec = ChartMath.monthGridCells(2026, 12)
        assertEquals(35, dec.size)
        assertEquals(0, dec.size % 7)
        assertEquals(listOf(null, 1), dec.take(2))
        assertEquals(31, dec.drop(1).take(31).last())
        assertEquals(3, ChartMath.monthGridTrailingBlanks(YearMonth.of(2026, 12)))
        assertTrue(dec.takeLast(3).all { it == null })

        val feb2026 = ChartMath.monthGridCells(2026, 2)
        assertEquals(28, YearMonth.of(2026, 2).lengthOfMonth())
        assertEquals(35, feb2026.size)
        assertEquals(6, feb2026.take(6).count { it == null })
        assertEquals(28, feb2026.filterNotNull().last())
        assertEquals(1, ChartMath.monthGridTrailingBlanks(YearMonth.of(2026, 2)))

        val feb2027 = ChartMath.monthGridCells(2027, 2)
        assertEquals(28, feb2027.size)
        assertEquals(1, feb2027.first())
        assertEquals(28, feb2027.last())
        assertEquals(0, ChartMath.monthGridLeadingBlanks(YearMonth.of(2027, 2)))
        assertEquals(0, ChartMath.monthGridTrailingBlanks(YearMonth.of(2027, 2)))

        val feb2028 = ChartMath.monthGridCells(2028, 2)
        assertEquals(35, feb2028.size)
        assertEquals(1, feb2028.filterNotNull().first())
        assertEquals(29, feb2028.filterNotNull().last())
        assertEquals(5, ChartMath.monthGridTrailingBlanks(YearMonth.of(2028, 2)))
        assertEquals((1..29).toList(), feb2028.filterNotNull())

        val nov2026 = ChartMath.monthGridCells(2026, 11)
        assertEquals(0, nov2026.size % 7)
        assertEquals(6, ChartMath.firstWeekdayOffset(YearMonth.of(2026, 11)))
        assertEquals(30, nov2026.filterNotNull().size)
        assertEquals(7 * 6, nov2026.size)
    }

    @Test fun `merge tail keeps six or fewer shares unchanged`() {
        val shares = (1..6).map { index ->
            val c = category("c$index", "Cat $index", index)
            CategoryShare(c, 1000L * index, 10 + index, index)
        }
        val merged = ChartMath.mergeTailShares(shares)
        assertEquals(6, merged.size)
        assertEquals(shares.map { it.category }, merged.map { it.category })
        assertEquals(shares.map { it.paise }, merged.map { it.paise })
        assertEquals(shares.map { it.percent }, merged.map { it.percent })
        assertEquals(shares.map { it.count }, merged.map { it.count })
        assertTrue(merged.none { it.isMerged })
        assertEquals(shares.map { it.category.name }, merged.map { it.label })
    }

    @Test fun `merge tail combines ranks six and beyond with largest remainder percents`() {
        val shares = (1..7).map { index ->
            val c = category("c$index", "Cat $index", index)
            CategoryShare(c, 4900L - index * 600L, 0, index)
        }
        val merged = ChartMath.mergeTailShares(shares)
        assertEquals(6, merged.size)
        assertEquals(5, merged.dropLast(1).size)
        assertFalse(merged.dropLast(1).any { it.isMerged })
        val other = merged.last()
        assertTrue(other.isMerged)
        assertEquals("Other", other.label)
        assertNull(other.category)
        assertEquals(shares[5].paise + shares[6].paise, other.paise)
        assertEquals(shares[5].count + shares[6].count, other.count)
        assertEquals(shares.sumOf { it.paise }, merged.sumOf { it.paise })
        assertEquals(100, merged.sumOf { it.percent })
        val expected = MonthMath.allocatePercents(merged.map { it.paise }, merged.sumOf { it.paise })
        assertEquals(expected, merged.map { it.percent })
        assertEquals(shares.take(5).map { it.paise }, merged.take(5).map { it.paise })
        assertEquals(shares.take(5).map { it.count }, merged.take(5).map { it.count })
    }

    @Test fun `merge tail recognises a real other category and is deterministic on ties`() {
        val realOther = Category(Categories.OTHER, "Other", TxnType.EXPENSE, true, 8)
        val shares = listOf(
            CategoryShare(category("a", "Alpha", 0), 500L, 0, 1),
            CategoryShare(category("b", "Beta", 1), 500L, 0, 1),
            CategoryShare(category("c", "Gamma", 2), 400L, 0, 2),
            CategoryShare(category("d", "Delta", 3), 300L, 0, 3),
            CategoryShare(category("e", "Epsilon", 4), 200L, 0, 4),
            CategoryShare(category("f", "Zeta", 5), 100L, 0, 5),
            CategoryShare(category("g", "Eta", 6), 50L, 0, 2),
            CategoryShare(realOther, 50L, 0, 4),
        )
        val merged = ChartMath.mergeTailShares(shares, limit = 6)
        assertEquals(6, merged.size)
        assertEquals(listOf("Alpha", "Beta", "Gamma", "Delta", "Epsilon"), merged.take(5).map { it.label })
        val other = merged.last()
        assertEquals("Other + 2", other.label)
        assertTrue(other.isMerged)
        assertEquals(Categories.OTHER, other.category?.id)
        assertEquals(200L, other.paise)
        assertEquals(11, other.count)
        assertEquals(100, merged.sumOf { it.percent })
        val again = ChartMath.mergeTailShares(shares.shuffled(java.util.Random(7)), limit = 6)
        assertEquals(merged.map { it.paise }, again.map { it.paise })
        assertEquals(100, again.sumOf { it.percent })
        val limited = ChartMath.mergeTailShares(shares, limit = 3)
        assertEquals(3, limited.size)
        assertEquals(100, limited.sumOf { it.percent })
        assertEquals(2100L, limited.sumOf { it.paise })
        assertEquals(1100L, limited.last().paise)
        assertTrue(ChartMath.mergeTailShares(emptyList()).isEmpty())
    }

    @Test fun `pace fraction handles zero, mid month and clamping`() {
        assertEquals(0f, ChartMath.paceFraction(0, 31), 0f)
        assertEquals(0f, ChartMath.paceFraction(10, 0), 0f)
        assertEquals(0f, ChartMath.paceFraction(-1, 31), 0f)
        assertEquals(17f / 31f, ChartMath.paceFraction(17, 31), 0.0001f)
        assertEquals(1f, ChartMath.paceFraction(31, 31), 0f)
        assertEquals(1f, ChartMath.paceFraction(40, 31), 0f)
        assertEquals(1f, ChartMath.paceFraction(17, 17), 0f)
    }

    @Test fun `daily counts and category counts match the sample month`() {
        val seed = SampleData.build(today, zone)
        val report = MonthMath.buildReport(2026, 12, seed.transactions, Categories.seeds(), today, zone)
        assertEquals(31, report.dailyCounts.size)
        assertEquals(24, report.dailyCounts.sum())
        assertEquals(report.count, report.dailyCounts.sum())
        val byDay = seed.transactions
            .filter { it.type == TxnType.EXPENSE && Dates.dateOfMillis(it.timestamp, zone).monthValue == 12 }
            .groupBy { Dates.dateOfMillis(it.timestamp, zone).dayOfMonth }
        for (day in 1..31) {
            assertEquals(byDay[day]?.size ?: 0, report.dailyCounts[day - 1])
        }
        assertEquals(report.noSpendDays, report.dailyCounts.take(report.elapsedDays).count { it == 0 })
        assertEquals(0, report.dailyCounts[17])
        assertTrue(report.dailyCounts[16] > 0)

        assertEquals(report.count, report.shares.sumOf { it.count })
        val byCategory = seed.transactions
            .filter { it.type == TxnType.EXPENSE && Dates.dateOfMillis(it.timestamp, zone).monthValue == 12 }
            .groupBy { it.categoryId }
            .mapValues { entry -> entry.value.size }
        report.shares.forEach { share ->
            assertEquals(byCategory[share.category.id] ?: 0, share.count)
        }
        assertEquals(report.count, report.committedCount + report.everydayCount)
        assertEquals(0, report.committedCount)
        assertEquals(24, report.everydayCount)

        val feb = MonthMath.buildReport(2028, 2, emptyList(), Categories.seeds(), today, zone)
        assertEquals(29, feb.dailyCounts.size)
        assertEquals(29, feb.dailyTotals.size)
        assertTrue(feb.dailyCounts.all { it == 0 })
    }

    @Test fun `year category counts and committed counts are filled`() {
        val seed = SampleData.build(today, zone)
        val report = YearMath.buildYearReport(2026, seed.transactions, Categories.seeds(), today, zone)
        assertEquals(report.count, report.shares.sumOf { it.count })
        assertEquals(24, report.shares.sumOf { it.count })
        val byCategory = seed.transactions
            .filter { it.type == TxnType.EXPENSE && Dates.dateOfMillis(it.timestamp, zone).year == 2026 }
            .groupBy { it.categoryId }
            .mapValues { entry -> entry.value.size }
        report.shares.forEach { share ->
            assertEquals(byCategory[share.category.id] ?: 0, share.count)
        }
        assertEquals(0, report.committedCount)
        assertEquals(24, report.everydayCount)

        val target = seed.transactions.first { it.type == TxnType.EXPENSE }
        val linked = seed.transactions.map { if (it.id == target.id) it.copy(autopayId = "plan-1") else it }
        val planned = YearMath.buildYearReport(2026, linked, Categories.seeds(), today, zone)
        assertEquals(1, planned.committedCount)
        assertEquals(23, planned.everydayCount)
        assertEquals(target.amountPaise, planned.committedPaise)
        val monthPlanned = MonthMath.buildReport(2026, 12, linked, Categories.seeds(), today, zone)
        assertEquals(1, monthPlanned.committedCount)
        assertEquals(23, monthPlanned.everydayCount)
    }

    @Test fun `month merchant shares rank, tie break, fall back and limit`() {
        val cats = listOf(
            category(Categories.FOOD, "Food", 0),
            category(Categories.SHOPPING, "Shopping", 4),
        )
        assertEquals(emptyList<MerchantShare>(), MonthMath.merchantShares(emptyList(), cats))
        assertEquals(emptyList<MerchantShare>(), MonthMath.merchantShares(listOf(txn("a", "X", Categories.FOOD, 100L)), cats, limit = 0))

        val expenses = listOf(
            txn("1", "Zomato", Categories.FOOD, 500L),
            txn("2", " Zomato ", Categories.FOOD, 300L),
            txn("3", "Amazon", Categories.SHOPPING, 800L),
            txn("4", "Amazon", Categories.SHOPPING, 800L),
            txn("5", "Swiggy", Categories.FOOD, 800L),
            txn("6", "Blinkit", Categories.FOOD, 200L),
            txn("7", "", Categories.FOOD, 150L),
            txn("8", "", "unknown", 100L),
            txn("9", "Salary", Categories.FOOD, 99999L, type = TxnType.INCOME),
            txn("10", "  ", Categories.SHOPPING, 50L),
        )
        val top = MonthMath.merchantShares(expenses, cats, limit = 4)
        assertEquals(4, top.size)
        assertEquals("Amazon", top[0].name)
        assertEquals(1600L, top[0].paise)
        assertEquals(2, top[0].count)
        assertEquals("Zomato", top[1].name)
        assertEquals(800L, top[1].paise)
        assertEquals(2, top[1].count)
        assertEquals("Swiggy", top[2].name)
        assertEquals(800L, top[2].paise)
        assertEquals(1, top[2].count)
        assertEquals("Blinkit", top[3].name)
        assertEquals(200L, top[3].paise)

        val all = MonthMath.merchantShares(expenses, cats, limit = 10)
        assertTrue(all.any { it.name == "Food" && it.paise == 150L && it.count == 1 })
        assertTrue(all.any { it.name == "Payment" && it.paise == 100L && it.count == 1 })
        assertTrue(all.any { it.name == "Shopping" && it.paise == 50L && it.count == 1 })
        assertFalse(all.any { it.name == "Salary" })

        val sampleSeed = SampleData.build(today, zone)
        val allDec = sampleSeed.transactions.filter {
            it.type == TxnType.EXPENSE && Dates.dateOfMillis(it.timestamp, zone).monthValue == 12
        }
        val top4 = MonthMath.merchantShares(allDec, Categories.seeds())
        assertEquals(4, top4.size)
        assertEquals("Zomato", top4.first().name)
        assertEquals(276_500L, top4.first().paise)
        assertEquals(5, top4.first().count)
    }

    @Test fun `kept percents cover zero, negative and over income`() {
        assertNull(ChartMath.keptPercents(0L, 100L, -100L))
        val normal = ChartMath.keptPercents(5_400_000L, 2_260_300L, 3_139_700L)
        assertEquals(KeptPercents(58, 42), normal)
        assertEquals(100, normal!!.keptPercent + normal.spentPercent)
        val zeroKept = ChartMath.keptPercents(1_000_000L, 1_000_000L, 0L)
        assertEquals(0, zeroKept!!.keptPercent)
        assertEquals(100, zeroKept.spentPercent)
        val negative = ChartMath.keptPercents(1_000_000L, 1_080_000L, -80_000L)
        assertEquals(0, negative!!.keptPercent)
        assertEquals(108, negative.spentPercent)
        val allKept = ChartMath.keptPercents(1_000_000L, 0L, 1_000_000L)
        assertEquals(100, allKept!!.keptPercent)
        assertEquals(0, allKept.spentPercent)
    }
}

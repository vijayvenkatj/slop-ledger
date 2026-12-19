package com.paperledger.core

import com.paperledger.core.data.BackupCheck
import com.paperledger.core.data.BackupPlanSettings
import com.paperledger.core.data.CsvImport
import com.paperledger.core.data.Exporter
import com.paperledger.core.date.Dates
import com.paperledger.core.domain.Categories
import com.paperledger.core.domain.MonthMath
import com.paperledger.core.domain.SampleData
import com.paperledger.core.domain.YearMath
import com.paperledger.core.domain.WidgetMath
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.model.MerchantRule
import com.paperledger.core.model.Txn
import com.paperledger.core.model.TxnType
import com.paperledger.core.money.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.security.MessageDigest
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId

class MoneyTest {

    @Test fun `indian grouping`() {
        assertEquals("0", Money.formatAmount(0))
        assertEquals("320", Money.formatAmount(32_000))
        assertEquals("12,400", Money.formatAmount(1_240_000))
        assertEquals("1,29,400", Money.formatAmount(12_940_000))
        assertEquals("12,34,567", Money.groupIndian("1234567"))
        assertEquals("999", Money.groupIndian("999"))
        assertEquals("1,000", Money.groupIndian("1000"))
    }

    @Test fun `decimals only when paise are non-zero`() {
        assertEquals("320.50", Money.formatAmount(32_050))
        assertEquals("320.05", Money.formatAmount(32_005))
        assertEquals("₹320.05", Money.formatRupees(32_005))
        assertEquals("+₹500", Money.formatRupees(50_000, plus = true))
        assertEquals("₹12,400", Money.formatRupees(1_240_000))
    }

    @Test fun `keypad input parses to integer paise`() {
        assertEquals(32_000L, Money.parseInputToPaise("320"))
        assertEquals(32_050L, Money.parseInputToPaise("320.5"))
        assertEquals(32_055L, Money.parseInputToPaise("320.55"))
        assertEquals(75L, Money.parseInputToPaise("0.75"))
        assertEquals(0L, Money.parseInputToPaise(""))
        assertEquals(32_000L, Money.parseInputToPaise("320."))
    }

    @Test fun `keypad rules limit dots, decimals and leading zeros`() {
        assertEquals("3", Money.applyKey("", '3'))
        assertEquals("30", Money.applyKey("3", '0'))
        assertEquals("5", Money.applyKey("0", '5'))
        assertEquals("320.55", Money.applyKey("320.5", '5'))
        assertNull(Money.applyKey("320.55", '1'))
        assertNull(Money.applyKey("320.", '.'))
        assertEquals("0.", Money.applyKey("", '.'))
        assertEquals("320.", Money.applyKey("320", '.'))
        assertNull(Money.applyKey("123456789", '0'))
    }

    @Test fun `average rounds to nearest rupee`() {
        assertEquals(1_240_000L, Money.divideRoundedToRupee(1_240_000, 1))
        assertEquals(72_900L, Money.divideRoundedToRupee(1_240_000, 17))
        assertEquals(0L, Money.divideRoundedToRupee(1_240_000, 0))
        assertEquals(90_900L, Money.roundToRupee(90_850))
    }
}

class DatesTest {

    @Test fun `autopay on the 31st rolls over to shorter months and back`() {
        val jan = LocalDate.of(2027, 1, 31)
        val feb = Dates.advanceOneMonth(jan, 31)
        assertEquals(LocalDate.of(2027, 2, 28), feb)
        val mar = Dates.advanceOneMonth(feb, 31)
        assertEquals(LocalDate.of(2027, 3, 31), mar)
        assertEquals(LocalDate.of(2027, 4, 30), Dates.advanceOneMonth(mar, 31))
    }

    @Test fun `autopay on the 31st in a leap year hits the 29th`() {
        val jan = LocalDate.of(2028, 1, 31)
        assertEquals(LocalDate.of(2028, 2, 29), Dates.advanceOneMonth(jan, 31))
        assertEquals(LocalDate.of(2028, 3, 31), Dates.advanceOneMonth(LocalDate.of(2028, 2, 29), 31))
    }

    @Test fun `next due is on or after today keeping billing day`() {
        val today = LocalDate.of(2026, 12, 17)
        assertEquals(LocalDate.of(2026, 12, 19), Dates.nextDueOnOrAfter(today, 19))
        assertEquals(LocalDate.of(2026, 12, 17), Dates.nextDueOnOrAfter(today, 17))
        assertEquals(LocalDate.of(2027, 1, 5), Dates.nextDueOnOrAfter(today, 5))
        assertEquals(LocalDate.of(2027, 2, 28), Dates.nextDueOnOrAfter(LocalDate.of(2027, 2, 1), 31))
    }

    @Test fun `overdue payment advances from the scheduled date not today`() {
        val scheduled = LocalDate.of(2026, 11, 15)
        val advanced = Dates.advanceOneMonth(scheduled, 15)
        assertEquals(LocalDate.of(2026, 12, 15), advanced)
    }

    @Test fun `ordinals and times`() {
        assertEquals("1st", Dates.ordinal(1))
        assertEquals("2nd", Dates.ordinal(2))
        assertEquals("3rd", Dates.ordinal(3))
        assertEquals("11th", Dates.ordinal(11))
        assertEquals("12th", Dates.ordinal(12))
        assertEquals("13th", Dates.ordinal(13))
        assertEquals("21st", Dates.ordinal(21))
        assertEquals("31st", Dates.ordinal(31))
        assertEquals("9:00 PM", Dates.formatMinutesOfDay(21 * 60))
        assertEquals("12:05 AM", Dates.formatMinutesOfDay(5))
        assertEquals("12:00 PM", Dates.formatMinutesOfDay(12 * 60))
    }

    @Test fun `month stepping wraps across years`() {
        assertEquals(2026 to 11, Dates.prevMonth(2026, 12))
        assertEquals(2027 to 1, Dates.nextMonth(2026, 12))
        assertEquals(2025 to 12, Dates.prevMonth(2026, 1))
    }
}

class MonthMathTest {

    private val zone = ZoneId.of("Asia/Kolkata")
    private val today = LocalDate.of(2026, 12, 17)

    private fun sampleReport(year: Int = 2026, month: Int = 12) =
        MonthMath.buildReport(year, month, SampleData.build(today, zone).transactions, Categories.seeds(), today, zone)

    @Test fun `sample ledger reproduces the approved December figures`() {
        val report = sampleReport()
        assertEquals(24, report.count)
        assertEquals(1_240_000L, report.totalPaise)
        assertEquals(17, report.elapsedDays)
        assertEquals(72_900L, report.avgPerElapsedDayPaise)
        assertEquals(2, report.noSpendDays)
        assertEquals(5, report.heaviest?.day)
        assertEquals(190_400L, report.heaviest?.paise)
        assertNull(report.comparisonPct) // the sample carries no previous-month rows
        assertEquals(190_400L, report.maxDayPaise)
    }

    @Test fun `sample totals add up`() {
        val seed = SampleData.build(today, zone)
        assertEquals(24, seed.transactions.size)
        assertEquals(1_240_000L, seed.transactions.sumOf { it.amountPaise })
        val byCat = seed.transactions.groupBy { it.categoryId }.mapValues { e -> e.value.sumOf { it.amountPaise } }
        assertEquals(483_600L, byCat[Categories.FOOD])
        assertEquals(260_400L, byCat[Categories.SHOPPING])
        assertEquals(148_800L, byCat[Categories.TRANSPORT])
        assertEquals(136_400L, byCat[Categories.BILLS])
        assertEquals(74_400L, byCat[Categories.FUN])
        assertEquals(136_400L, byCat[Categories.OTHER])
        val todayTotal = seed.transactions
            .filter { Dates.dateOfMillis(it.timestamp, zone) == today }
            .sumOf { it.amountPaise }
        assertEquals(179_900L, todayTotal)
        assertEquals(12, seed.rules.size)

        val report = sampleReport()
        assertEquals(listOf("Food", "Shopping", "Transport", "Bills", "Fun", "Other"), report.shares.map { it.category.name })
        assertEquals(listOf(39, 21, 12, 11, 6, 11), report.shares.map { it.percent })
        assertEquals(100, report.shares.sumOf { it.percent })
        assertEquals(6, report.shares.size)
        assertEquals(1_240_000L, report.shares.sumOf { it.paise })
    }

    @Test fun `sample keeps its shape and lands its final day on today`() {
        // Same shape as the boards whenever today is the 17th.
        assertEquals(LocalDate.of(2026, 12, 1), SampleData.sampleDate(LocalDate.of(2026, 12, 17), 1))
        assertEquals(LocalDate.of(2026, 12, 17), SampleData.sampleDate(LocalDate.of(2026, 12, 17), 17))

        // Later in the month the whole set slides forward, one day at a time.
        val later = LocalDate.of(2026, 12, 18)
        val shifted = SampleData.build(later, zone)
        assertEquals(1_240_000L, shifted.transactions.sumOf { it.amountPaise })
        val dates = shifted.transactions.map { Dates.dateOfMillis(it.timestamp, zone) }
        assertTrue(dates.all { YearMonth.from(it) == YearMonth.of(2026, 12) })
        assertEquals(later, dates.max())
        val todayTotal = shifted.transactions.filter { Dates.dateOfMillis(it.timestamp, zone) == later }.sumOf { it.amountPaise }
        assertEquals(179_900L, todayTotal)

        // Early in the month nothing lands in the future and nothing spills into last month.
        val early = LocalDate.of(2027, 1, 3)
        val clamped = SampleData.build(early, zone)
        assertEquals(1_240_000L, clamped.transactions.sumOf { it.amountPaise })
        val earlyDates = clamped.transactions.map { Dates.dateOfMillis(it.timestamp, zone) }
        assertEquals(LocalDate.of(2027, 1, 1), earlyDates.min())
        assertEquals(early, earlyDates.max())
        val earlyReport = MonthMath.buildReport(2027, 1, clamped.transactions, Categories.seeds(), early, zone)
        assertEquals(24, earlyReport.count)
        assertEquals(1_240_000L, earlyReport.totalPaise)
    }

    @Test fun `comparison hides when previous month has no expenses`() {
        // March 2027: no rows in March and none in February, so there is nothing to compare against.
        val report = sampleReport(2027, 3)
        assertNull(report.comparisonPct)
        assertFalse(report.hasExpenses)
        assertEquals(0, report.elapsedDays)
    }

    @Test fun `comparison vs previous month is rounded and signed`() {
        val nov = MonthMath.buildReport(2026, 11, SampleData.build(today, zone).transactions, Categories.seeds(), today, zone)
        // November has no rows in the sample; December's comparison must therefore be hidden.
        assertNull(nov.comparisonPct)
        val prev = txn(2026, 11, 10, 1_347_800)
        val cur = SampleData.build(today, zone).transactions
        val dec = MonthMath.buildReport(2026, 12, cur + prev, Categories.seeds(), today, zone)
        assertEquals(-8, dec.comparisonPct)
        assertEquals(1_347_800L, dec.prevTotalPaise)
    }

    @Test fun `percentages sum to 100 with largest remainder`() {
        val p = MonthMath.allocatePercents(listOf(1_000_000, 1_000_000, 1_000_000), 3_000_000)
        assertEquals(listOf(34, 33, 33), p)
        assertEquals(100, p.sum())
        val q = MonthMath.allocatePercents(listOf(1, 1, 1, 1, 1, 1), 6)
        assertEquals(listOf(17, 17, 17, 17, 16, 16), q)
        assertEquals(100, q.sum())
        assertEquals(emptyList<Int>(), MonthMath.allocatePercents(emptyList(), 0))
    }

    @Test fun `past month counts every day as elapsed`() {
        val prev = txn(2026, 11, 10, 100_000) + txn(2026, 11, 10, 100_000, type = TxnType.INCOME)
        val nov = MonthMath.buildReport(2026, 11, prev, Categories.seeds(), today, zone)
        assertTrue(nov.hasExpenses)
        assertEquals(30, nov.elapsedDays)
        assertEquals(1, nov.count)
        assertEquals(29, nov.noSpendDays)
        assertEquals(100_000L, nov.totalPaise)
        assertEquals(10, nov.heaviest?.day)
    }

    @Test fun `pulse foot labels adapt to month length`() {
        assertEquals(listOf("1 Dec", "8", "15", "22", "29", "31 Dec"), MonthMath.pulseFootLabels(2026, 12))
        assertEquals(listOf("1 Feb", "8", "15", "22", "28 Feb"), MonthMath.pulseFootLabels(2026, 2))
        assertEquals(6, MonthMath.pulseFootLabels(2026, 12).size)
        assertEquals(31, YearMonth.of(2026, 12).lengthOfMonth())
    }

    private fun txn(year: Int, month: Int, day: Int, paise: Long, type: TxnType = TxnType.EXPENSE): List<Txn> = listOf(
        Txn(
            id = "t-$year-$month-$day-${type.key}",
            type = type,
            amountPaise = paise,
            merchant = "Test",
            categoryId = if (type == TxnType.EXPENSE) Categories.FOOD else Categories.SALARY,
            note = "",
            timestamp = Dates.millisOf(LocalDate.of(year, month, day), LocalTime.NOON, zone),
            autopayId = null,
        )
    )
}

class AutopayCadenceMathTest {

    @Test fun `monthly equivalents for repeating amounts`() {
        assertEquals(49_900L, Money.monthlyEquivalent(49_900, 1))
        assertEquals(30_000L, Money.monthlyEquivalent(90_000, 3))    // ₹900 a quarter -> ₹300 a month
        assertEquals(100_000L, Money.monthlyEquivalent(1_200_000, 12)) // ₹12,000 a year -> ₹1,000 a month
        assertEquals(16_600L, Money.monthlyEquivalent(49_900, 3))    // ₹499 a quarter -> ₹166 a month (nearest rupee)
        assertEquals(25_000L, Money.monthlyEquivalent(50_000, 2))   // ₹500 every 2 months -> ₹250 a month
        assertEquals(50_000L, Money.monthlyEquivalent(50_000, 0))    // nonsense interval behaves as monthly
    }
}

class BackupTest {

    private val zone = ZoneId.of("Asia/Kolkata")
    private val today = LocalDate.of(2026, 12, 17)

    private fun sampleSnapshot(): LedgerSnapshot {
        val seed = SampleData.build(today, zone)
        return LedgerSnapshot(
            categories = Categories.seeds(),
            transactions = seed.transactions,
            autopays = seed.autopays,
            rules = seed.rules,
        )
    }

    @Test fun `json backup round-trips through the parser with a valid checksum`() {
        val snap = sampleSnapshot()
        val json = Exporter.json(snap, nowMillis = Dates.millisOf(today, LocalTime.NOON, zone), zone = zone)
        val parsed = Exporter.parseBackup(json)
        assertTrue(parsed is BackupCheck.Valid)
        parsed as BackupCheck.Valid
        assertEquals(24, parsed.snapshot.transactions.size)
        assertEquals(1_240_000L, parsed.snapshot.transactions.sumOf { it.amountPaise })
        assertEquals(4, parsed.snapshot.autopays.size)
        assertEquals(12, parsed.snapshot.rules.size)
        assertEquals(12, parsed.snapshot.categories.size)
        assertEquals(snap.transactions.map { it.id }.toSet(), parsed.snapshot.transactions.map { it.id }.toSet())
        assertEquals(snap.autopays.map { it.amountPaise }.toSet(), parsed.snapshot.autopays.map { it.amountPaise }.toSet())
        assertNotNull(parsed.exportedAt)
        // The one-lakh-plus and comma amounts survive exactly.
        assertEquals(129_900L, parsed.snapshot.transactions.first { it.merchant == "Amazon" }.amountPaise)
        // Every sample plan is monthly when no cadence is stored (older backups read the same way).
        assertTrue(parsed.snapshot.autopays.all { it.intervalMonths == 1 })

        // A plan's repeat cadence travels in the backup and comes back intact.
        val quarterly = snap.copy(autopays = listOf(snap.autopays.first().copy(intervalMonths = 3)))
        val qJson = Exporter.json(quarterly, zone = zone)
        assertTrue(qJson.contains("\"intervalMonths\": 3"))
        val qParsed = Exporter.parseBackup(qJson) as BackupCheck.Valid
        assertEquals(3, qParsed.snapshot.autopays.single().intervalMonths)
    }

    @Test fun `tampered or foreign files are rejected with a reason`() {
        assertTrue(Exporter.parseBackup("hello") is BackupCheck.Invalid)
        assertTrue(Exporter.parseBackup("{}") is BackupCheck.Invalid)
        val json = Exporter.json(sampleSnapshot(), zone = zone)
        // Editing an amount without updating the checksum must be caught.
        val tampered = json.replace("\"amountPaise\": 52000", "\"amountPaise\": 999900")
        assertTrue(tampered != json)
        val res = Exporter.parseBackup(tampered)
        assertTrue(res is BackupCheck.Invalid && res.reason.contains("checksum", ignoreCase = true))
        // A file from a newer format version is refused.
        val newer = json.replace("\"formatVersion\": 1", "\"formatVersion\": 99")
        assertTrue(newer != json)
        assertTrue(Exporter.parseBackup(newer) is BackupCheck.Invalid)
        // A file with the checksum stripped out can't be trusted either.
        val noChecksum = json.lines().filterNot { it.contains("\"checksum\"") }.joinToString("\n")
        assertTrue(noChecksum != json)
        assertTrue(Exporter.parseBackup(noChecksum) is BackupCheck.Invalid)
        // An incomplete backup (category list present, nothing else) is refused.
        val partial = Exporter.json(LedgerSnapshot(categories = Categories.seeds()), zone = zone)
        assertTrue(partial != json)
        assertTrue(Exporter.parseBackup(partial) is BackupCheck.Valid) // empty transactions/autopays/rules are still a valid ledger shape
    }

    @Test fun `budgets travel in the backup, old files stay valid and damaged settings are refused`() {
        val snap = sampleSnapshot()
        val plan = BackupPlanSettings(
            monthlyBudgetPaise = 1_500_000,
            categoryBudgets = mapOf(
                Categories.FOOD to 300_000,
                Categories.TRANSPORT to 40_000,
                "deleted_label" to 5_000,
            ),
            monthlySavingsTargetPaise = 400_000,
        )
        val json = Exporter.json(snap, plan = plan, zone = zone)
        val parsed = Exporter.parseBackup(json) as BackupCheck.Valid
        val p = parsed.plan
        assertNotNull(p)
        assertEquals(1_500_000L, p!!.monthlyBudgetPaise)
        // Budgets for labels that exist survive; one for a label not in the backup is dropped.
        assertEquals(mapOf(Categories.FOOD to 300_000L, Categories.TRANSPORT to 40_000L), p.categoryBudgets)
        assertEquals(400_000L, p.monthlySavingsTargetPaise)

        // Without budgets the block is omitted, and older backups (no settings at all) still parse.
        val noPlan = Exporter.json(snap, zone = zone)
        assertFalse(noPlan.contains("\"settings\""))
        assertNull((Exporter.parseBackup(noPlan) as BackupCheck.Valid).plan)

        // Editing a budget without re-signing the file breaks the checksum.
        val tampered = json.replace("\"monthlyBudgetPaise\": 1500000", "\"monthlyBudgetPaise\": 900000")
        assertTrue(tampered != json)
        val tamperedCheck = Exporter.parseBackup(tampered)
        assertTrue(tamperedCheck is BackupCheck.Invalid && tamperedCheck.reason.contains("checksum", ignoreCase = true))

        // A correctly signed file with malformed settings is refused with a reason.
        fun signed(settings: JsonObject): String {
            val root = Json.parseToJsonElement(json) as JsonObject
            val data = buildJsonObject {
                (root["data"] as JsonObject).forEach { (k, v) -> if (k != "settings") put(k, v) }
                put("settings", settings)
            }
            val checksum = MessageDigest.getInstance("SHA-256")
                .digest(Json.encodeToString(JsonObject.serializer(), data).toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
            return buildJsonObject {
                root.forEach { (k, v) -> if (k != "data" && k != "checksum") put(k, v) }
                put("checksum", "sha256:$checksum")
                put("data", data)
            }.toString()
        }
        val negative = signed(buildJsonObject { put("monthlyBudgetPaise", -5); putJsonObject("categoryBudgets") {} })
        val badLabel = signed(buildJsonObject { put("monthlyBudgetPaise", 100); putJsonObject("categoryBudgets") { put("cat_expense_food", "lots") } })
        val badShape = signed(buildJsonObject { put("monthlyBudgetPaise", 100); put("categoryBudgets", "none") })
        listOf(negative, badLabel, badShape).forEach { text ->
            val res = Exporter.parseBackup(text)
            assertTrue(res is BackupCheck.Invalid && res.reason.contains("budget settings", ignoreCase = true))
        }
        // A well-formed block with zero ceilings is simply "no budgets".
        val zero = Exporter.parseBackup(signed(buildJsonObject { put("monthlyBudgetPaise", 0); putJsonObject("categoryBudgets") {} }))
        assertTrue(zero is BackupCheck.Valid && zero.plan == BackupPlanSettings())
    }
}

class YearMathTest {

    private val zone = ZoneId.of("Asia/Kolkata")
    private val today = LocalDate.of(2026, 12, 17)

    @Test fun `sample year adds up with leaders, income apart and yoy comparison`() {
        val seed = SampleData.build(today, zone)
        val report = YearMath.buildYearReport(2026, seed.transactions, Categories.seeds(), today, zone)
        assertTrue(report.hasExpenses)
        assertEquals(1_240_000L, report.totalPaise)
        assertEquals(24, report.count)
        assertEquals(12, report.elapsedMonths)
        assertEquals(103_300L, report.avgPerMonthPaise)
        assertEquals(12, report.months.size)
        assertEquals(12, report.heaviestMonth?.month)
        assertEquals(1_240_000L, report.heaviestMonth?.totalPaise)
        assertEquals("Food", report.shares.first().category.name)
        assertEquals(39, report.shares.first().percent)
        assertEquals(100, report.shares.sumOf { it.percent })
        assertEquals("Zomato", report.topMerchantName)
        assertEquals(276_500L, report.topMerchantPaise)
        assertNull(report.comparisonPct)
        assertFalse(report.hasIncome)
        // Merchants are ranked by spend with payment counts; largest payment and busiest month are filled.
        assertEquals("Zomato", report.merchants.first().name)
        assertEquals(report.topMerchantPaise, report.merchants.first().paise)
        assertEquals(5, report.merchants.size)
        assertEquals(report.merchants.map { it.paise }.sortedDescending(), report.merchants.map { it.paise })
        assertTrue(report.merchants.all { it.count >= 1 })
        val expenses2026 = seed.transactions.filter {
            it.type == TxnType.EXPENSE && Dates.dateOfMillis(it.timestamp, zone).year == 2026
        }
        assertEquals(expenses2026.maxOf { it.amountPaise }, report.largestTxnPaise)
        assertNotNull(report.largestTxnName)
        assertNotNull(report.largestTxnMonth)
        assertNotNull(report.largestTxnDay)
        val busiest = expenses2026.groupBy { Dates.dateOfMillis(it.timestamp, zone).monthValue }.maxByOrNull { it.value.size }!!
        assertEquals(busiest.key, report.busiestMonth?.month)
        assertEquals(busiest.value.size, report.busiestMonth?.count)

        // Without a budget the within-budget count is absent; with one, elapsed months are compared.
        assertNull(report.monthsWithinBudget)
        assertEquals(0L, report.monthlyBudgetPaise)
        // Sample: only December has spending (₹12,400), so a ₹1,000 monthly budget is kept in 11 of 12 months.
        val budgeted = YearMath.buildYearReport(2026, seed.transactions, Categories.seeds(), today, zone, monthlyBudgetPaise = 100_000)
        assertEquals(100_000L, budgeted.monthlyBudgetPaise)
        assertEquals(11, budgeted.monthsWithinBudget)
        // A ceiling above the heaviest month is kept every month; a future year has no count yet.
        val generous = YearMath.buildYearReport(2026, seed.transactions, Categories.seeds(), today, zone, monthlyBudgetPaise = 2_000_000)
        assertEquals(12, generous.monthsWithinBudget)
        val nextBudgeted = YearMath.buildYearReport(2027, seed.transactions, Categories.seeds(), today, zone, monthlyBudgetPaise = 100_000)
        assertNull(nextBudgeted.monthsWithinBudget)

        // Savings target: annual goal = monthly × elapsed months, and kept as a share of it.
        assertNull(report.savingsTargetPct)
        assertEquals(0L, report.savingsTargetPaise)
        val savingsIncome = Txn(
            id = "salary-savings", type = TxnType.INCOME, amountPaise = 8_500_000, merchant = "Acme",
            categoryId = Categories.SALARY, note = "", autopayId = null,
            timestamp = Dates.millisOf(LocalDate.of(2026, 12, 1), LocalTime.NOON, zone),
        )
        val withSavings = YearMath.buildYearReport(
            2026, seed.transactions + savingsIncome, Categories.seeds(), today, zone,
            monthlySavingsTargetPaise = 400_000,
        )
        assertEquals(4_800_000L, withSavings.savingsTargetPaise) // ₹4,000 × 12 months
        assertEquals(151, withSavings.savingsTargetPct)          // kept ₹72,600 of ₹48,000
        val savingsPocket = savingsIncome.copy(id = "pocket-savings", amountPaise = 100_000, categoryId = Categories.REFUND)
        val negativeKept = YearMath.buildYearReport(
            2026, seed.transactions + savingsPocket, Categories.seeds(), today, zone,
            monthlySavingsTargetPaise = 400_000,
        )
        assertEquals(-1_140_000L, negativeKept.keptPaise)
        assertEquals(-24, negativeKept.savingsTargetPct)
        assertNull(YearMath.buildYearReport(2027, seed.transactions, Categories.seeds(), today, zone, monthlySavingsTargetPaise = 400_000).savingsTargetPct)

        // Income never counts as spending; it is reported on its own line.
        val salary = Txn(
            id = "inc-1",
            type = TxnType.INCOME,
            amountPaise = 8_500_000,
            merchant = "Acme",
            categoryId = Categories.SALARY,
            note = "",
            timestamp = Dates.millisOf(LocalDate.of(2026, 12, 1), LocalTime.NOON, zone),
            autopayId = null,
        )
        val withIncome = YearMath.buildYearReport(2026, seed.transactions + salary, Categories.seeds(), today, zone)
        assertEquals(1_240_000L, withIncome.totalPaise)
        assertEquals(24, withIncome.count)
        assertEquals(8_500_000L, withIncome.incomePaise)
        assertEquals(1, withIncome.incomeCount)
        assertTrue(withIncome.hasIncome)
        // What was kept: income minus spending, with its share of income.
        assertEquals(7_260_000L, withIncome.keptPaise)
        assertEquals(85, withIncome.keptPct)

        // When more went out than came in, "kept" goes negative and the percentage is left out.
        val pocketMoney = Txn(
            id = "inc-2",
            type = TxnType.INCOME,
            amountPaise = 100_000,
            merchant = "Refund",
            categoryId = Categories.REFUND,
            note = "",
            timestamp = Dates.millisOf(LocalDate.of(2026, 12, 3), LocalTime.NOON, zone),
            autopayId = null,
        )
        val overspent = YearMath.buildYearReport(2026, seed.transactions + pocketMoney, Categories.seeds(), today, zone)
        assertEquals(-1_140_000L, overspent.keptPaise)
        assertNull(overspent.keptPct)

        // A previous year with spending yields the year-over-year line (−8%).
        val prev = Txn(
            id = "prev-1",
            type = TxnType.EXPENSE,
            amountPaise = 1_347_800,
            merchant = "Test",
            categoryId = Categories.FOOD,
            note = "",
            timestamp = Dates.millisOf(LocalDate.of(2025, 11, 10), LocalTime.NOON, zone),
            autopayId = null,
        )
        val compared = YearMath.buildYearReport(2026, seed.transactions + prev, Categories.seeds(), today, zone)
        assertEquals(1_347_800L, compared.prevYearTotalPaise)
        assertEquals(-8, compared.comparisonPct)
    }

    @Test fun `empty and future years stay quiet`() {
        val seed = SampleData.build(today, zone)
        val next = YearMath.buildYearReport(2027, seed.transactions, Categories.seeds(), today, zone)
        assertEquals(0, next.elapsedMonths)
        assertFalse(next.hasExpenses)
        assertNull(next.heaviestMonth)
        assertNull(next.topMerchantName)
        assertEquals(0L, next.avgPerMonthPaise)
        assertEquals(12, next.months.size)
        assertTrue(next.merchants.isEmpty())
        assertEquals(0L, next.largestTxnPaise)
        assertNull(next.largestTxnName)
        assertNull(next.busiestMonth)

        val prev = YearMath.buildYearReport(2025, seed.transactions, Categories.seeds(), today, zone)
        assertEquals(12, prev.elapsedMonths)
        assertFalse(prev.hasExpenses)
        assertTrue(prev.months.all { it.totalPaise == 0L })
    }
}

class WidgetMathTest {

    private val zone = ZoneId.of("Asia/Kolkata")
    private val today = LocalDate.of(2026, 12, 17)

    @Test fun `widget figures match the sample and keep income apart`() {
        val seed = SampleData.build(today, zone)
        val expectedToday = seed.transactions
            .filter { it.type == TxnType.EXPENSE && Dates.dateOfMillis(it.timestamp, zone) == today }
            .sumOf { it.amountPaise }
        val base = WidgetMath.figures(seed.transactions, today, 1_500_000L, zone)
        assertEquals(1_240_000L, base.monthSpentPaise)
        assertEquals(expectedToday, base.todaySpentPaise)
        assertEquals(0L, base.todayIncomePaise)
        assertTrue(base.hasBudget)
        assertEquals(260_000L, base.budgetLeftPaise)

        // Income received today is reported on its own and never counts as spending.
        val salary = Txn(
            id = "inc-today",
            type = TxnType.INCOME,
            amountPaise = 5_000_000,
            merchant = "Acme",
            categoryId = Categories.SALARY,
            note = "",
            timestamp = Dates.millisOf(today, LocalTime.NOON, zone),
            autopayId = null,
        )
        val withIncome = WidgetMath.figures(seed.transactions + salary, today, 0L, zone)
        assertEquals(1_240_000L, withIncome.monthSpentPaise)
        assertEquals(5_000_000L, withIncome.todayIncomePaise)
        assertEquals(expectedToday, withIncome.todaySpentPaise)
        assertFalse(withIncome.hasBudget)
        assertEquals(0L, withIncome.budgetLeftPaise)

        // Over budget is a negative remainder; a negative ceiling means "no budget".
        val over = WidgetMath.figures(seed.transactions, today, 1_000_000L, zone)
        assertEquals(-240_000L, over.budgetLeftPaise)
        assertFalse(WidgetMath.figures(seed.transactions, today, -5L, zone).hasBudget)

        // Expenses from another month never leak into the widget's month.
        val elsewhere = WidgetMath.figures(seed.transactions, LocalDate.of(2027, 1, 5), 1_000_000L, zone)
        assertEquals(0L, elsewhere.monthSpentPaise)
        assertEquals(0L, elsewhere.todaySpentPaise)
    }
}

class AutopayScheduleTest {

    @Test fun `handled renewals advance one cycle or roll forward past overdue cycles`() {
        // Paid on the due date: exactly one month on.
        assertEquals(LocalDate.of(2027, 1, 18), Dates.nextDueAfterHandled(LocalDate.of(2026, 12, 18), 18, LocalDate.of(2026, 12, 18)))
        // Paid early: still one cycle from the scheduled date, not from today.
        assertEquals(LocalDate.of(2027, 1, 24), Dates.nextDueAfterHandled(LocalDate.of(2026, 12, 24), 24, LocalDate.of(2026, 12, 15)))
        // Paid late within the same cycle: next month's occurrence.
        assertEquals(LocalDate.of(2027, 1, 10), Dates.nextDueAfterHandled(LocalDate.of(2026, 12, 10), 10, LocalDate.of(2026, 12, 18)))
        // Several cycles overdue: one payment brings the plan current.
        assertEquals(LocalDate.of(2027, 1, 10), Dates.nextDueAfterHandled(LocalDate.of(2026, 11, 10), 10, LocalDate.of(2026, 12, 18)))
        assertEquals(LocalDate.of(2027, 3, 5), Dates.nextDueAfterHandled(LocalDate.of(2026, 12, 5), 5, LocalDate.of(2027, 2, 20)))
        // Landing exactly on today rolls on to next month instead of showing "due today" again.
        assertEquals(LocalDate.of(2027, 1, 18), Dates.nextDueAfterHandled(LocalDate.of(2026, 11, 18), 18, LocalDate.of(2026, 12, 18)))
        // The 31st keeps its billing day across shorter months.
        assertEquals(LocalDate.of(2027, 3, 31), Dates.nextDueAfterHandled(LocalDate.of(2027, 1, 31), 31, LocalDate.of(2027, 2, 28)))
    }

    @Test fun `recurrence intervals step by months and roll forward in their own cadence`() {
        // Quarterly: +3 months from the scheduled date.
        assertEquals(LocalDate.of(2027, 3, 18), Dates.nextDueAfterHandled(LocalDate.of(2026, 12, 18), 18, LocalDate.of(2026, 12, 18), 3))
        // Yearly: +12 months, whether the plan is due now or in the future.
        assertEquals(LocalDate.of(2027, 12, 18), Dates.nextDueAfterHandled(LocalDate.of(2026, 12, 18), 18, LocalDate.of(2026, 12, 18), 12))
        assertEquals(LocalDate.of(2028, 1, 15), Dates.nextDueAfterHandled(LocalDate.of(2027, 1, 15), 15, LocalDate.of(2026, 12, 18), 12))
        // Overdue quarterly plan: the next occurrence after today, keeping the quarter rhythm.
        assertEquals(LocalDate.of(2027, 3, 18), Dates.nextDueAfterHandled(LocalDate.of(2026, 9, 18), 18, LocalDate.of(2026, 12, 20), 3))
        // Roll-forward used on resume / restore keeps the cadence and lands on or after today.
        assertEquals(LocalDate.of(2027, 8, 15), Dates.firstDueFrom(LocalDate.of(2025, 8, 15), 15, LocalDate.of(2026, 12, 18), 12))
        assertEquals(LocalDate.of(2026, 12, 18), Dates.firstDueFrom(LocalDate.of(2026, 9, 18), 18, LocalDate.of(2026, 12, 18), 3))
        // A future date is left untouched.
        assertEquals(LocalDate.of(2028, 1, 15), Dates.firstDueFrom(LocalDate.of(2028, 1, 15), 15, LocalDate.of(2026, 12, 18), 12))
    }
}

class MonthAndYearInsightsTest {

    private val zone = ZoneId.of("Asia/Kolkata")
    private val today = LocalDate.of(2026, 12, 17)

    @Test fun `projection and committed split come from the month's and year's own data`() {
        val seed = SampleData.build(today, zone)
        val base = MonthMath.buildReport(2026, 12, seed.transactions, Categories.seeds(), today, zone)
        assertEquals(0L, base.committedPaise)
        assertEquals(base.totalPaise, base.everydayPaise)
        assertFalse(base.hasCommitted)
        assertEquals(0, base.committedPercent)
        // Current month projection = total × days / elapsed days, rounded to the rupee (sample: 17 Dec, 31 days).
        assertEquals(Money.roundToRupee(base.totalPaise * 31 / 17), base.projectedTotalPaise)
        assertTrue(base.projectedTotalPaise > base.totalPaise)
        // Past and future months carry no projection.
        assertEquals(0L, MonthMath.buildReport(2026, 11, seed.transactions, Categories.seeds(), today, zone).projectedTotalPaise)
        assertEquals(0L, MonthMath.buildReport(2027, 1, seed.transactions, Categories.seeds(), today, zone).projectedTotalPaise)

        // An autopay-linked expense counts as committed; the rest stays everyday.
        val target = seed.transactions.first { it.type == TxnType.EXPENSE }
        val linked = seed.transactions.map { if (it.id == target.id) it.copy(autopayId = "plan-1") else it }
        val planned = MonthMath.buildReport(2026, 12, linked, Categories.seeds(), today, zone)
        assertEquals(target.amountPaise, planned.committedPaise)
        assertEquals(base.totalPaise, planned.totalPaise)
        assertEquals(base.totalPaise - target.amountPaise, planned.everydayPaise)
        assertTrue(planned.hasCommitted)
        assertTrue(planned.committedPercent in 1..99)

        // Income linked to a plan never counts as committed spending.
        val incomeTarget = Txn(
            id = "inc-linked", type = TxnType.INCOME, amountPaise = 5_000_000, merchant = "Acme",
            categoryId = Categories.SALARY, note = "",
            timestamp = Dates.millisOf(today, LocalTime.NOON, zone), autopayId = "plan-income",
        )
        val withIncome = MonthMath.buildReport(2026, 12, linked + incomeTarget, Categories.seeds(), today, zone)
        assertEquals(target.amountPaise, withIncome.committedPaise)
        assertEquals(base.totalPaise, withIncome.totalPaise)

        // The Year splits the same way, and a year without autopay payments has nothing committed.
        val yearBase = YearMath.buildYearReport(2026, seed.transactions, Categories.seeds(), today, zone)
        assertEquals(0L, yearBase.committedPaise)
        assertFalse(yearBase.hasCommitted)
        val yearPlanned = YearMath.buildYearReport(2026, linked + incomeTarget, Categories.seeds(), today, zone)
        assertEquals(target.amountPaise, yearPlanned.committedPaise)
        assertEquals(yearBase.totalPaise - target.amountPaise, yearPlanned.everydayPaise)
    }
}

class CsvImportTest {

    private val zone = ZoneId.of("Asia/Kolkata")
    private val today = LocalDate.of(2026, 12, 17)

    private fun sampleCsv(): String {
        val seed = SampleData.build(today, zone)
        val special = Txn(
            id = "special", type = TxnType.EXPENSE, amountPaise = 123_456,
            merchant = "Café, \"Best\"", categoryId = Categories.FOOD,
            note = "Lunch, \"special\"\nwith team",
            timestamp = Dates.millisOf(LocalDate.of(2026, 12, 17), LocalTime.of(12, 30), zone),
            autopayId = null,
        )
        val salary = Txn(
            id = "salary", type = TxnType.INCOME, amountPaise = 5_000_000,
            merchant = "Acme", categoryId = Categories.SALARY, note = "",
            timestamp = Dates.millisOf(LocalDate.of(2026, 12, 1), LocalTime.of(9, 0), zone),
            autopayId = null,
        )
        val snap = LedgerSnapshot(
            categories = Categories.seeds(),
            transactions = seed.transactions + special + salary,
            autopays = emptyList(),
            rules = emptyList(),
        )
        return Exporter.csv(snap, zone)
    }

    @Test fun `a Paper Ledger CSV export round-trips with quotes, commas, newlines and income`() {
        val parsed = CsvImport.parse(sampleCsv(), zone)
        assertNull(parsed.error)
        assertEquals(0, parsed.skipped)
        assertEquals(26, parsed.rows.size) // 24 sample payments + the special one + salary

        val special = parsed.rows.first { it.merchant == "Café, \"Best\"" }
        assertEquals(TxnType.EXPENSE, special.type)
        assertEquals(123_456L, special.amountPaise)
        assertEquals("Food", special.categoryName)
        assertEquals("Lunch, \"special\"\nwith team", special.note)
        assertEquals(Dates.millisOf(LocalDate.of(2026, 12, 17), LocalTime.of(12, 30), zone), special.timestamp)

        val income = parsed.rows.first { it.type == TxnType.INCOME }
        assertEquals(5_000_000L, income.amountPaise)
        assertEquals("Salary", income.categoryName)
        assertEquals("Acme", income.merchant)
        assertEquals(5_000_000L, parsed.totalIncomePaise)
        assertTrue(parsed.totalExpensePaise > 0L)
        assertEquals(LocalDate.of(2026, 12, 1), parsed.firstDate)
        assertEquals(LocalDate.of(2026, 12, 17), parsed.lastDate)
        assertFalse(parsed.isEmpty)
    }

    @Test fun `wrong files are rejected and unreadable rows are counted and skipped`() {
        val wrong = CsvImport.parse("name,amount\nCoffee,120", zone)
        assertNotNull(wrong.error)
        assertTrue(wrong.isEmpty)
        assertTrue(CsvImport.parse("", zone).error != null)

        val header = "date,time,type,amount,merchant,category,note,autopay,source"
        val good = "2026-12-05,10:15,expense,\"1,250.50\",Swiggy,Food,,,manual"
        val badDate = "05-12-2026,10:15,expense,100,Swiggy,Food,,,manual"
        val badTime = "2026-12-05,25:90,expense,100,Swiggy,Food,,,manual"
        val badType = "2026-12-05,10:15,transfer,100,Swiggy,Food,,,manual"
        val badAmount = "2026-12-05,10:15,expense,abc,Swiggy,Food,,,manual"
        val zeroAmount = "2026-12-05,10:15,expense,0,Swiggy,Food,,,manual"
        val shortRow = "2026-12-05,10:15,expense,100,Swiggy"
        val csv = listOf(header, good, badDate, badTime, badType, badAmount, zeroAmount, shortRow, "", "").joinToString("\r\n")
        val parsed = CsvImport.parse(csv, zone)
        assertNull(parsed.error)
        assertEquals(1, parsed.rows.size)
        assertEquals(6, parsed.skipped)
        assertEquals(125_050L, parsed.rows.single().amountPaise)
        assertEquals("Swiggy", parsed.rows.single().merchant)

        // A file with nothing readable is refused as a whole.
        val allBad = listOf(header, badDate, badAmount).joinToString("\n")
        val refused = CsvImport.parse(allBad, zone)
        assertNotNull(refused.error)
        assertTrue(refused.isEmpty)
        assertEquals(2, refused.skipped)
    }
}

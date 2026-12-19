package com.paperledger.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperledger.core.date.Dates
import com.paperledger.core.design.BigAmount
import com.paperledger.core.design.Hairline
import com.paperledger.core.design.InkRule
import com.paperledger.core.design.Label
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.LocalToday
import com.paperledger.core.design.OrnamentRule
import com.paperledger.core.design.RankedBarRow
import com.paperledger.core.design.RowAmount
import com.paperledger.core.design.SectionHeader
import com.paperledger.core.design.StepArrow
import com.paperledger.core.design.Type
import com.paperledger.core.design.VerticalHairline
import com.paperledger.core.design.entrance
import com.paperledger.core.design.tap
import com.paperledger.core.domain.CategoryShare
import com.paperledger.core.domain.MonthSlice
import com.paperledger.core.domain.YearMath
import com.paperledger.core.domain.YearReport
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.money.Money
import com.paperledger.ui.PushedTopRow
import java.time.LocalDate
import kotlin.math.max
import com.paperledger.core.data.LedgerSettings
import com.paperledger.core.design.CommittedSplit

/**
 * The Year: a twelve-month sweep of the ledger — total with a year-over-year line, "money in
 * and out" with what was kept, a twelve-bar pulse, every elapsed month as a tap-through row
 * with its own share bar, the year in six numbers, where it went by label and who was paid most.
 * Read-only; every month opens The Month.
 */
@Composable
fun YearScreen(
    year: Int,
    snapshot: LedgerSnapshot,
    settings: LedgerSettings,
    onBack: () -> Unit,
    onOpenMonth: (Int, Int) -> Unit,
    onOpenYear: (Int) -> Unit,
) {
    val today = LocalToday.current
    val report = remember(
        snapshot.transactions, snapshot.categories, year, today,
        settings.monthlyBudgetPaise, settings.monthlySavingsTargetPaise,
    ) {
        YearMath.buildYearReport(
            year, snapshot.transactions, snapshot.categories, today,
            monthlyBudgetPaise = settings.monthlyBudgetPaise,
            monthlySavingsTargetPaise = settings.monthlySavingsTargetPaise,
        )
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Ledger.Bg)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 26.dp),
    ) {
        PushedTopRow(
            onBack = onBack,
            label = "The year",
            dateline = "$year",
            modifier = Modifier.padding(top = 4.dp),
        )

        Column(Modifier.entrance(offsetY = 6.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Label("Spent in $year")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StepArrow(back = true, enabled = true, contentDescription = "Previous year") {
                        onOpenYear(year - 1)
                    }
                    StepArrow(back = false, enabled = year < today.year, contentDescription = "Next year") {
                        onOpenYear(year + 1)
                    }
                }
            }
            BigAmount(
                text = Money.formatAmount(report.totalPaise),
                digitSize = 56,
                rupeeSize = 30,
                letterSpacing = (-1.9).sp,
                modifier = Modifier.padding(top = 7.dp),
            )
            val pct = report.comparisonPct
            if (pct != null && report.prevYearTotalPaise > 0L) {
                ComparisonLede(
                    pct = pct,
                    prevName = "in ${year - 1}",
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            // How the months stood against the monthly budget, when one is set.
            val within = report.monthsWithinBudget
            if (report.hasExpenses && within != null && report.elapsedMonths > 0) {
                Text(
                    text = "${Money.formatRupees(report.monthlyBudgetPaise)} a month budget · " +
                        if (within == report.elapsedMonths) "within it every month"
                        else "within it in $within of ${report.elapsedMonths} ${if (report.elapsedMonths == 1) "month" else "months"}",
                    style = Type.caption.copy(fontSize = 13.5.sp, lineHeight = 19.sp),
                    color = Ledger.Muted,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }

        if (!report.hasExpenses) {
            Column(
                Modifier.fillMaxWidth().padding(top = 34.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                OrnamentRule()
                Spacer(Modifier.height(20.dp))
                Text(
                    text = if (year > today.year) "Nothing planned yet." else "A quiet year.",
                    style = Type.zeroTitle,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (year > today.year) "When the year arrives, its months will fill in here."
                    else "No expenses were logged in $year. Its months will take shape here once they are.",
                    style = Type.zeroLine,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }
            Spacer(Modifier.height(66.dp + 28.dp))
            return@Column
        }

        YearPulse(report, today, Modifier.padding(top = 16.dp))

        // ---- money in and out: what stayed of what came in
        if (report.hasIncome) {
            MoneyInOut(report, Modifier.padding(top = 22.dp))
        }

        // ---- every elapsed month: tap to open it, bar shows its share of the heaviest month
        SectionHeader(
            left = "Month by month",
            right = "${report.count} ${if (report.count == 1) "payment" else "payments"}",
            topPadding = 22.dp,
        )
        val maxMonthPaise = report.months.maxOfOrNull { it.totalPaise } ?: 1L
        for (m in 1..max(1, report.elapsedMonths)) {
            val slice = report.months[m - 1]
            YearMonthRow(
                slice = slice,
                maxPaise = maxMonthPaise,
                isCurrent = year == today.year && m == today.monthValue,
                enterDelayMs = 70 + (m - 1) * 26,
                onClick = { onOpenMonth(year, m) },
            )
        }

        // ---- the year in six numbers
        YearStatsGrid(report, Modifier.padding(top = 20.dp))

        // ---- committed (autopay) vs everyday spending, hidden when nothing was committed
        if (report.hasCommitted) {
            CommittedSplit(
                committedPaise = report.committedPaise,
                everydayPaise = report.everydayPaise,
                percent = report.committedPercent,
                modifier = Modifier.padding(top = 22.dp),
            )
        }

        // ---- where it went by label
        val topShares = report.shares.take(6)
        SectionHeader(
            left = "Where it went",
            right = if (report.shares.size > topShares.size) "top ${topShares.size} of ${report.shares.size}"
            else "${report.shares.size} ${if (report.shares.size == 1) "label" else "labels"}",
            topPadding = 22.dp,
        )
        topShares.forEachIndexed { index, share ->
            YearShareRow(share, isTop = index == 0, enterDelayMs = 100 + index * 45)
        }

        // ---- who was paid the most
        if (report.merchants.isNotEmpty()) {
            SectionHeader(left = "Who you paid", topPadding = 22.dp)
            val topMerchantPaise = report.merchants.first().paise.toFloat().coerceAtLeast(1f)
            report.merchants.take(4).forEachIndexed { index, merchant ->
                RankedBarRow(
                    name = merchant.name,
                    meta = "${merchant.count}×",
                    amount = Money.formatRupees(merchant.paise),
                    fraction = merchant.paise.toFloat() / topMerchantPaise,
                    isTop = index == 0,
                    enterDelayMs = 110 + index * 45,
                )
            }
        }

        // The bottom bar is persistent: leave room for it under the last row.
        Spacer(Modifier.height(66.dp + 28.dp))
    }
}

/** Twelve bars, one per month; the current month in terracotta, zero/future months as ticks. */
@Composable
private fun YearPulse(report: YearReport, today: LocalDate, modifier: Modifier = Modifier) {
    val reveal = remember { Animatable(1f) }
    LaunchedEffect(report) {
        reveal.snapTo(0f)
        reveal.animateTo(1f, tween(600, easing = FastOutSlowInEasing))
    }
    val maxV = max(1L, report.months.maxOfOrNull { it.totalPaise } ?: 1L).toFloat()
    val elapsed = report.elapsedMonths.coerceIn(0, 12)
    Column(modifier.fillMaxWidth()) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(66.dp)
                .semantics {
                    contentDescription = "Monthly spending for ${report.year}, highest month ${report.heaviestMonth?.month ?: 0}"
                },
        ) {
            val w = size.width
            val h = size.height - 1.dp.toPx()
            val n = 12
            val step = w / n
            val bw = 8.dp.toPx()
            val usable = h - 3.dp.toPx()
            val grow = reveal.value.coerceIn(0f, 1f)
            val currentMonth = if (report.year == today.year) today.monthValue else -1
            for (i in 0 until n) {
                val slice = report.months[i]
                val x = i * step + (step - bw) / 2f
                val isFuture = i + 1 > elapsed
                val isCurrent = i + 1 == currentMonth
                val color: Color
                val barHeight: Float
                when {
                    isFuture -> {
                        color = Ledger.BarFuture
                        barHeight = 2.dp.toPx()
                    }
                    slice.totalPaise == 0L -> {
                        color = Ledger.BarZero
                        barHeight = 2.dp.toPx()
                    }
                    isCurrent -> {
                        color = Ledger.Accent
                        barHeight = max(4.dp.toPx(), slice.totalPaise / maxV * usable)
                    }
                    else -> {
                        color = Ledger.Ink.copy(alpha = 0.8f)
                        barHeight = max(4.dp.toPx(), slice.totalPaise / maxV * usable)
                    }
                }
                val drawn = if (isFuture || slice.totalPaise == 0L) barHeight else barHeight * grow
                if (drawn > 0.5f) {
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(x, h - drawn),
                        size = Size(bw, drawn),
                        cornerRadius = CornerRadius(if (drawn <= 4.dp.toPx()) 1.5.dp.toPx() else 2.5.dp.toPx()),
                    )
                }
            }
            drawLine(Ledger.Line, Offset(0f, h), Offset(w, h), strokeWidth = 1.dp.toPx())
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            YearMath.monthInitials().forEachIndexed { i, name ->
                val isFuture = i + 1 > elapsed
                val isCurrent = report.year == today.year && i + 1 == today.monthValue
                Text(
                    text = name,
                    style = Type.tiny.copy(
                        fontSize = 10.sp,
                        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                        lineHeight = 13.sp,
                    ),
                    color = when {
                        isFuture -> Ledger.Muted.copy(alpha = 0.45f)
                        isCurrent -> Ledger.Ink
                        else -> Ledger.Muted
                    },
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/** Income, spending and what was kept side by side, with a bar of the share kept. */
@Composable
private fun MoneyInOut(report: YearReport, modifier: Modifier = Modifier) {
    val keptPct = report.keptPct
    Column(modifier.fillMaxWidth()) {
        SectionHeader(
            left = "Money in and out",
            right = if (keptPct != null) "$keptPct% of income kept" else "spent more than came in",
            topPadding = 0.dp,
        )
        Row(Modifier.fillMaxWidth().padding(top = 14.dp)) {
            InOutCell("Received", Money.formatRupees(report.incomePaise), Modifier.weight(1f))
            InOutCell("Spent", Money.formatRupees(report.totalPaise), Modifier.weight(1f).padding(start = 10.dp))
            InOutCell(
                label = "Kept",
                value = if (report.keptPaise >= 0L) Money.formatRupees(report.keptPaise)
                else "−${Money.formatRupees(-report.keptPaise)}",
                modifier = Modifier.weight(1f).padding(start = 10.dp),
                accent = report.keptPaise < 0L,
            )
        }
        Spacer(Modifier.height(13.dp))
        val growth = remember { Animatable(0f) }
        LaunchedEffect(report) {
            growth.snapTo(0f)
            growth.animateTo(1f, tween(620, easing = FastOutSlowInEasing))
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Ledger.Track),
        ) {
            if (report.keptPaise > 0L && report.incomePaise > 0L) {
                val fraction = (report.keptPaise.toFloat() / report.incomePaise.toFloat()).coerceIn(0f, 1f)
                Box(
                    Modifier
                        .fillMaxWidth(fraction)
                        .height(4.dp)
                        .graphicsLayer {
                            scaleX = growth.value
                            transformOrigin = TransformOrigin(0f, 0.5f)
                        }
                        .clip(RoundedCornerShape(2.dp))
                        .background(Ledger.Ink.copy(alpha = 0.8f)),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = if (report.keptPaise >= 0L) "Of every ₹100 that came in, ₹${keptPct ?: 0} stayed."
            else "Spending ran ${Money.formatRupees(-report.keptPaise)} past income this year.",
            style = Type.caption,
            color = if (report.keptPaise < 0L) Ledger.Accent else Ledger.Muted,
        )
        // The optional savings target: how the kept amount measures up to the goal for the months so far.
        if (report.savingsTargetPaise > 0L) {
            Text(
                text = if (report.keptPaise >= 0L) {
                    "Kept ${Money.formatRupees(report.keptPaise)} of your ${Money.formatRupees(report.savingsTargetPaise)} target (${report.savingsTargetPct ?: 0}%)."
                } else {
                    "No savings counted toward your ${Money.formatRupees(report.savingsTargetPaise)} target yet."
                },
                style = Type.caption,
                color = if (report.keptPaise < 0L) Ledger.Accent else Ledger.Muted,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun InOutCell(label: String, value: String, modifier: Modifier = Modifier, accent: Boolean = false) {
    Column(modifier) {
        Text(text = label.uppercase(), style = Type.statKicker, maxLines = 1)
        Spacer(Modifier.height(3.dp))
        Text(
            text = value,
            style = Type.rowAmount.copy(fontSize = 19.sp, lineHeight = 23.sp, letterSpacing = (-0.3).sp),
            color = if (accent) Ledger.Accent else Ledger.Ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** One month: name, payment count, amount and a thin bar scaled to the heaviest month. */
@Composable
private fun YearMonthRow(
    slice: MonthSlice,
    maxPaise: Long,
    isCurrent: Boolean,
    enterDelayMs: Int,
    onClick: () -> Unit,
) {
    val haptics = LocalHaptics.current
    val growth = remember { Animatable(0f) }
    LaunchedEffect(slice, maxPaise, enterDelayMs) {
        growth.snapTo(0f)
        growth.animateTo(1f, tween(420, delayMillis = enterDelayMs, easing = FastOutSlowInEasing))
    }
    Column(
        Modifier
            .fillMaxWidth()
            .tap {
                haptics.select()
                onClick()
            }
            .padding(top = 10.dp, bottom = 9.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = Dates.monthName(slice.month) + if (isCurrent) " · so far" else "",
                style = Type.rowName,
                color = if (slice.hasSpending) Ledger.Ink else Ledger.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (slice.hasSpending) {
                Text(
                    text = "${slice.count} ${if (slice.count == 1) "payment" else "payments"}",
                    style = Type.tinyTight,
                    color = Ledger.Muted,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
                RowAmount(Money.formatAmount(slice.totalPaise))
            } else {
                Text("—", style = Type.caption.copy(fontSize = 15.sp), color = Ledger.Muted)
            }
        }
        Spacer(Modifier.height(7.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(2.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Ledger.Track),
        ) {
            if (slice.hasSpending && maxPaise > 0L) {
                val fraction = (slice.totalPaise.toFloat() / maxPaise.toFloat()).coerceIn(0.02f, 1f)
                Box(
                    Modifier
                        .fillMaxWidth(fraction)
                        .height(2.dp)
                        .graphicsLayer {
                            scaleX = growth.value
                            transformOrigin = TransformOrigin(0f, 0.5f)
                        }
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (isCurrent) Ledger.Accent else Ledger.Ink.copy(alpha = 0.78f)),
                )
            }
        }
    }
    Hairline()
}

/**
 * The year in six numbers: heaviest and busiest month, monthly average and largest single
 * payment, top label and top merchant.
 */
@Composable
private fun YearStatsGrid(report: YearReport, modifier: Modifier = Modifier) {
    val topShare = report.shares.firstOrNull()
    val heaviest = report.heaviestMonth
    val busiest = report.busiestMonth
    val topMerchant = report.merchants.firstOrNull()
    val largestMonth = report.largestTxnMonth
    val largestDate = if (largestMonth != null && report.largestTxnDay != null) {
        "${report.largestTxnDay} ${Dates.monthShort(largestMonth)}"
    } else null
    Column(modifier.fillMaxWidth()) {
        InkRule()
        Row(Modifier.fillMaxWidth().height(66.dp), verticalAlignment = Alignment.CenterVertically) {
            YearStatCell(
                label = "Heaviest month",
                value = heaviest?.let { Dates.monthName(it.month) } ?: "—",
                detail = heaviest?.let { Money.formatRupees(it.totalPaise) },
                modifier = Modifier.weight(1f).padding(end = 8.dp),
            )
            VerticalHairline(Modifier.height(40.dp))
            YearStatCell(
                label = "Busiest month",
                value = busiest?.let { Dates.monthName(it.month) } ?: "—",
                detail = busiest?.let { "${it.count} ${if (it.count == 1) "payment" else "payments"}" },
                modifier = Modifier.weight(1f).padding(start = 12.dp, end = 8.dp),
            )
        }
        Hairline()
        Row(Modifier.fillMaxWidth().height(66.dp), verticalAlignment = Alignment.CenterVertically) {
            YearStatCell(
                label = "Monthly average",
                value = if (report.avgPerMonthPaise > 0) Money.formatRupees(report.avgPerMonthPaise) else "—",
                detail = if (report.elapsedMonths > 0) "over ${report.elapsedMonths} ${if (report.elapsedMonths == 1) "month" else "months"}" else null,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
            )
            VerticalHairline(Modifier.height(40.dp))
            YearStatCell(
                label = "Largest payment",
                value = if (report.largestTxnPaise > 0L) Money.formatRupees(report.largestTxnPaise) else "—",
                detail = report.largestTxnName?.let { name -> listOfNotNull(name, largestDate).joinToString(" · ") },
                modifier = Modifier.weight(1f).padding(start = 12.dp, end = 8.dp),
            )
        }
        Hairline()
        Row(Modifier.fillMaxWidth().height(66.dp), verticalAlignment = Alignment.CenterVertically) {
            YearStatCell(
                label = "Top label",
                value = topShare?.category?.name ?: "—",
                detail = topShare?.let { "${Money.formatRupees(it.paise)} · ${it.percent}%" },
                modifier = Modifier.weight(1f).padding(end = 8.dp),
            )
            VerticalHairline(Modifier.height(40.dp))
            YearStatCell(
                label = "Top merchant",
                value = topMerchant?.name ?: "—",
                detail = topMerchant?.let { "${Money.formatRupees(it.paise)} · ${it.count}×" },
                modifier = Modifier.weight(1f).padding(start = 12.dp, end = 8.dp),
            )
        }
        Hairline()
    }
}

@Composable
private fun YearStatCell(label: String, value: String, detail: String?, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.Center) {
        Text(text = label.uppercase(), style = Type.statKicker, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            style = Type.statValue.copy(fontSize = 18.sp, lineHeight = 22.sp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (detail != null) {
            Spacer(Modifier.height(1.dp))
            Text(
                text = detail,
                style = Type.tinyTight.copy(fontSize = 11.sp),
                color = Ledger.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** A label's share of the year: name, percent, amount and a share bar that sweeps out once. */
@Composable
private fun YearShareRow(share: CategoryShare, isTop: Boolean, enterDelayMs: Int) {
    val growth = remember { Animatable(0f) }
    LaunchedEffect(share, enterDelayMs) {
        growth.snapTo(0f)
        growth.animateTo(1f, tween(560, delayMillis = enterDelayMs, easing = FastOutSlowInEasing))
    }
    Column(Modifier.fillMaxWidth().padding(top = 9.dp, bottom = 10.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text(
                text = share.category.name,
                style = Type.body.copy(fontSize = 13.5.sp, letterSpacing = (-0.1).sp),
                modifier = Modifier.weight(1f).alignByBaseline(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "${share.percent}%",
                style = Type.tinyTight.copy(fontWeight = FontWeight.Medium),
                color = Ledger.Muted,
                textAlign = TextAlign.End,
                modifier = Modifier.width(32.dp).alignByBaseline(),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = Money.formatRupees(share.paise),
                style = Type.rowAmount.copy(fontSize = 16.sp, letterSpacing = (-0.2).sp, lineHeight = 20.sp),
                textAlign = TextAlign.End,
                modifier = Modifier.width(84.dp).alignByBaseline(),
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(7.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(2.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Ledger.Track),
        ) {
            if (share.percent > 0) {
                Box(
                    Modifier
                        .fillMaxWidth(share.percent / 100f)
                        .height(2.dp)
                        .graphicsLayer {
                            scaleX = growth.value
                            transformOrigin = TransformOrigin(0f, 0.5f)
                        }
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (isTop) Ledger.Accent else Ledger.Ink.copy(alpha = 0.78f)),
                )
            }
        }
    }
}

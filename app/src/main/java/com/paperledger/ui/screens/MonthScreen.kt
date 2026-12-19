package com.paperledger.ui.screens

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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.paperledger.core.design.MonthPulse
import com.paperledger.core.design.QuietLink
import com.paperledger.core.design.SectionHeader
import com.paperledger.core.design.Type
import com.paperledger.core.design.VerticalHairline
import com.paperledger.core.domain.CategoryShare
import com.paperledger.core.domain.MonthMath
import com.paperledger.core.domain.MonthReport
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.money.Money
import com.paperledger.ui.PushedTopRow
import java.time.YearMonth
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.tap
import java.time.LocalDate
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import com.paperledger.core.design.entrance
import com.paperledger.core.data.LedgerSettings
import com.paperledger.core.model.TxnType
import com.paperledger.core.design.StepArrow
import com.paperledger.core.design.LocalToday
import com.paperledger.core.design.RankedBarRow
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import com.paperledger.core.design.CommittedSplit

@Composable
fun MonthScreen(
    year: Int,
    month: Int,
    snapshot: LedgerSnapshot,
    settings: LedgerSettings,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onOpenCategory: (categoryId: String, year: Int, month: Int) -> Unit,
    onOpenDay: (LocalDate) -> Unit,
    onOpenYear: () -> Unit,
    onOpenBudget: (String?) -> Unit,
    onOpenMonth: (Int, Int) -> Unit,
) {
    val haptics = LocalHaptics.current
    val today = LocalToday.current
    val report = remember(snapshot, year, month, today) {
        MonthMath.buildReport(year, month, snapshot.transactions, snapshot.categories, today)
    }
    val monthName = Dates.monthName(month)
    val ym = YearMonth.of(year, month)
    // Income received this month, if any: shown as one quiet line beside the spending story.
    val incomeTotal = remember(snapshot.transactions, ym, today) {
        val range = MonthMath.monthRange(ym)
        snapshot.transactions.filter { it.type == TxnType.INCOME && it.timestamp in range }.sumOf { it.amountPaise }
    }
    val isFuture = ym.isAfter(YearMonth.from(today))
    // Who was paid the most this month: top four merchants by spend, for the analytics section.
    val topMerchants = remember(snapshot.transactions, snapshot.categories, ym) {
        val range = MonthMath.monthRange(ym)
        val categoryNames = snapshot.categories.associate { it.id to it.name }
        val totals = HashMap<String, Long>()
        val counts = HashMap<String, Int>()
        snapshot.transactions.forEach { t ->
            if (t.type == TxnType.EXPENSE && t.timestamp in range) {
                val name = t.merchant.trim().ifEmpty { categoryNames[t.categoryId] ?: "Payment" }
                totals[name] = (totals[name] ?: 0L) + t.amountPaise
                counts[name] = (counts[name] ?: 0) + 1
            }
        }
        totals.entries
            .sortedWith(
                compareByDescending<Map.Entry<String, Long>> { it.value }
                    .thenByDescending { counts[it.key] ?: 0 }
                    .thenBy { it.key },
            )
            .take(4)
            .map { Triple(it.key, it.value, counts[it.key] ?: 0) }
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
            label = "The month",
            dateline = "$monthName $year",
            modifier = Modifier.padding(top = 4.dp),
        )

        Column(Modifier.entrance(offsetY = 6.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Label(text = if (isFuture) "Planned for $monthName" else "Spent in $monthName")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StepArrow(back = true, enabled = true, contentDescription = "Previous month") {
                        val prev = ym.minusMonths(1)
                        onOpenMonth(prev.year, prev.monthValue)
                    }
                    StepArrow(back = false, enabled = !isFuture, contentDescription = "Next month") {
                        val next = ym.plusMonths(1)
                        onOpenMonth(next.year, next.monthValue)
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
            if (pct != null && report.prevTotalPaise > 0) {
                ComparisonLede(
                    pct = pct,
                    prevName = Dates.monthName(report.prevMonth),
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            if (incomeTotal > 0L) {
                Row(Modifier.padding(top = 8.dp)) {
                    Text(
                        "Received ",
                        style = Type.caption.copy(fontSize = 13.5.sp, lineHeight = 19.sp),
                        modifier = Modifier.alignByBaseline(),
                    )
                    Text(
                        Money.formatRupees(incomeTotal),
                        style = Type.rowAmount.copy(fontSize = 16.sp, lineHeight = 20.sp),
                        modifier = Modifier.alignByBaseline(),
                    )
                    Text(
                        " this month",
                        style = Type.caption.copy(fontSize = 13.5.sp, lineHeight = 19.sp),
                        modifier = Modifier.alignByBaseline(),
                    )
                }
            }
        }
        if (settings.monthlyBudgetPaise > 0L) {
            // The overall ceiling: tap to adjust it in place. Under the bar, the meter's only
            // caption is where the month is heading at the pace so far.
            Column(
                Modifier
                    .padding(top = 14.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .tap {
                        haptics.select()
                        onOpenBudget(null)
                    }
                    .padding(bottom = 2.dp),
            ) {
                BudgetMeter(
                    spentPaise = report.totalPaise,
                    budgetPaise = settings.monthlyBudgetPaise,
                )
                MonthProjectionLine(
                    report = report,
                    monthName = monthName,
                    budgetPaise = settings.monthlyBudgetPaise,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        } else {
            MonthProjectionLine(
                report = report,
                monthName = monthName,
                budgetPaise = 0L,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        if (report.hasExpenses) {
            MonthPulse(
                report = report,
                large = true,
                onDayClick = { day -> onOpenDay(LocalDate.of(year, month, day)) },
                modifier = Modifier.padding(top = 14.dp),
                headLeft = "Day by day",
                headRight = {
                    Text(
                        text = "avg ${Money.formatRupees(report.avgPerElapsedDayPaise)} a day",
                        style = Type.tinyTight,
                        color = Ledger.Muted,
                    )
                },
            )

            SectionHeader(
                left = "Where it went",
                right = "${report.shares.size} ${if (report.shares.size == 1) "category" else "categories"}",
                topPadding = 18.dp,
            )
            report.shares.forEachIndexed { index, share ->
                CategoryShareRow(
                    share = share,
                    isTop = index == 0,
                    enterDelayMs = 180 + index * 45,
                    budgetPaise = settings.categoryBudgets[share.category.id] ?: 0L,
                    onBudgetClick = { onOpenBudget(share.category.id) },
                    onClick = { onOpenCategory(share.category.id, year, month) },
                )
            }

            StatsRow(report)

            if (report.hasCommitted) {
                CommittedSplit(
                    committedPaise = report.committedPaise,
                    everydayPaise = report.everydayPaise,
                    percent = report.committedPercent,
                    modifier = Modifier.padding(top = 22.dp),
                )
            }

            if (topMerchants.isNotEmpty()) {
                SectionHeader(left = "Who you paid", topPadding = 22.dp)
                val topMerchantPaise = topMerchants.first().second.toFloat().coerceAtLeast(1f)
                topMerchants.forEachIndexed { index, (name, paise, count) ->
                    RankedBarRow(
                        name = name,
                        meta = "${count}×",
                        amount = Money.formatRupees(paise),
                        fraction = paise.toFloat() / topMerchantPaise,
                        isTop = index == 0,
                        enterDelayMs = 120 + index * 45,
                    )
                }
            }
        } else {
            InkRule(Modifier.padding(top = 22.dp))
            Column(
                Modifier.fillMaxWidth().padding(top = 38.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                com.paperledger.core.design.OrnamentRule()
                Spacer(Modifier.height(20.dp))
                Text(
                    text = if (isFuture) "Nothing planned yet." else "A quiet month.",
                    style = Type.zeroTitle,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (isFuture) "When the month arrives, its days will fill in here."
                    else if (ym.isBefore(YearMonth.from(today))) "No payments were logged in this month."
                    else "Once you add a payment, the month takes shape here — day by day, category by category.",
                    style = Type.zeroLine,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
                // Adding always logs against today, so only offer it while looking at the current month.
                if (ym == YearMonth.from(today)) {
                    Spacer(Modifier.height(16.dp))
                    QuietLink("+ Add a payment", onClick = onAdd)
                }
            }
        }
        // The bottom bar is persistent: leave room for it under the last row.
        QuietLink(
            text = "The whole year ›",
            onClick = onOpenYear,
            modifier = Modifier.padding(top = 20.dp),
        )
        Spacer(Modifier.height(66.dp + 28.dp))
    }
}

@Composable
private fun CategoryShareRow(
    share: CategoryShare,
    isTop: Boolean,
    enterDelayMs: Int,
    budgetPaise: Long,
    onBudgetClick: () -> Unit,
    onClick: () -> Unit,
) {
    val haptics = LocalHaptics.current
    // The fill sweeps out to its share once, with a small stagger down the list. scaleX is read
    // in the layer (draw phase), so the sweep costs no recomposition.
    val growth = remember { Animatable(0f) }
    LaunchedEffect(share, enterDelayMs) {
        growth.animateTo(1f, tween(560, delayMillis = enterDelayMs, easing = FastOutSlowInEasing))
    }
    // Tapping a label opens Activity filtered to it — the bar, share and amount are the affordance.
    Column(
        Modifier
            .fillMaxWidth()
            .tap {
                haptics.select()
                onClick()
            }
            .padding(top = 9.dp, bottom = 10.dp),
    ) {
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
                overflow = TextOverflow.Ellipsis,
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
                        .background(if (isTop) Ledger.Accent else Ledger.Ink.copy(alpha = 0.78f)),
                )
            }
        }
        if (budgetPaise > 0L) {
            val over = share.paise > budgetPaise
            val left = budgetPaise - share.paise
            // Tapping the caption edits this label's budget; tapping the rest of the row drills down.
            Text(
                text = if (over) "${Money.formatRupees(-left)} over the ${Money.formatRupees(budgetPaise)} budget ›"
                else "${Money.formatRupees(left)} left of ${Money.formatRupees(budgetPaise)} budget ›",
                style = Type.caption.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
                color = if (over) Ledger.Accent else Ledger.Muted,
                modifier = Modifier
                    .padding(top = 4.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .tap {
                        haptics.select()
                        onBudgetClick()
                    }
                    .padding(top = 2.dp, bottom = 2.dp, end = 4.dp),
            )
        }
    }
}

@Composable
private fun StatsRow(report: MonthReport) {
    Column(Modifier.fillMaxWidth().padding(top = 20.dp)) {
        InkRule()
        Row(Modifier.fillMaxWidth().height(70.dp), verticalAlignment = Alignment.CenterVertically) {
            StatCell(
                label = "Daily average",
                modifier = Modifier.weight(1f).padding(end = 8.dp),
            ) {
                Text(
                    text = if (report.avgPerElapsedDayPaise > 0) Money.formatRupees(report.avgPerElapsedDayPaise) else "—",
                    style = Type.statValue,
                )
            }
            VerticalHairline(Modifier.height(44.dp))
            StatCell(
                label = "No-spend days",
                modifier = Modifier.weight(1f).padding(start = 12.dp, end = 8.dp),
            ) {
                Row {
                    Text(
                        text = report.noSpendDays.toString(),
                        style = Type.statValue,
                        modifier = Modifier.alignByBaseline(),
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = "of ${report.elapsedDays}",
                        style = Type.tinyTight.copy(fontWeight = FontWeight.Medium),
                        color = Ledger.Muted,
                        modifier = Modifier.alignByBaseline(),
                    )
                }
            }
            VerticalHairline(Modifier.height(44.dp))
            StatCell(
                label = "Heaviest day",
                modifier = Modifier.weight(1.05f).padding(start = 12.dp),
            ) {
                val heaviest = report.heaviest
                Column {
                    Text(
                        text = heaviest?.let { Money.formatRupees(it.paise) } ?: "—",
                        style = Type.statValue,
                        maxLines = 1,
                    )
                    if (heaviest != null) {
                        Spacer(Modifier.height(1.dp))
                        Text(
                            text = "${heaviest.day} ${Dates.monthName(report.month)}",
                            style = Type.tinyTight.copy(fontSize = 11.sp),
                            color = Ledger.Muted,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        Hairline()
    }
}

@Composable
private fun StatCell(label: String, modifier: Modifier = Modifier, value: @Composable () -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.Center) {
        Text(
            text = label.uppercase(),
            style = Type.statKicker,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(5.dp))
        value()
    }
}

/**
 * Where the current month is heading: elapsed-day pace extended to the last day. One quiet
 * caption under the budget meter (its only caption), or on its own when no budget is set.
 * When a budget is set the delta against it is named — terracotta only when the month is
 * heading over it. Nothing is shown for past months, future months or empty months.
 */
@Composable
private fun MonthProjectionLine(
    report: MonthReport,
    monthName: String,
    budgetPaise: Long,
    modifier: Modifier = Modifier,
) {
    val projected = report.projectedTotalPaise
    if (projected <= 0L || report.dayCount <= 0) return
    val endLabel = "${report.dayCount} $monthName"
    val base = "At this pace, about ${Money.formatRupees(projected)} by $endLabel"
    val delta = if (budgetPaise > 0L) projected - budgetPaise else 0L
    val style = Type.caption.copy(fontSize = 12.5.sp, lineHeight = 17.sp)
    Text(
        text = buildAnnotatedString {
            append(base)
            when {
                budgetPaise > 0L && delta > 0L -> withStyle(SpanStyle(color = Ledger.Accent)) {
                    append(" — ${Money.formatRupees(delta)} over budget")
                }
                budgetPaise > 0L && delta < 0L -> append(" — ${Money.formatRupees(-delta)} under budget")
                budgetPaise > 0L -> append(" — right on budget")
            }
            append(".")
        },
        style = style,
        color = Ledger.Muted,
        modifier = modifier,
    )
}

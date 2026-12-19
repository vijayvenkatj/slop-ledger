package com.paperledger.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperledger.core.date.Dates
import com.paperledger.core.design.Dateline
import com.paperledger.core.design.Hairline
import com.paperledger.core.design.InkRule
import com.paperledger.core.design.Label
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.Monogram
import com.paperledger.core.design.MonthPulse
import com.paperledger.core.design.OrnamentRule
import com.paperledger.core.design.QuietLink
import com.paperledger.core.design.RowAmount
import com.paperledger.core.design.SansFamily
import com.paperledger.core.design.SectionHeader
import com.paperledger.core.design.SerifFamily
import com.paperledger.core.design.Type
import com.paperledger.core.design.tap
import com.paperledger.core.domain.MonthMath
import com.paperledger.core.model.Autopay
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.model.Txn
import com.paperledger.core.model.TxnType
import com.paperledger.core.model.category
import com.paperledger.core.model.displayName
import com.paperledger.core.money.Money
import com.paperledger.ui.Tab
import com.paperledger.ui.TabScaffold
import com.paperledger.ui.rememberNavBarBottom
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.flow.filter
import com.paperledger.ui.LocalTabReselect
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import com.paperledger.core.model.merchantKey
import com.paperledger.core.design.Chip
import com.paperledger.core.design.entrance
import com.paperledger.core.data.LedgerSettings
import com.paperledger.core.design.LocalToday
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import com.paperledger.core.design.InlinePill
import com.paperledger.ui.daysUntil
import com.paperledger.ui.duePhrase
import com.paperledger.ui.isDueSoon
import com.paperledger.core.design.AnimatedBigAmount

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    snapshot: LedgerSnapshot,
    onTab: (Tab) -> Unit,
    onAdd: () -> Unit,
    onOpenMonth: (Int, Int) -> Unit,
    onOpenReceipt: (String) -> Unit,
    onEditAutopay: (String) -> Unit,
    onMarkPaid: (String) -> Unit,
    onRepeat: (String) -> Unit,
    onOpenBudget: (String?) -> Unit,
    settings: LedgerSettings,
) {
    val haptics = LocalHaptics.current
    val today = LocalToday.current
    val ym = YearMonth.from(today)
    val report = remember(snapshot, today) {
        MonthMath.buildReport(ym.year, ym.monthValue, snapshot.transactions, snapshot.categories, today)
    }
    val monthTxns = remember(snapshot, ym) {
        val range = MonthMath.monthRange(ym)
        snapshot.transactions.filter { it.timestamp in range }
    }
    val todayTxns = remember(snapshot, today) {
        snapshot.transactions.filter { Dates.dateOfMillis(it.timestamp) == today }
            .sortedWith(compareByDescending<Txn> { it.timestamp })
    }
    val firstRun = snapshot.transactions.isEmpty() && snapshot.autopays.isEmpty()
    // "Again": the merchants you log most often, each with the amount you paid them last time.
    // One tap opens the Add sheet pre-filled — an amount and a name become a single confirm.
    val repeats = remember(snapshot.transactions) {
        snapshot.transactions
            .asSequence()
            .filter { it.type == TxnType.EXPENSE && it.merchant.isNotBlank() }
            .sortedByDescending { it.timestamp }
            .groupBy { merchantKey(it.merchant) }
            .mapNotNull { (_, list) -> list.firstOrNull()?.let { Triple(it, list.size, it.timestamp) } }
            .filter { it.second >= 2 }
            .sortedWith(compareByDescending<Triple<Txn, Int, Long>> { it.second }.thenByDescending { it.third })
            .take(3)
            .map { it.first }
    }
    // Upcoming bills only: income plans live on the Autopay tab and never flatter this list.
    val activePlans = remember(snapshot.autopays) {
        snapshot.autopays.filter { !it.paused && it.type == TxnType.EXPENSE }.sortedBy { it.nextDueEpochDay }
    }
    // Income received this month, if any: one quiet line beside the spending story.
    val incomeThisMonth = remember(snapshot.transactions, ym) {
        val range = MonthMath.monthRange(ym)
        snapshot.transactions.filter { it.type == TxnType.INCOME && it.timestamp in range }.sumOf { it.amountPaise }
    }
    
    val upcoming = activePlans.take(2)

    // Tapping the active Home tab again glides back to the top.
    val scrollState = rememberScrollState()
    val reselect = LocalTabReselect.current
    LaunchedEffect(reselect) {
        reselect.events.filter { it == Tab.HOME }.collect { scrollState.animateScrollTo(0) }
    }

    TabScaffold {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(scrollState)
                .padding(top = 4.dp),
        ) {
            Column(Modifier.padding(horizontal = 26.dp)) {
                // ---- wordmark bar
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("Paper ", style = Type.wordmark, color = Ledger.Ink)
                        Text(
                            "Ledger",
                            style = Type.wordmark.copy(fontStyle = FontStyle.Italic, color = Ledger.Accent),
                        )
                    }
                    Dateline(Dates.monthName(today.monthValue))
                }

                // Front-page double rule under the masthead: a fuller ink line over a whisper
                // hairline, the way a newspaper flag sits above its first column.
                Spacer(Modifier.height(7.dp))
                InkRule()
                Spacer(Modifier.height(2.dp))
                Hairline()

                // The hero settles in once when Home appears (draw-phase only, no recomposition).
                Column(Modifier.entrance(offsetY = 6.dp)) {
                    Label("Spent this month", Modifier.padding(top = 15.dp))
                    AnimatedBigAmount(
                        amountPaise = report.totalPaise,
                        digitSize = 64,
                        rupeeSize = 34,
                        letterSpacing = (-2.2).sp,
                        modifier = Modifier.padding(top = 8.dp),
                    )

                    val pct = report.comparisonPct
                    if (pct != null && report.prevTotalPaise > 0) {
                        ComparisonLede(
                            pct = pct,
                            prevName = "last month",
                            modifier = Modifier.padding(top = 10.dp),
                        )
                    }
                    if (settings.monthlyBudgetPaise > 0L) {
                        val left = settings.monthlyBudgetPaise - report.totalPaise
                        val over = left < 0L
                        Text(
                            text = when {
                                report.totalPaise == 0L -> "${Money.formatRupees(settings.monthlyBudgetPaise)} budget for the month"
                                over -> "${Money.formatRupees(-left)} over your ${Money.formatRupees(settings.monthlyBudgetPaise)} budget"
                                else -> "${Money.formatRupees(left)} left of your ${Money.formatRupees(settings.monthlyBudgetPaise)} budget"
                            },
                            style = Type.caption.copy(fontSize = 13.5.sp, lineHeight = 19.sp),
                            color = if (over) Ledger.Accent else Ledger.Muted,
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .tap {
                                    haptics.select()
                                    onOpenBudget(null)
                                }
                                .padding(top = 2.dp, bottom = 2.dp),
                        )
                    }
                    if (incomeThisMonth > 0L) {
                        Text(
                            text = "${Money.formatRupees(incomeThisMonth)} received this month",
                            style = Type.caption.copy(fontSize = 13.5.sp, lineHeight = 19.sp),
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }

                if (repeats.isNotEmpty()) {
                    Row(
                        Modifier.fillMaxWidth().padding(top = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Label("Again")
                        Spacer(Modifier.width(10.dp))
                        FlowRow(
                            Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            repeats.forEach { r ->
                                Chip(
                                    text = "${r.displayName(snapshot.categories)} · ${Money.formatRupees(r.amountPaise)}",
                                    selected = false,
                                    small = true,
                                    onClick = { onRepeat(r.id) },
                                )
                            }
                        }
                    }
                }

                if (report.hasExpenses) {
                    MonthPulse(
                        report = report,
                        modifier = Modifier.padding(top = 16.dp),
                        headRight = {
                            Text(
                                buildAnnotatedString {
                                    withStyle(
                                        SpanStyle(
                                            fontFamily = SansFamily,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 10.5.sp,
                                            letterSpacing = 0.sp,
                                            color = Ledger.Muted,
                                            fontFeatureSettings = "tnum",
                                        )
                                    ) {
                                        append("avg ${Money.formatRupees(report.avgPerElapsedDayPaise)} ")
                                    }
                                    withStyle(
                                        SpanStyle(
                                            fontFamily = SerifFamily,
                                            fontStyle = FontStyle.Italic,
                                            fontSize = 12.5.sp,
                                            color = Ledger.Accent,
                                        )
                                    ) {
                                        append("· The month ›")
                                    }
                                },
                            )
                        },
                        onClick = { onOpenMonth(ym.year, ym.monthValue) },
                    )
                    InkRule(Modifier.padding(top = 16.dp))
                } else {
                    InkRule(Modifier.padding(top = 22.dp))
                }

                if (firstRun) {
                    // ---- first-run zero state (the ledger has never been used)
                    Column(
                        Modifier.fillMaxWidth().padding(top = 38.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        OrnamentRule()
                        Spacer(Modifier.height(20.dp))
                        Text("A quiet start.", style = Type.zeroTitle)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Nothing here yet.\nYour first payment takes two taps.",
                            style = Type.zeroLine,
                            modifier = Modifier.widthIn(max = 300.dp),
                        )
                        Spacer(Modifier.height(16.dp))
                        QuietLink("+ Add your first payment", onClick = onAdd)
                    }
                } else {
                    // ---- upcoming autopays (next two)
                    if (upcoming.isNotEmpty()) {
                        val sum = upcoming.sumOf { it.amountPaise }
                        SectionHeader(
                            left = "Upcoming",
                            right = "${Money.formatRupees(sum)} · ${upcoming.size} ${if (upcoming.size == 1) "plan" else "plans"}",
                        )
                        upcoming.forEach { plan ->
                            UpcomingRow(
                                plan = plan,
                                today = today,
                                onOpen = { haptics.select(); onEditAutopay(plan.id) },
                                onMarkPaid = { onMarkPaid(plan.id) },
                            )
                        }
                    }

                    // ---- today
                    val todayExpense = todayTxns.filter { it.type == TxnType.EXPENSE }.sumOf { it.amountPaise }
                    val todayIncome = todayTxns.filter { it.type == TxnType.INCOME }.sumOf { it.amountPaise }
                    val todayTotalText = when {
                        todayExpense > 0 || todayIncome == 0L -> Money.formatRupees(todayExpense)
                        else -> "+" + Money.formatRupees(todayIncome)
                    }
                    // The total above is expenses only, so count expenses whenever there are any.
                    val todayCount = if (todayExpense > 0) todayTxns.count { it.type == TxnType.EXPENSE } else todayTxns.size
                    SectionHeader(
                        left = "Today",
                        right = "$todayCount ${if (todayCount == 1) "payment" else "payments"} · $todayTotalText",
                    )
                    if (todayTxns.isEmpty()) {
                        // A dead end reads like a bug; offer the two-tap next step instead.
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp)
                                .tap { haptics.select(); onAdd() }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "Nothing logged today yet.",
                                style = Type.caption.copy(fontSize = 13.5.sp),
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "+ Add a payment",
                                style = Type.italic.copy(fontSize = 13.5.sp, color = Ledger.Accent),
                            )
                        }
                    } else {
                        todayTxns.forEach { txn ->
                            TodayRow(txn, snapshot) { haptics.select(); onOpenReceipt(txn.id) }
                        }
                    }
                }
            }
            Spacer(Modifier.height(66.dp + 28.dp + rememberNavBarBottom()))
        }
    }
}

/** "↓ 8% less than last month" — accent when spending fell, muted ink when it rose. */
@Composable
fun ComparisonLede(pct: Int, prevName: String, modifier: Modifier = Modifier) {
    if (pct == 0) {
        Text("Same as $prevName", style = Type.captionLarge, modifier = modifier)
        return
    }
    val down = pct < 0
    // Mixed sans figure + serif italic: seat both on one baseline instead of centring boxes.
    Row(modifier) {
        Text(
            text = (if (down) "↓ " else "↑ ") + abs(pct) + "%",
            style = Type.ledeBold,
            color = if (down) Ledger.Accent else Ledger.Ink,
            modifier = Modifier.alignByBaseline(),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = if (down) "less than $prevName" else "more than $prevName",
            style = Type.captionLarge,
            color = Ledger.Muted,
            modifier = Modifier.alignByBaseline(),
        )
    }
}

/**
 * An upcoming bill on Home. When it is due within a week (or overdue) the row grows a little and
 * carries the same ink MARK PAID pill as the Autopay tab, so paying from Home is one tap — the
 * rest of the row still opens the plan.
 */
@Composable
private fun UpcomingRow(
    plan: Autopay,
    today: LocalDate,
    onOpen: () -> Unit,
    onMarkPaid: () -> Unit,
) {
    val due = LocalDate.ofEpochDay(plan.nextDueEpochDay)
    val days = daysUntil(plan.nextDueEpochDay, today)
    val dueSoon = isDueSoon(days)
    Row(
        Modifier
            .fillMaxWidth()
            .height(if (dueSoon) 68.dp else 56.dp)
            .tap(onClick = onOpen),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Monogram(plan.name)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(plan.name, style = Type.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(1.dp))
            Text(
                text = if (dueSoon) duePhrase(days) else "renews on the ${Dates.ordinal(due.dayOfMonth)}",
                style = Type.caption,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        if (dueSoon) {
            Column(horizontalAlignment = Alignment.End) {
                RowAmount(Money.formatAmount(plan.amountPaise))
                Spacer(Modifier.height(3.dp))
                InlinePill("Mark paid", onClick = onMarkPaid)
            }
        } else {
            RowAmount(Money.formatAmount(plan.amountPaise))
        }
    }
    Hairline()
}

@Composable
private fun TodayRow(txn: Txn, snapshot: LedgerSnapshot, onClick: () -> Unit) {
    val cat = snapshot.category(txn.categoryId)
    Row(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .tap(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Monogram(txn.displayName(snapshot.categories), soft = true)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(txn.displayName(snapshot.categories), style = Type.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(1.dp))
            Text(cat?.name ?: "Other", style = Type.caption, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        RowAmount(
            text = Money.formatAmount(txn.amountPaise),
            prefix = if (txn.type == TxnType.INCOME) "+" else "",
        )
    }
    Hairline()
}

/** Quiet empty block shared by pushed-page zero states. */
@Composable
fun QuietEmptyBlock(
    title: String,
    copy: String,
    linkText: String,
    onLink: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxWidth().padding(top = 38.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        OrnamentRule()
        Spacer(Modifier.height(20.dp))
        Text(title, style = Type.zeroTitle, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(copy, style = Type.zeroLine, modifier = Modifier.widthIn(max = 268.dp))
        Spacer(Modifier.height(16.dp))
        QuietLink(linkText, onClick = onLink)
    }
}

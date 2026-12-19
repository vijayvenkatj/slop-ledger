package com.paperledger.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperledger.core.date.Dates
import com.paperledger.core.design.ConfirmDialog
import com.paperledger.core.design.Dateline
import com.paperledger.core.design.Dot
import com.paperledger.core.design.Hairline
import com.paperledger.core.design.InkRule
import com.paperledger.core.design.InlinePill
import com.paperledger.core.design.Label
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.Monogram
import com.paperledger.core.design.QuietLink
import com.paperledger.core.design.RowAmount
import com.paperledger.core.design.SectionHeader
import com.paperledger.core.design.Type
import com.paperledger.core.design.tap
import com.paperledger.core.model.Autopay
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.money.Money
import com.paperledger.app.LedgerActions
import com.paperledger.ui.Tab
import com.paperledger.ui.TabScaffold
import com.paperledger.ui.daysUntil
import com.paperledger.ui.dueSubtitle
import com.paperledger.ui.isDueSoon
import com.paperledger.ui.nextPillText
import com.paperledger.ui.plansPhrase
import com.paperledger.ui.rememberNavBarBottom
import java.time.LocalDate
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.flow.filter
import com.paperledger.ui.LocalTabReselect
import com.paperledger.core.model.TxnType
import com.paperledger.ui.incomeSubtitle
import com.paperledger.core.design.LocalToday
import com.paperledger.ui.cadenceLabel
import com.paperledger.ui.duePhrase
import com.paperledger.core.design.AnimatedBigAmount

@Composable
fun AutopayScreen(
    vm: LedgerActions,
    snapshot: LedgerSnapshot,
    remindersOn: Boolean,
    onTab: (Tab) -> Unit,
    onAdd: () -> Unit,
    /** Opens an existing plan for editing. Adding always goes through [onAddPlan]. */
    onOpenPlan: (String) -> Unit,
    onAddPlan: (TxnType) -> Unit,
    onMarkPaid: (String) -> Unit,
    onSkip: (String) -> Unit,
) {
    val haptics = LocalHaptics.current
    val today = LocalToday.current
    // Completed one-time plans rest in their own quiet "Done" section; they never count as
    // active, never show a due pill and never get reminders.
    val completed = remember(snapshot.autopays) {
        snapshot.autopays.filter { it.completedAt != null }.sortedByDescending { it.completedAt }
    }
    val activeAll = remember(snapshot.autopays) {
        snapshot.autopays.filter { !it.paused && it.completedAt == null }.sortedBy { it.nextDueEpochDay }
    }
    // Bills out (autopay) and money in (income plans) live in separate sections; the hero
    // total is the monthly outgoings only, so income never flatters it.
    val active = remember(activeAll) { activeAll.filter { it.type == TxnType.EXPENSE } }
    val income = remember(activeAll) { activeAll.filter { it.type == TxnType.INCOME } }
    val paused = remember(snapshot.autopays) {
        snapshot.autopays.filter { it.paused && it.completedAt == null }.sortedBy { it.nextDueEpochDay }
    }
    // Monthly equivalent of what actually repeats: quarterly and yearly plans count as one
    // month's share of their amount, and one-time plans are left out — they aren't a monthly outgoing.
    val recurring = remember(active) { active.filter { it.intervalMonths > 0 } }
    val total = recurring.sumOf { Money.monthlyEquivalent(it.amountPaise, it.intervalMonths) }
    val anyNonMonthly = recurring.any { it.intervalMonths > 1 }
    var manage by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<Autopay?>(null) }

    pendingDelete?.let { plan ->
        val isIncome = plan.type == TxnType.INCOME
        ConfirmDialog(
            kicker = if (isIncome) "Delete income" else "Delete autopay",
            title = "Delete ${plan.name}?",
            body = when {
                isIncome -> "Its past entries stay in your ledger. The next one on ${Dates.formatDayMonth(LocalDate.ofEpochDay(plan.nextDueEpochDay))} will be removed."
                plan.isOneTime -> "Its past payments stay in your ledger. This one-time plan on ${Dates.formatDayMonth(LocalDate.ofEpochDay(plan.nextDueEpochDay))} will be removed."
                else -> "Its past payments stay in your ledger. The next renewal on ${Dates.formatDayMonth(LocalDate.ofEpochDay(plan.nextDueEpochDay))} will be removed."
            },
            confirmLabel = if (isIncome) "Delete income" else "Delete autopay",
            onConfirm = {
                val id = plan.id
                vm.deleteAutopay(id) { pendingDelete = null }
            },
            onDismiss = { pendingDelete = null },
        )
    }

    val scrollState = rememberScrollState()
    val reselect = LocalTabReselect.current
    LaunchedEffect(reselect) {
        reselect.events.filter { it == Tab.AUTOPAY }.collect { scrollState.animateScrollTo(0) }
    }

    TabScaffold {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(scrollState)
                .padding(top = 6.dp),
        ) {
            Column(Modifier.padding(horizontal = 26.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Label("Recurring")
                    Dateline(if (snapshot.autopays.isEmpty()) "0 plans" else "${active.size} active")
                }
                Text("Autopay", style = Type.pageTitle, modifier = Modifier.padding(top = 4.dp))
                AnimatedBigAmount(
                    amountPaise = total,
                    digitSize = 46,
                    rupeeSize = 24,
                    letterSpacing = (-1.4).sp,
                    modifier = Modifier.padding(top = 18.dp),
                )
                Text(
                    text = when {
                        snapshot.autopays.isEmpty() -> "nothing recurring yet"
                        active.isEmpty() -> "no active plans"
                        recurring.isEmpty() -> "one-time plans only"
                        anyNonMonthly -> "a month on average, across ${plansPhrase(recurring.size)}"
                        else -> "per month, across ${plansPhrase(recurring.size)}"
                    },
                    style = Type.caption.copy(fontSize = 14.sp, lineHeight = 20.sp),
                    modifier = Modifier.padding(top = 8.dp),
                )

                if (activeAll.isEmpty() && paused.isEmpty() && completed.isEmpty()) {
                    // ---- zero state
                    InkRule(Modifier.padding(top = 22.dp))
                    QuietEmptyBlock(
                        title = "Nothing repeats yet.",
                        copy = "Add the bills that come back every month — rent, phone, streaming — and we'll remind you the day before each one.",
                        linkText = "+ Add your first autopay",
                        onLink = { haptics.select(); onAddPlan(TxnType.EXPENSE) },
                    )
                } else {
                    val next = activeAll.firstOrNull()
                    if (next != null) {
                        Row(
                            Modifier
                                .padding(top = 16.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .border(1.dp, Ledger.AccentLine, RoundedCornerShape(999.dp))
                                .tap { haptics.select(); onMarkPaid(next.id) }
                                .padding(horizontal = 13.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Dot(Ledger.Accent, 5.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                nextPillText(next, today),
                                style = Type.micro.copy(color = Ledger.Accent, letterSpacing = 1.1.sp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    if (active.isNotEmpty()) {
                        SectionHeader(
                            left = "Active",
                            rightContent = {
                                Text(
                                    if (manage) "Done" else "Manage",
                                    style = Type.tiny,
                                    color = if (manage) Ledger.Accent else Ledger.Muted,
                                    modifier = Modifier
                                        .tap { haptics.select(); manage = !manage }
                                        .padding(horizontal = 8.dp, vertical = 9.dp),
                                )
                            },
                        )
                        active.forEachIndexed { index, plan ->
                            AutopayRow(
                                plan = plan,
                                today = today,
                                isNext = index == 0,
                                manage = manage,
                                onOpen = { haptics.select(); onOpenPlan(plan.id) },
                                onMarkPaid = { onMarkPaid(plan.id) },
                                onSkip = { onSkip(plan.id) },
                                onPause = { vm.setAutopayPaused(plan.id, true) },
                                onDelete = { pendingDelete = plan },
                            )
                        }
                    } else {
                        Spacer(Modifier.height(14.dp))
                        Hairline()
                    }
                    QuietLink(
                        text = "+ Add an autopay",
                        onClick = { haptics.select(); onAddPlan(TxnType.EXPENSE) },
                        modifier = Modifier.padding(top = 16.dp),
                    )

                    // Recurring income (salary and the like): shown apart, never in the total above.
                    if (income.isNotEmpty()) {
                        val incomeRecurring = income.filter { it.intervalMonths > 0 }
                        val incomeMonthly = incomeRecurring.sumOf { Money.monthlyEquivalent(it.amountPaise, it.intervalMonths) }
                        val incomeNonMonthly = incomeRecurring.any { it.intervalMonths > 1 }
                        SectionHeader(
                            left = "Income",
                            right = when {
                                incomeRecurring.isEmpty() -> "one-time only"
                                incomeNonMonthly -> "${Money.formatRupees(incomeMonthly)} a month on average"
                                else -> "${Money.formatRupees(incomeMonthly)} a month"
                            },
                            topPadding = 22.dp,
                        )
                        income.forEach { plan ->
                            AutopayRow(
                                plan = plan,
                                today = today,
                                isNext = plan.id == next?.id,
                                manage = manage,
                                onOpen = { haptics.select(); onOpenPlan(plan.id) },
                                onMarkPaid = { onMarkPaid(plan.id) },
                                onSkip = { onSkip(plan.id) },
                                onPause = { vm.setAutopayPaused(plan.id, true) },
                                onDelete = { pendingDelete = plan },
                            )
                        }
                    }
                    QuietLink(
                        text = "+ Add income",
                        onClick = { haptics.select(); onAddPlan(TxnType.INCOME) },
                        modifier = Modifier.padding(top = 12.dp),
                    )

                    if (paused.isNotEmpty()) {
                        SectionHeader(
                            left = "Paused",
                            right = "${paused.size} ${if (paused.size == 1) "plan" else "plans"}",
                        )
                        paused.forEach { plan ->
                            PausedRow(
                                plan = plan,
                                manage = manage,
                                onOpen = { haptics.select(); onOpenPlan(plan.id) },
                                onResume = { vm.setAutopayPaused(plan.id, false) },
                                onDelete = { pendingDelete = plan },
                            )
                        }
                    }

                    // One-time plans that have been paid (or skipped) rest here, quietly.
                    if (completed.isNotEmpty()) {
                        SectionHeader(
                            left = "Done",
                            rightContent = if (active.isEmpty()) {
                                {
                                    Text(
                                        if (manage) "Done" else "Edit",
                                        style = Type.tiny,
                                        color = if (manage) Ledger.Accent else Ledger.Muted,
                                        modifier = Modifier
                                            .tap { haptics.select(); manage = !manage }
                                            .padding(horizontal = 8.dp, vertical = 9.dp),
                                    )
                                }
                            } else null,
                            right = if (active.isEmpty()) null else "${completed.size} ${if (completed.size == 1) "plan" else "plans"}",
                        )
                        completed.forEach { plan ->
                            DoneRow(plan = plan, today = today, manage = manage, onDelete = { pendingDelete = plan })
                        }
                    }

                    Text(
                        text = if (remindersOn) "A gentle reminder arrives the day before each renewal."
                        else "Reminders are off. Your plans still track renewals here — turn them on in Settings.",
                        style = Type.caption,
                        modifier = Modifier.padding(top = 18.dp),
                    )
                }
            }
            Spacer(Modifier.height(66.dp + 28.dp + rememberNavBarBottom()))
        }
    }
}

@Composable
private fun AutopayRow(
    plan: Autopay,
    today: LocalDate,
    isNext: Boolean,
    manage: Boolean,
    onOpen: () -> Unit,
    onMarkPaid: () -> Unit,
    onSkip: () -> Unit,
    onPause: () -> Unit,
    onDelete: () -> Unit,
) {
    val haptics = LocalHaptics.current
    val due = LocalDate.ofEpochDay(plan.nextDueEpochDay)
    val days = daysUntil(plan.nextDueEpochDay, today)
    val dueSoon = isDueSoon(days)
    val income = plan.type == TxnType.INCOME
    Row(
        Modifier.fillMaxWidth().height(68.dp).tap(onClick = onOpen),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Monogram(plan.name)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(plan.name, style = Type.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            val cadence = cadenceLabel(plan.intervalMonths)
            Text(
                text = when {
                    isNext && cadence != null -> "${duePhrase(days, income)} · $cadence"
                    cadence != null -> "$cadence · next ${Dates.formatShort(due, today)}"
                    income && isNext -> incomeSubtitle(days, due)
                    income -> "repeats on the ${Dates.ordinal(due.dayOfMonth)}"
                    isNext -> dueSubtitle(days, due)
                    else -> "renews on the ${Dates.ordinal(due.dayOfMonth)}"
                },
                style = Type.caption,
                color = if (isNext) Ledger.Accent else Ledger.Muted,
                maxLines = 2,
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            RowAmount(Money.formatAmount(plan.amountPaise))
            Spacer(Modifier.height(3.dp))
            when {
                manage -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "SKIP",
                        style = Type.micro.copy(color = Ledger.Muted),
                        modifier = Modifier
                            .tap { haptics.select(); onSkip() }
                            .padding(horizontal = 5.dp, vertical = 10.dp),
                    )
                    Spacer(Modifier.width(2.dp))
                    Text(
                        "PAUSE",
                        style = Type.micro.copy(color = Ledger.Muted),
                        modifier = Modifier
                            .tap { haptics.select(); onPause() }
                            .padding(horizontal = 5.dp, vertical = 10.dp),
                    )
                    Spacer(Modifier.width(2.dp))
                    Text(
                        "DELETE",
                        style = Type.micro.copy(color = Ledger.Accent),
                        modifier = Modifier
                            .tap { haptics.reject(); onDelete() }
                            .padding(horizontal = 5.dp, vertical = 10.dp),
                    )
                }
                dueSoon -> InlinePill(if (income) "Mark received" else "Mark paid", onClick = onMarkPaid)
                else -> Text(
                    if (income) "EXPECTED" else "ACTIVE",
                    style = Type.micro.copy(color = Ledger.Accent),
                )
            }
        }
    }
    Hairline()
}

@Composable
private fun PausedRow(
    plan: Autopay,
    manage: Boolean,
    onOpen: () -> Unit,
    onResume: () -> Unit,
    onDelete: () -> Unit,
) {
    val haptics = LocalHaptics.current
    Row(
        Modifier.fillMaxWidth().height(64.dp).tap(onClick = onOpen),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Monogram(plan.name, muted = true)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(plan.name, style = Type.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text("paused · not counted", style = Type.caption, maxLines = 2)
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            RowAmount(Money.formatAmount(plan.amountPaise), color = Ledger.Muted)
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "RESUME",
                    style = Type.micro.copy(color = if (manage) Ledger.Muted else Ledger.Accent),
                    modifier = Modifier
                        .tap {
                            // The inner action must win over the row tap.
                            haptics.select()
                            onResume()
                        }
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                )
                if (manage) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "DELETE",
                        style = Type.micro.copy(color = Ledger.Accent),
                        modifier = Modifier
                            .tap { haptics.reject(); onDelete() }
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
    Hairline()
}

/**
 * A one-time plan that has been paid (or skipped): muted, not tappable, no due pill and no
 * actions until "Edit" (Manage) reveals DELETE in the section header.
 */
@Composable
private fun DoneRow(plan: Autopay, today: LocalDate, manage: Boolean, onDelete: () -> Unit) {
    val haptics = LocalHaptics.current
    val done = Dates.dateOfMillis(plan.completedAt ?: 0L)
    val doneLabel = "${done.dayOfMonth} ${Dates.monthShort(done.monthValue)} ${done.year}"
    Row(
        Modifier
            .fillMaxWidth()
            .height(60.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Monogram(plan.name, muted = true)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(plan.name, style = Type.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(1.dp))
            Text("once · completed $doneLabel", style = Type.caption, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        if (manage) {
            Text(
                "DELETE",
                style = Type.micro.copy(color = Ledger.Accent),
                modifier = Modifier
                    .tap {
                        haptics.reject()
                        onDelete()
                    }
                    .padding(horizontal = 8.dp, vertical = 10.dp),
            )
        } else {
            RowAmount(text = Money.formatAmount(plan.amountPaise), color = Ledger.Muted)
        }
    }
    Hairline()
}

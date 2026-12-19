package com.paperledger.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.Radius
import com.paperledger.core.design.Type
import com.paperledger.core.designsystem.charts.DailyColumns
import com.paperledger.core.designsystem.components.BrandHeader
import com.paperledger.core.designsystem.components.Chip
import com.paperledger.core.designsystem.components.DeltaLine
import com.paperledger.core.designsystem.components.HeroCard
import com.paperledger.core.designsystem.components.InlinePill
import com.paperledger.core.designsystem.components.ListCard
import com.paperledger.core.designsystem.components.ListDivider
import com.paperledger.core.designsystem.components.ListRow
import com.paperledger.core.designsystem.components.Meta
import com.paperledger.core.designsystem.components.MonogramTile
import com.paperledger.core.designsystem.components.PrimaryButton
import com.paperledger.core.designsystem.components.RailAction
import com.paperledger.core.designsystem.components.RowAmount
import com.paperledger.core.designsystem.components.SecondaryButton
import com.paperledger.core.designsystem.components.SectionHeader
import com.paperledger.core.designsystem.components.SurfaceCard
import com.paperledger.core.designsystem.components.TextLink
import com.paperledger.core.designsystem.icons.LedgerIcon
import com.paperledger.core.designsystem.icons.LedgerIcons
import com.paperledger.core.designsystem.icons.LedgerMark
import com.paperledger.core.designsystem.icons.LedgerMarks
import com.paperledger.core.model.TxnType
import com.paperledger.core.money.Money
import com.paperledger.ui.LocalNavigator
import com.paperledger.ui.LocalSheets
import com.paperledger.ui.LocalTabBarPadding
import com.paperledger.ui.LocalTabReselect
import com.paperledger.ui.Tab
import com.paperledger.ui.ledgerViewModel
import kotlin.math.abs
import kotlinx.coroutines.flow.filter

@Composable
fun HomeScreen() {
    val viewModel = ledgerViewModel { HomeViewModel(it.store, it.clock) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val current = state ?: return
    val navigator = LocalNavigator.current
    val sheets = LocalSheets.current
    HomeContent(
        state = current,
        onAddPayment = { sheets.openAddPayment(TxnType.EXPENSE) },
        onAddIncome = { sheets.openAddPayment(TxnType.INCOME) },
        onOpenAutopay = { navigator.openTab(Tab.AUTOPAY) },
        onOpenMonth = { year, month -> navigator.openMonth(year, month) },
        onOpenReceipt = { id -> navigator.openReceipt(id) },
        onRepeat = { id -> sheets.openRepeatPayment(id) },
        onMarkPaid = { id -> sheets.openMarkPaid(id) },
    )
}

@Composable
private fun HomeContent(
    state: HomeUiState,
    onAddPayment: () -> Unit,
    onAddIncome: () -> Unit,
    onOpenAutopay: () -> Unit,
    onOpenMonth: (Int, Int) -> Unit,
    onOpenReceipt: (String) -> Unit,
    onRepeat: (String) -> Unit,
    onMarkPaid: (String) -> Unit,
) {
    val scrollState = rememberScrollState()
    val reselect = LocalTabReselect.current
    LaunchedEffect(reselect) {
        reselect.events.filter { it == Tab.HOME }.collect {
            scrollState.animateScrollTo(0)
        }
    }
    val bottomPadding = LocalTabBarPadding.current + 24.dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Ledger.Linen)
            .statusBarsPadding()
            .verticalScroll(scrollState)
            .padding(top = 6.dp),
    ) {
        BrandHeader(
            periodTag = state.periodTag,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
        )
        if (!state.hasExpenses) {
            ZeroState(
                state = state,
                onAddPayment = onAddPayment,
                onAddIncome = onAddIncome,
                onOpenAutopay = onOpenAutopay,
                onMarkPaid = onMarkPaid,
            )
        } else {
            val budget = state.budget
            Spacer(Modifier.height(15.dp))
            HeroCard(
                label = "Spent this month",
                paise = state.totalPaise,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                tag = { MonthTag(state.monthName) },
                delta = if (state.deltaPercent != null) {
                    { DeltaContent(state) }
                } else {
                    null
                },
                footer = if (budget != null) {
                    { BudgetBlock(budget) }
                } else {
                    null
                },
                actions = listOf(
                    RailAction("Add payment", LedgerIcons.Plus, onAddPayment),
                    RailAction("Add income", LedgerIcons.Income, onAddIncome),
                ),
            )
            Spacer(Modifier.height(14.dp))
            DayByDayCard(
                state = state,
                onClick = { onOpenMonth(state.year, state.month) },
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            if (state.repeats.isNotEmpty()) {
                Spacer(Modifier.height(15.dp))
                AgainRow(repeats = state.repeats, onRepeat = onRepeat)
            }
            if (state.upcoming.isNotEmpty()) {
                Spacer(Modifier.height(22.dp))
                UpcomingSection(
                    upcoming = state.upcoming,
                    onOpenAutopay = onOpenAutopay,
                    onMarkPaid = onMarkPaid,
                )
            }
            Spacer(Modifier.height(22.dp))
            TodaySection(
                state = state,
                onOpenReceipt = onOpenReceipt,
                onAddPayment = onAddPayment,
            )
        }
        Spacer(Modifier.height(bottomPadding))
    }
}

@Composable
private fun ZeroState(
    state: HomeUiState,
    onAddPayment: () -> Unit,
    onAddIncome: () -> Unit,
    onOpenAutopay: () -> Unit,
    onMarkPaid: (String) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(40.dp))
        LedgerMark(
            mark = LedgerMarks.Quiet,
            modifier = Modifier.size(126.dp, 78.dp),
        )
        Spacer(Modifier.height(18.dp))
        Text(
            text = if (state.firstRun) "A quiet start." else "A quiet month.",
            style = Type.sectionTitle.copy(
                fontSize = 28.sp,
                lineHeight = 34.sp,
                textAlign = TextAlign.Center,
            ),
            color = Ledger.Ink,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = if (state.firstRun) {
                "Add your first payment and the month begins to take shape."
            } else {
                "Once you add a payment, the month takes shape here — day by day, category by category."
            },
            style = Type.body,
            color = Ledger.Muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 280.dp),
        )
        Spacer(Modifier.height(20.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PrimaryButton(
                text = "Add payment",
                onClick = onAddPayment,
                icon = LedgerIcons.Plus,
            )
            SecondaryButton(
                text = "Add income",
                onClick = onAddIncome,
                icon = LedgerIcons.Income,
            )
        }
        if (!state.firstRun && state.upcoming.isNotEmpty()) {
            Spacer(Modifier.height(22.dp))
            UpcomingSection(
                upcoming = state.upcoming,
                onOpenAutopay = onOpenAutopay,
                onMarkPaid = onMarkPaid,
            )
        }
    }
}

@Composable
private fun MonthTag(monthName: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(5.dp)
                .clip(CircleShape)
                .background(Ledger.Clay),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = monthName,
            style = Type.meta.copy(
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = Ledger.Muted,
            maxLines = 1,
        )
    }
}

@Composable
private fun DeltaContent(state: HomeUiState) {
    val pct = state.deltaPercent ?: return
    if (pct == 0) {
        Text(
            text = "Same as ${state.previousMonthName}",
            style = Type.delta.copy(
                fontWeight = FontWeight.Normal,
                color = Ledger.Muted,
            ),
            maxLines = 1,
        )
    } else {
        DeltaLine(
            percent = abs(pct),
            favourable = state.deltaFavourable,
            sentence = if (state.deltaFavourable) {
                "less than ${state.previousMonthName}"
            } else {
                "more than ${state.previousMonthName}"
            },
        )
    }
}

@Composable
private fun BudgetBlock(budget: HomeBudget) {
    Column(Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(Radius.pill)
                .background(Ledger.Track),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(budget.fillFraction)
                    .fillMaxHeight()
                    .clip(Radius.pill)
                    .background(if (budget.over) Ledger.Clay else Ledger.Ink),
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = budget.leftLabel,
                style = Type.metaStrong,
                color = if (budget.over) Ledger.ClayInk else Ledger.Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = budget.percentLabel,
                style = Type.mono,
                color = Ledger.Muted,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun DayByDayCard(
    state: HomeUiState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SurfaceCard(
        modifier = modifier.fillMaxWidth(),
        padding = 0.dp,
        onClick = onClick,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, top = 15.dp, end = 18.dp, bottom = 13.dp),
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                itemVerticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "Day by day",
                    style = Type.cardTitle,
                    color = Ledger.Ink,
                    maxLines = 1,
                    modifier = Modifier.padding(end = 12.dp),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "The month",
                        style = Type.link,
                        color = Ledger.Ink,
                        maxLines = 1,
                    )
                    Spacer(Modifier.width(2.dp))
                    LedgerIcon(
                        icon = LedgerIcons.ChevronRight,
                        contentDescription = null,
                        size = 15.dp,
                        tint = Ledger.Ink,
                    )
                }
            }
            Spacer(Modifier.height(11.dp))
            DailyColumns(
                year = state.year,
                month = state.month,
                dailyTotals = state.dailyTotals,
                dailyCounts = state.dailyCounts,
                elapsedDays = state.elapsedDays,
                averagePaise = state.avgPerElapsedDayPaise,
                totalPaise = state.totalPaise,
                heaviestDay = null,
                heaviestPaise = 0L,
                todayDay = state.todayDay,
                compact = true,
            )
        }
    }
}

@Composable
private fun AgainRow(
    repeats: List<HomeRepeatChip>,
    onRepeat: (String) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.padding(start = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LedgerIcon(
                icon = LedgerIcons.Repeat,
                contentDescription = null,
                size = 14.dp,
                tint = Ledger.Ink,
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = "AGAIN",
                style = Type.labelSmall.copy(color = Ledger.Ink),
                maxLines = 1,
            )
        }
        Spacer(Modifier.width(10.dp))
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState())
                .padding(end = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeats.forEach { repeat ->
                Chip(
                    text = repeat.label,
                    selected = false,
                    small = true,
                    leadingIcon = LedgerIcons.Plus,
                    role = Role.Button,
                    actionLabel = "add again",
                    onClick = { onRepeat(repeat.txnId) },
                )
            }
        }
    }
}

@Composable
private fun UpcomingSection(
    upcoming: List<HomeUpcomingPlan>,
    onOpenAutopay: () -> Unit,
    onMarkPaid: (String) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
    ) {
        SectionHeader(
            title = "Upcoming",
            trailing = {
                TextLink(
                    text = "Autopay",
                    onClick = onOpenAutopay,
                    trailingChevron = true,
                )
            },
        )
        Spacer(Modifier.height(10.dp))
        ListCard {
            upcoming.forEachIndexed { index, plan ->
                if (index > 0) ListDivider()
                UpcomingPlanRow(plan = plan, onMarkPaid = onMarkPaid)
            }
        }
    }
}

@Composable
private fun UpcomingPlanRow(
    plan: HomeUpcomingPlan,
    onMarkPaid: (String) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 60.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MonogramTile(text = plan.initial)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = plan.name,
                style = Type.rowTitle,
                color = Ledger.Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(1.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = Money.formatRupees(plan.amountPaise),
                    style = Type.metaStrong,
                    color = Ledger.Ink,
                    maxLines = 1,
                )
                Text(
                    text = " · ",
                    style = Type.meta,
                    color = Ledger.Muted,
                    maxLines = 1,
                )
                Text(
                    text = plan.dueText,
                    style = Type.meta.copy(
                        fontWeight = if (plan.dueHighlight) FontWeight.Medium else FontWeight.Normal,
                    ),
                    color = if (plan.dueHighlight) Ledger.ClayInk else Ledger.Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        InlinePill(
            text = "Mark paid",
            onClick = { onMarkPaid(plan.id) },
        )
    }
}

@Composable
private fun TodaySection(
    state: HomeUiState,
    onOpenReceipt: (String) -> Unit,
    onAddPayment: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
    ) {
        SectionHeader(
            title = "Today",
            trailing = { Meta(state.todaySummaryText) },
        )
        Spacer(Modifier.height(10.dp))
        ListCard {
            if (state.todayRows.isEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Nothing today.",
                        style = Type.body,
                        color = Ledger.Muted,
                        maxLines = 1,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    TextLink(
                        text = "+ Add payment",
                        onClick = onAddPayment,
                    )
                }
            } else {
                state.todayRows.forEachIndexed { index, row ->
                    if (index > 0) ListDivider()
                    ListRow(
                        title = row.title,
                        meta = row.meta,
                        leading = { MonogramTile(text = row.initial) },
                        trailing = {
                            RowAmount(
                                paise = row.amountPaise,
                                income = row.income,
                            )
                        },
                        onClick = { onOpenReceipt(row.id) },
                    )
                }
            }
        }
    }
}

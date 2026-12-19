package com.paperledger.ui.month

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.Type
import com.paperledger.core.design.entrance
import com.paperledger.core.designsystem.charts.ChartCard
import com.paperledger.core.designsystem.charts.DailyColumns
import com.paperledger.core.designsystem.charts.DonutBreakdown
import com.paperledger.core.designsystem.charts.DonutSlice
import com.paperledger.core.designsystem.charts.PaceMeterCard
import com.paperledger.core.designsystem.charts.ProjectionCaption
import com.paperledger.core.designsystem.charts.RankedCapsuleRow
import com.paperledger.core.designsystem.charts.RankedCapsuleRows
import com.paperledger.core.designsystem.charts.SpendCalendar
import com.paperledger.core.designsystem.charts.SplitBar
import com.paperledger.core.designsystem.charts.StatStrip
import com.paperledger.core.designsystem.components.AnimatedHeroAmount
import com.paperledger.core.designsystem.components.DeltaLine
import com.paperledger.core.designsystem.components.EmptyState
import com.paperledger.core.designsystem.components.Label
import com.paperledger.core.designsystem.components.PushedBottomSpacer
import com.paperledger.core.designsystem.components.PushedTopBar
import com.paperledger.core.designsystem.components.SegmentedControl
import com.paperledger.core.designsystem.components.StepArrows
import com.paperledger.core.designsystem.components.SurfaceCard
import com.paperledger.core.designsystem.components.TextLink
import com.paperledger.core.designsystem.icons.LedgerMark
import com.paperledger.core.designsystem.icons.LedgerMarks
import com.paperledger.core.model.TxnType
import com.paperledger.core.money.Money
import com.paperledger.ui.ActivityFocus
import com.paperledger.ui.LocalNavigator
import com.paperledger.ui.LocalSheets
import com.paperledger.ui.ledgerViewModel
import java.time.LocalDate

@Composable
fun MonthScreen(year: Int, month: Int) {
    val viewModel = ledgerViewModel { MonthViewModel(it.store, it.clock, year, month) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val current = state ?: return
    val navigator = LocalNavigator.current
    val sheets = LocalSheets.current
    MonthContent(
        state = current,
        onBack = { navigator.back() },
        onPreviousMonth = { navigator.openMonth(current.prevYear, current.prevMonth, replace = true) },
        onNextMonth = { navigator.openMonth(current.nextYear, current.nextMonth, replace = true) },
        onOpenYear = { navigator.openYear(current.year) },
        onAddPayment = { sheets.openAddPayment(TxnType.EXPENSE) },
        onOpenDay = { day ->
            navigator.openActivity(
                ActivityFocus(dayEpoch = LocalDate.of(current.year, current.month, day).toEpochDay()),
            )
        },
        onOpenCategory = { categoryId ->
            navigator.openActivity(
                ActivityFocus(
                    categoryId = categoryId,
                    monthIndex = current.year * 12 + current.month - 1,
                ),
            )
        },
        onOpenCategoryBudget = { categoryId -> sheets.openBudget(categoryId) },
        onEditMonthlyBudget = { sheets.openBudget(null) },
    )
}

@Composable
private fun MonthContent(
    state: MonthUiState,
    onBack: () -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onOpenYear: () -> Unit,
    onAddPayment: () -> Unit,
    onOpenDay: (Int) -> Unit,
    onOpenCategory: (String) -> Unit,
    onOpenCategoryBudget: (String) -> Unit,
    onEditMonthlyBudget: () -> Unit,
) {
    val periodKey = state.year * 12 + state.month
    var calendarMode by rememberSaveable(state.year, state.month) { mutableStateOf(false) }
    var selectedDayRaw by rememberSaveable(state.year, state.month) { mutableStateOf(0) }
    val selectedDay = selectedDayRaw.takeIf { it > 0 }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Ledger.Linen),
    ) {
        PushedTopBar(
            title = state.monthName,
            onBack = onBack,
            trailing = {
                StepArrows(
                    onPrevious = onPreviousMonth,
                    onNext = onNextMonth,
                    previousEnabled = true,
                    nextEnabled = state.canGoNext,
                    previousLabel = "Previous month",
                    nextLabel = "Next month",
                )
            },
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            MonthHero(
                state = state,
                modifier = Modifier
                    .padding(top = 14.dp)
                    .entrance(offsetY = 6.dp),
            )
            if (!state.hasExpenses) {
                Spacer(Modifier.height(12.dp))
                EmptyState(
                    title = state.zeroTitle,
                    body = state.zeroBody,
                    mark = {
                        LedgerMark(
                            mark = LedgerMarks.Quiet,
                            modifier = Modifier.size(126.dp, 78.dp),
                        )
                    },
                    actionLabel = if (state.showAddAction) "+ Add a payment" else null,
                    onAction = if (state.showAddAction) onAddPayment else null,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    TextLink(
                        text = "View the whole year",
                        onClick = onOpenYear,
                        trailingChevron = true,
                    )
                }
            } else {
                if (state.monthlyBudgetPaise > 0L) {
                    PaceMeterCard(
                        spentPaise = state.totalPaise,
                        budgetPaise = state.monthlyBudgetPaise,
                        projectedTotalPaise = state.projectedTotalPaise,
                        elapsedDays = state.elapsedDays,
                        dayCount = state.dayCount,
                        year = state.year,
                        month = state.month,
                        isCurrentMonth = state.isCurrentMonth,
                        periodKey = periodKey,
                        onEditBudget = onEditMonthlyBudget,
                        modifier = Modifier.padding(top = 15.dp),
                    )
                } else if (state.isCurrentMonth && state.projectedTotalPaise > 0L) {
                    ProjectionCaption(
                        projectedTotalPaise = state.projectedTotalPaise,
                        budgetPaise = 0L,
                        year = state.year,
                        month = state.month,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
                ChartCardFrame(
                    title = "Day by day",
                    modifier = Modifier.padding(top = 12.dp),
                    onHeaderTap = { selectedDayRaw = 0 },
                    trailing = {
                        val segmentWidth = if (LocalDensity.current.fontScale >= 1.5f) Modifier.fillMaxWidth() else Modifier.width(158.dp)
                        Box(segmentWidth) {
                            SegmentedControl(
                                options = listOf("Columns", "Calendar"),
                                selectedIndex = if (calendarMode) 1 else 0,
                                onSelect = { index ->
                                    val showCalendar = index == 1
                                    if (showCalendar != calendarMode) {
                                        calendarMode = showCalendar
                                        selectedDayRaw = 0
                                    }
                                },
                                small = true,
                                modifier = segmentWidth,
                            )
                        }
                    },
                ) {
                    Crossfade(
                        targetState = calendarMode,
                        animationSpec = tween(180),
                        label = "dayByDayView",
                    ) { showCalendar ->
                        if (showCalendar) {
                            SpendCalendar(
                                year = state.year,
                                month = state.month,
                                dailyTotals = state.dailyTotals,
                                dailyCounts = state.dailyCounts,
                                elapsedDays = state.elapsedDays,
                                averagePaise = state.averageDayPaise,
                                totalPaise = state.totalPaise,
                                heaviestDay = state.heaviestDay,
                                heaviestPaise = state.heaviestDayPaise,
                                todayDay = state.todayDay,
                                selectedDay = selectedDay,
                                onSelectDay = { selectedDayRaw = it },
                                onOpenDay = onOpenDay,
                                onClear = { selectedDayRaw = 0 },
                                periodKey = periodKey,
                            )
                        } else {
                            DailyColumns(
                                year = state.year,
                                month = state.month,
                                dailyTotals = state.dailyTotals,
                                dailyCounts = state.dailyCounts,
                                elapsedDays = state.elapsedDays,
                                averagePaise = state.averageDayPaise,
                                totalPaise = state.totalPaise,
                                heaviestDay = state.heaviestDay,
                                heaviestPaise = state.heaviestDayPaise,
                                todayDay = state.todayDay,
                                compact = false,
                                selectedDay = selectedDay,
                                onSelectDay = { selectedDayRaw = it },
                                onOpenDay = onOpenDay,
                                onClear = { selectedDayRaw = 0 },
                                periodKey = periodKey,
                            )
                        }
                    }
                }
                ChartCard(
                    title = "Where it went",
                    modifier = Modifier.padding(top = 12.dp),
                    trailing = {
                        Text(
                            text = state.shareCountText,
                            style = Type.meta,
                            color = Ledger.Muted,
                            maxLines = 1,
                        )
                    },
                ) {
                    DonutBreakdown(
                        slices = state.shares.map { share ->
                            DonutSlice(
                                label = share.label,
                                paise = share.paise,
                                count = share.count,
                                percent = share.percent,
                                budgetPaise = share.budgetPaise,
                            )
                        },
                        year = state.year,
                        month = state.month,
                        periodKey = periodKey,
                        onOpenCategory = { index ->
                            state.shares.getOrNull(index)?.categoryId?.let(onOpenCategory)
                        },
                        onEditBudget = { index ->
                            state.shares.getOrNull(index)?.categoryId?.let(onOpenCategoryBudget)
                        },
                    )
                }
                StatStrip(
                    dailyAveragePaise = state.averageDayPaise,
                    noSpendDays = state.noSpendDays,
                    elapsedDays = state.elapsedDays,
                    heaviestDay = state.heaviestDay,
                    heaviestPaise = state.heaviestDayPaise.takeIf { it > 0L },
                    month = state.month,
                    modifier = Modifier.padding(top = 12.dp),
                )
                if (state.hasCommitted) {
                    ChartCard(
                        title = "Committed & everyday",
                        modifier = Modifier.padding(top = 12.dp),
                        trailing = {
                            Text(
                                text = "${state.committedPercent}% committed",
                                style = Type.meta,
                                color = Ledger.Muted,
                                maxLines = 1,
                            )
                        },
                    ) {
                        SplitBar(
                            committedPaise = state.committedPaise,
                            everydayPaise = state.everydayPaise,
                            committedPercent = state.committedPercent,
                            committedCount = state.committedCount,
                            everydayCount = state.everydayCount,
                            periodKey = periodKey,
                        )
                    }
                }
                if (state.merchants.isNotEmpty()) {
                    val merchantCount = state.merchants.size
                    ChartCard(
                        title = "Who you paid",
                        modifier = Modifier.padding(top = 12.dp),
                        trailing = {
                            Text(
                                text = if (merchantCount == 4) {
                                    "Top 4"
                                } else {
                                    "$merchantCount ${if (merchantCount == 1) "merchant" else "merchants"}"
                                },
                                style = Type.meta,
                                color = Ledger.Muted,
                                maxLines = 1,
                            )
                        },
                    ) {
                        RankedCapsuleRows(
                            rows = state.merchants.map { merchant ->
                                RankedCapsuleRow(
                                    name = merchant.name,
                                    paise = merchant.paise,
                                    count = merchant.count,
                                )
                            },
                            periodKey = periodKey,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    TextLink(
                        text = "View the whole year",
                        onClick = onOpenYear,
                        trailingChevron = true,
                    )
                }
            }
            PushedBottomSpacer()
        }
    }
}

@Composable
private fun MonthHero(
    state: MonthUiState,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Label(text = state.label)
        Spacer(Modifier.height(7.dp))
        AnimatedHeroAmount(
            paise = state.totalPaise,
            style = Type.heroAmount,
            color = if (state.hasExpenses) Ledger.Ink else Ledger.Muted,
        )
        val pct = state.deltaPercent
        if (state.hasExpenses && pct != null) {
            Spacer(Modifier.height(8.dp))
            if (pct == 0) {
                Text(
                    text = "Same as ${state.prevMonthName}",
                    style = Type.delta.copy(fontWeight = FontWeight.Normal),
                    color = Ledger.Muted,
                )
            } else {
                DeltaLine(
                    percent = pct,
                    favourable = pct < 0,
                    sentence = if (pct < 0) {
                        "less than ${state.prevMonthName}"
                    } else {
                        "more than ${state.prevMonthName}"
                    },
                )
            }
        }
        if (state.receivedPaise > 0L) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "Received ",
                    style = Type.meta.copy(fontSize = 13.sp, lineHeight = 19.sp),
                    color = Ledger.Muted,
                    modifier = Modifier.alignByBaseline(),
                )
                Text(
                    text = Money.formatRupees(state.receivedPaise),
                    style = Type.metaStrong.copy(fontSize = 16.sp, lineHeight = 20.sp),
                    color = Ledger.Ink,
                    modifier = Modifier.alignByBaseline(),
                )
                Text(
                    text = " this month",
                    style = Type.meta.copy(fontSize = 13.5.sp, lineHeight = 19.sp),
                    color = Ledger.Muted,
                    modifier = Modifier.alignByBaseline(),
                )
            }
        }
    }
}

@Composable
private fun ChartCardFrame(
    title: String,
    modifier: Modifier = Modifier,
    onHeaderTap: (() -> Unit)? = null,
    trailing: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val stacked = LocalDensity.current.fontScale >= 1.5f
    SurfaceCard(
        modifier = modifier.fillMaxWidth(),
        padding = 0.dp,
    ) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 18.dp, top = 15.dp),
            maxItemsInEachRow = if (stacked) 1 else 3,
            itemVerticalAlignment = Alignment.CenterVertically,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 30.dp)
                    .then(
                        if (onHeaderTap != null) {
                            Modifier.pointerInput(onHeaderTap) {
                                detectTapGestures { onHeaderTap() }
                            }
                        } else {
                            Modifier
                        },
                    ),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = title,
                    style = Type.cardTitle,
                    color = Ledger.Ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!stacked) {
                Spacer(Modifier.width(10.dp))
            }
            trailing()
        }
        Spacer(Modifier.height(14.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 18.dp, bottom = 13.dp),
            content = content,
        )
    }
}

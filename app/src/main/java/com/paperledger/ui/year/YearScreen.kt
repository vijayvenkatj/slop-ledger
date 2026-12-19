package com.paperledger.ui.year

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.Type
import com.paperledger.core.design.entrance
import com.paperledger.core.designsystem.charts.ChartCard
import com.paperledger.core.designsystem.charts.MoneyInOutCard
import com.paperledger.core.designsystem.charts.MonthColumns
import com.paperledger.core.designsystem.charts.RankedCapsuleRow
import com.paperledger.core.designsystem.charts.RankedCapsuleRows
import com.paperledger.core.designsystem.charts.RibbonSlice
import com.paperledger.core.designsystem.charts.ShareRibbon
import com.paperledger.core.designsystem.charts.SplitBar
import com.paperledger.core.designsystem.charts.StatGrid
import com.paperledger.core.designsystem.charts.StatGridCell
import com.paperledger.core.designsystem.components.AnimatedHeroAmount
import com.paperledger.core.designsystem.components.DeltaLine
import com.paperledger.core.designsystem.components.EmptyState
import com.paperledger.core.designsystem.components.Label
import com.paperledger.core.designsystem.components.PushedBottomSpacer
import com.paperledger.core.designsystem.components.PushedTopBar
import com.paperledger.core.designsystem.components.StepArrows
import com.paperledger.core.designsystem.components.SurfaceCard
import com.paperledger.core.designsystem.icons.LedgerMark
import com.paperledger.core.designsystem.icons.LedgerMarks
import com.paperledger.core.money.Money
import com.paperledger.ui.LocalNavigator
import com.paperledger.ui.ledgerViewModel

@Composable
fun YearScreen(year: Int) {
    val viewModel = ledgerViewModel { YearViewModel(it.store, it.clock, year) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val current = state ?: return
    val navigator = LocalNavigator.current
    YearContent(
        state = current,
        onBack = { navigator.back() },
        onPreviousYear = { navigator.openYear(current.prevYear, replace = true) },
        onNextYear = { navigator.openYear(current.nextYear, replace = true) },
        onOpenMonth = { month -> navigator.openMonth(current.year, month) },
    )
}

@Composable
private fun YearContent(
    state: YearUiState,
    onBack: () -> Unit,
    onPreviousYear: () -> Unit,
    onNextYear: () -> Unit,
    onOpenMonth: (Int) -> Unit,
) {
    val periodKey = state.year
    var selectedMonthRaw by rememberSaveable(state.year) { mutableStateOf(0) }
    val selectedMonth = selectedMonthRaw.takeIf { it > 0 }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Ledger.Linen),
    ) {
        PushedTopBar(
            title = state.year.toString(),
            onBack = onBack,
            trailing = {
                StepArrows(
                    onPrevious = onPreviousYear,
                    onNext = onNextYear,
                    previousEnabled = true,
                    nextEnabled = state.canGoNext,
                    previousLabel = "Previous year",
                    nextLabel = "Next year",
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
            YearHero(
                state = state,
                modifier = Modifier
                    .padding(top = 14.dp)
                    .entrance(offsetY = 6.dp),
            )
            if (!state.hasExpenses) {
                Spacer(Modifier.height(30.dp))
                EmptyState(
                    title = state.zeroTitle,
                    body = state.zeroBody,
                    mark = {
                        LedgerMark(
                            mark = LedgerMarks.Quiet,
                            modifier = Modifier.size(126.dp, 78.dp),
                        )
                    },
                )
            } else {
                ChartCardFrame(
                    title = "Month by month",
                    modifier = Modifier.padding(top = 15.dp),
                    onHeaderTap = { selectedMonthRaw = 0 },
                    trailing = {
                        Text(
                            text = "avg ${Money.formatRupees(state.averageMonthPaise)}",
                            style = Type.mono,
                            color = Ledger.Muted,
                            maxLines = 1,
                        )
                    },
                ) {
                    MonthColumns(
                        year = state.year,
                        monthTotals = state.monthTotals,
                        monthCounts = state.monthCounts,
                        elapsedMonths = state.elapsedMonths,
                        averagePaise = state.averageMonthPaise,
                        totalPaise = state.totalPaise,
                        heaviestMonth = state.heaviestMonth,
                        heaviestMonthPaise = state.heaviestMonthPaise,
                        currentMonth = state.currentMonth,
                        selectedMonth = selectedMonth,
                        onSelectMonth = { selectedMonthRaw = it },
                        onOpenMonth = onOpenMonth,
                        onClear = { selectedMonthRaw = 0 },
                        periodKey = periodKey,
                    )
                }
                if (state.hasIncome) {
                    MoneyInOutCard(
                        incomePaise = state.incomePaise,
                        spentPaise = state.totalPaise,
                        keptPaise = state.keptPaise,
                        savingsTargetPaise = state.savingsTargetPaise,
                        periodKey = periodKey,
                        modifier = Modifier.padding(top = 12.dp),
                    )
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
                    ShareRibbon(
                        slices = state.shares.map { share ->
                            RibbonSlice(
                                label = share.label,
                                paise = share.paise,
                                percent = share.percent,
                            )
                        },
                        year = state.year,
                        periodKey = periodKey,
                    )
                }
                StatGrid(
                    cells = state.stats.map { cell ->
                        StatGridCell(
                            label = cell.label,
                            value = cell.value,
                            detail = cell.detail,
                        )
                    },
                    modifier = Modifier.padding(top = 18.dp),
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
            }
            PushedBottomSpacer()
        }
    }
}

@Composable
private fun YearHero(
    state: YearUiState,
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
                    text = "Same as ${state.prevYear}",
                    style = Type.delta.copy(fontWeight = FontWeight.Normal),
                    color = Ledger.Muted,
                )
            } else {
                DeltaLine(
                    percent = pct,
                    favourable = pct < 0,
                    sentence = if (pct < 0) {
                        "less than ${state.prevYear}"
                    } else {
                        "more than ${state.prevYear}"
                    },
                )
            }
        }
        val caption = state.budgetCaption
        if (caption != null) {
            Spacer(Modifier.height(7.dp))
            Text(
                text = caption,
                style = Type.meta,
                color = Ledger.Muted,
            )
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
    SurfaceCard(
        modifier = modifier.fillMaxWidth(),
        padding = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 18.dp, top = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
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
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(10.dp))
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

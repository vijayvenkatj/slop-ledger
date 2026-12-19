package com.paperledger.ui.autopay

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.Type
import com.paperledger.core.design.tap
import com.paperledger.core.designsystem.components.AnimatedHeroAmount
import com.paperledger.core.designsystem.components.Badge
import com.paperledger.core.designsystem.components.BadgeTone
import com.paperledger.core.designsystem.components.EmptyState
import com.paperledger.core.designsystem.components.IconCircleButton
import com.paperledger.core.designsystem.components.InlinePill
import com.paperledger.core.designsystem.components.Label
import com.paperledger.core.designsystem.components.ListCard
import com.paperledger.core.designsystem.components.ListDivider
import com.paperledger.core.designsystem.components.Meta
import com.paperledger.core.designsystem.components.MonogramTile
import com.paperledger.core.designsystem.components.PageHeader
import com.paperledger.core.designsystem.components.PillTone
import com.paperledger.core.designsystem.components.RowAmount
import com.paperledger.core.designsystem.components.SectionHeader
import com.paperledger.core.designsystem.components.SurfaceCard
import com.paperledger.core.designsystem.components.TextLink
import com.paperledger.core.designsystem.icons.LedgerIcon
import com.paperledger.core.designsystem.icons.LedgerIcons
import com.paperledger.core.designsystem.icons.LedgerMark
import com.paperledger.core.designsystem.icons.LedgerMarks
import com.paperledger.core.model.TxnType
import com.paperledger.ui.LocalSheets
import com.paperledger.ui.LocalTabBarPadding
import com.paperledger.ui.LocalTabReselect
import com.paperledger.ui.Tab
import com.paperledger.ui.ledgerViewModel
import kotlinx.coroutines.flow.filter

@Composable
fun AutopayScreen() {
    val viewModel = ledgerViewModel { AutopayViewModel(it.store, it.clock, it.actions) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val current = state ?: return
    AutopayContent(
        state = current,
        onResume = viewModel::resumeAutopay,
    )
}

@Composable
private fun AutopayContent(
    state: AutopayUiState,
    onResume: (String) -> Unit,
) {
    val scrollState = rememberScrollState()
    val reselect = LocalTabReselect.current
    LaunchedEffect(reselect) {
        reselect.events.filter { it == Tab.AUTOPAY }.collect { scrollState.animateScrollTo(0) }
    }
    val sheets = LocalSheets.current
    val bottomPadding = LocalTabBarPadding.current + 24.dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Ledger.Linen)
            .verticalScroll(scrollState),
    ) {
        PageHeader(
            title = "Autopay",
            trailing = {
                IconCircleButton(
                    icon = LedgerIcons.Plus,
                    contentDescription = "Add an autopay",
                    onClick = { sheets.openAddAutopay(TxnType.EXPENSE) },
                    size = 40.dp,
                    filled = true,
                )
            },
        )
        if (state.isEmpty) {
            Spacer(Modifier.height(36.dp))
            EmptyState(
                title = "Nothing on autopilot.",
                body = "Add a bill, a subscription or a salary and it will show up here when it's due.",
                mark = {
                    LedgerMark(
                        mark = LedgerMarks.Quiet,
                        modifier = Modifier.size(126.dp, 78.dp),
                    )
                },
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            ) {
                Spacer(Modifier.height(15.dp))
                AutopayOverviewCard(state)
                if (state.activeExpense.isNotEmpty()) {
                    Spacer(Modifier.height(20.dp))
                    SectionHeader(
                        title = "Active",
                        trailing = {
                            Meta(planCountLabel(state.activeExpense.size))
                        },
                    )
                    Spacer(Modifier.height(10.dp))
                    ListCard {
                        state.activeExpense.forEachIndexed { index, row ->
                            if (index > 0) ListDivider()
                            ActivePlanRow(
                                row = row,
                                onOpen = { sheets.openEditAutopay(row.id) },
                                onAction = { sheets.openMarkPaid(row.id) },
                            )
                        }
                    }
                }
                if (state.activeIncome.isNotEmpty()) {
                    Spacer(Modifier.height(20.dp))
                    SectionHeader(
                        title = "Income",
                        trailing = {
                            Meta(planCountLabel(state.activeIncome.size))
                        },
                    )
                    Spacer(Modifier.height(10.dp))
                    ListCard {
                        state.activeIncome.forEachIndexed { index, row ->
                            if (index > 0) ListDivider()
                            ActivePlanRow(
                                row = row,
                                onOpen = { sheets.openEditAutopay(row.id) },
                                onAction = { sheets.openMarkPaid(row.id) },
                            )
                        }
                    }
                }
                if (state.paused.isNotEmpty()) {
                    Spacer(Modifier.height(20.dp))
                    SectionHeader(
                        title = "Paused",
                        trailing = {
                            Meta(planCountLabel(state.paused.size))
                        },
                    )
                    Spacer(Modifier.height(10.dp))
                    ListCard {
                        state.paused.forEachIndexed { index, row ->
                            if (index > 0) ListDivider()
                            PausedPlanRow(
                                row = row,
                                onOpen = { sheets.openEditAutopay(row.id) },
                                onResume = { onResume(row.id) },
                            )
                        }
                    }
                }
                if (state.done.isNotEmpty()) {
                    Spacer(Modifier.height(20.dp))
                    SectionHeader(
                        title = "Done",
                        trailing = {
                            Meta(completedCountLabel(state.done.size))
                        },
                    )
                    Spacer(Modifier.height(10.dp))
                    ListCard {
                        state.done.forEachIndexed { index, row ->
                            if (index > 0) ListDivider()
                            DonePlanRow(
                                row = row,
                                onOpen = { sheets.openEditAutopay(row.id) },
                            )
                        }
                    }
                }
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(if (state.isEmpty) 18.dp else 17.dp))
            AddLinksRow(
                onAddAutopay = { sheets.openAddAutopay(TxnType.EXPENSE) },
                onAddIncome = { sheets.openAddAutopay(TxnType.INCOME) },
            )
            if (!state.isEmpty) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (state.remindersEnabled) {
                        "A gentle reminder arrives the day before each renewal."
                    } else {
                        "Reminders are off. Your plans still track renewals here — turn them on in Settings."
                    },
                    style = Type.caption,
                    color = Ledger.Muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        Spacer(Modifier.height(bottomPadding))
    }
}

@Composable
private fun AutopayOverviewCard(state: AutopayUiState) {
    SurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        padding = 18.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Label(text = "A month on average", modifier = Modifier.weight(1f))
            val badge = state.nextBadge
            if (badge != null) {
                Spacer(Modifier.width(10.dp))
                Badge(
                    text = badge,
                    tone = BadgeTone.Attention,
                    large = true,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        AnimatedHeroAmount(
            paise = state.totalMonthlyPaise,
            style = Type.overviewAmount,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = state.overviewMeta,
            style = Type.meta,
            color = Ledger.Muted,
        )
    }
}

@Composable
private fun ActivePlanRow(
    row: AutopayPlanRow,
    onOpen: () -> Unit,
    onAction: () -> Unit,
) {
    val haptics = LocalHaptics.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .tap(role = Role.Button) {
                haptics.select()
                onOpen()
            }
            .padding(horizontal = 14.dp, vertical = if (row.showActionPill) 11.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MonogramTile(text = row.initial, size = 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = row.name,
                style = Type.rowTitle,
                color = Ledger.Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(1.dp))
            PlanMetaLine(
                prefix = row.metaPrefix,
                phrase = row.metaPhrase,
                highlight = row.metaHighlight,
            )
        }
        Spacer(Modifier.width(12.dp))
        if (row.showActionPill) {
            Column(horizontalAlignment = Alignment.End) {
                RowAmount(paise = row.amountPaise)
                Spacer(Modifier.height(5.dp))
                InlinePill(
                    text = row.pillLabel,
                    onClick = onAction,
                    small = true,
                )
            }
        } else {
            RowAmount(paise = row.amountPaise)
        }
    }
}

@Composable
private fun PausedPlanRow(
    row: AutopayPausedRow,
    onOpen: () -> Unit,
    onResume: () -> Unit,
) {
    val haptics = LocalHaptics.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 60.dp)
            .tap(role = Role.Button) {
                haptics.select()
                onOpen()
            }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MonogramTile(text = row.initial, size = 40.dp, muted = true)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = row.name,
                style = Type.rowTitle,
                color = Ledger.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(1.dp))
            PlanMetaLine(
                prefix = row.metaPrefix,
                phrase = row.metaPhrase,
                highlight = false,
            )
        }
        Spacer(Modifier.width(12.dp))
        InlinePill(
            text = "Resume",
            onClick = onResume,
            tone = PillTone.Outline,
            small = true,
        )
    }
}

@Composable
private fun DonePlanRow(
    row: AutopayDoneRow,
    onOpen: () -> Unit,
) {
    val haptics = LocalHaptics.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 60.dp)
            .tap(role = Role.Button) {
                haptics.select()
                onOpen()
            }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MonogramTile(text = row.initial, size = 40.dp, muted = true)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = row.name,
                style = Type.rowTitle,
                color = Ledger.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = row.meta,
                style = Type.meta,
                color = Ledger.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(12.dp))
        LedgerIcon(
            icon = LedgerIcons.ChevronRight,
            contentDescription = null,
            size = 17.dp,
            tint = Ledger.Muted,
        )
    }
}

@Composable
private fun PlanMetaLine(
    prefix: String?,
    phrase: String,
    highlight: Boolean,
) {
    val text = remember(prefix, phrase, highlight) {
        buildAnnotatedString {
            if (prefix != null) {
                append(prefix)
                append(" · ")
            }
            if (highlight) {
                pushStyle(SpanStyle(color = Ledger.ClayInk, fontWeight = FontWeight.Medium))
                append(phrase)
                pop()
            } else {
                append(phrase)
            }
        }
    }
    Text(
        text = text,
        style = Type.meta,
        color = Ledger.Muted,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun AddLinksRow(
    onAddAutopay: () -> Unit,
    onAddIncome: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextLink(text = "+ Add an autopay", onClick = onAddAutopay)
        Spacer(Modifier.width(20.dp))
        TextLink(text = "+ Add income", onClick = onAddIncome)
    }
}

private fun planCountLabel(count: Int): String = "$count ${if (count == 1) "plan" else "plans"}"

private fun completedCountLabel(count: Int): String =
    "$count completed ${if (count == 1) "plan" else "plans"}"

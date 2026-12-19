package com.paperledger.ui.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.Radius
import com.paperledger.core.design.Type
import com.paperledger.core.designsystem.components.AmountText
import com.paperledger.core.designsystem.components.EmptyState
import com.paperledger.core.designsystem.components.Label
import com.paperledger.core.designsystem.components.LedgerSheet
import com.paperledger.core.designsystem.components.ListCard
import com.paperledger.core.designsystem.components.ListRow
import com.paperledger.core.designsystem.components.MonogramTile
import com.paperledger.core.designsystem.components.PushedBottomSpacer
import com.paperledger.core.designsystem.components.PushedTopBar
import com.paperledger.core.designsystem.components.SectionHeader
import com.paperledger.core.designsystem.components.SurfaceCard
import com.paperledger.core.designsystem.components.TextLink
import com.paperledger.core.designsystem.icons.LedgerMark
import com.paperledger.core.designsystem.icons.LedgerMarks
import com.paperledger.core.money.Money
import com.paperledger.ui.LocalNavigator
import com.paperledger.ui.LocalSheets
import com.paperledger.ui.ledgerViewModel

@Composable
fun BudgetsScreen() {
    val viewModel = ledgerViewModel { BudgetsViewModel(it.store, it.clock) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val current = state ?: return
    BudgetsContent(current)
}

@Composable
private fun BudgetsContent(state: BudgetsUiState) {
    val navigator = LocalNavigator.current
    val sheets = LocalSheets.current
    var showCategoryPicker by remember { mutableStateOf(false) }

    if (showCategoryPicker) {
        CategoryBudgetPicker(
            state = state,
            onDismiss = { showCategoryPicker = false },
            onPick = { id ->
                showCategoryPicker = false
                sheets.openBudget(id)
            },
        )
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Ledger.Linen),
    ) {
        PushedTopBar(
            title = "Budgets",
            onBack = navigator::back,
        )
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            if (!state.hasAnyBudget) {
                EmptyState(
                    title = "No budgets yet.",
                    body = "Set a monthly ceiling and The Month will show how the pace is going.",
                    mark = {
                        LedgerMark(
                            mark = LedgerMarks.Quiet,
                            modifier = Modifier.size(width = 126.dp, height = 78.dp),
                        )
                    },
                    actionLabel = "Set a monthly budget",
                    onAction = { sheets.openBudget(null) },
                    modifier = Modifier.padding(top = 38.dp),
                )
            } else {
                Spacer(Modifier.height(14.dp))
                OverallBudgetCard(
                    state = state,
                    onOpen = { sheets.openBudget(null) },
                )
                SectionHeader(
                    title = "By label",
                    trailing = {
                        Text(
                            text = if (state.setCount == 0) "None set" else "${state.setCount} of ${state.categories.size} set",
                            style = Type.meta,
                            color = Ledger.Muted,
                        )
                    },
                    modifier = Modifier.padding(top = 22.dp, bottom = 10.dp),
                )
                state.categories.forEachIndexed { index, item ->
                    BudgetCategoryCard(
                        item = item,
                        onClick = { sheets.openBudget(item.id) },
                    )
                    if (index != state.categories.lastIndex) Spacer(Modifier.height(8.dp))
                }
                Spacer(Modifier.height(10.dp))
                TextLink(
                    text = "+ Add a category budget",
                    onClick = { showCategoryPicker = true },
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
            Text(
                text = "Budgets are per calendar month and count expenses only — income plans never eat into them. Tap any row to change or remove its ceiling.",
                style = Type.meta,
                color = Ledger.Muted,
                modifier = Modifier.padding(top = 14.dp, bottom = 8.dp),
            )
            PushedBottomSpacer()
        }
    }
}

@Composable
private fun OverallBudgetCard(
    state: BudgetsUiState,
    onOpen: () -> Unit,
) {
    SurfaceCard(onClick = onOpen) {
        if (state.monthlyBudgetPaise > 0L) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
            ) {
                Label(text = "Monthly budget")
                Spacer(Modifier.width(10.dp))
                AmountText(
                    text = Money.formatRupees(state.monthlyBudgetPaise),
                    style = Type.amountDisplay,
                )
            }
            Spacer(Modifier.height(12.dp))
            BudgetMeterBar(
                fraction = state.overallFraction,
                over = state.overallOver,
            )
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
            ) {
                Text(
                    text = state.overallLeftText,
                    style = Type.metaStrong,
                    color = if (state.overallOver) Ledger.ClayInk else Ledger.Ink,
                )
                Text(
                    text = state.overallPercentText,
                    style = Type.mono.copy(color = if (state.overallOver) Ledger.ClayInk else Ledger.Muted),
                )
            }
        } else {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Label(text = "Monthly budget", modifier = Modifier.weight(1f))
                Text(
                    text = "Not set",
                    style = Type.metaStrong,
                    color = Ledger.Muted,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Tap to set a monthly ceiling.",
                style = Type.meta,
                color = Ledger.Muted,
            )
        }
    }
}

@Composable
private fun BudgetCategoryCard(
    item: BudgetCategoryItem,
    onClick: () -> Unit,
) {
    SurfaceCard(
        onClick = onClick,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MonogramTile(text = item.name, size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = Type.bodyStrong,
                    color = Ledger.Ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    text = item.meta,
                    style = Type.meta,
                    color = Ledger.Muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            SettingChevron()
        }
        if (item.hasBudget) {
            Spacer(Modifier.height(12.dp))
            BudgetMeterBar(
                fraction = item.fraction,
                over = item.over,
            )
            Spacer(Modifier.height(7.dp))
            Text(
                text = item.leftText.orEmpty(),
                style = Type.metaStrong,
                color = if (item.over) Ledger.ClayInk else Ledger.Ink,
            )
        }
    }
}

@Composable
private fun BudgetMeterBar(
    fraction: Float,
    over: Boolean,
    modifier: Modifier = Modifier,
) {
    val growth = remember { Animatable(0f) }
    LaunchedEffect(fraction) {
        growth.animateTo(1f, tween(560, easing = FastOutSlowInEasing))
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(Radius.pill)
            .background(Ledger.Track),
    ) {
        if (fraction > 0f) {
            Box(
                Modifier
                    .fillMaxWidth(fraction)
                    .height(10.dp)
                    .graphicsLayer {
                        scaleX = growth.value
                        transformOrigin = TransformOrigin(0f, 0.5f)
                    }
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (over) Ledger.Clay else Ledger.Ink),
            )
        }
    }
}

@Composable
private fun CategoryBudgetPicker(
    state: BudgetsUiState,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) {
    LedgerSheet(
        title = "Add a category budget",
        onDismissRequest = onDismiss,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            if (state.categories.isEmpty()) {
                Text(
                    text = "No expense labels yet.",
                    style = Type.meta,
                    color = Ledger.Muted,
                    modifier = Modifier.padding(bottom = 18.dp),
                )
            } else {
                ListCard(
                    modifier = Modifier.padding(bottom = 18.dp),
                ) {
                    state.categories.forEachIndexed { index, item ->
                        ListRow(
                            title = item.name,
                            meta = if (item.hasBudget) "${Money.formatRupees(item.budgetPaise)} a month" else "No budget set",
                            trailing = { SettingChevron() },
                            onClick = { onPick(item.id) },
                        )
                        if (index != state.categories.lastIndex) SettingsRowDivider()
                    }
                }
            }
        }
    }
}

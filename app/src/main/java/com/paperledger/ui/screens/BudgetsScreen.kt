package com.paperledger.ui.screens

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperledger.core.data.LedgerSettings
import com.paperledger.core.date.Dates
import com.paperledger.core.design.Hairline
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.SectionHeader
import com.paperledger.core.design.Type
import com.paperledger.core.design.tap
import com.paperledger.core.domain.MonthMath
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.model.TxnType
import com.paperledger.core.money.Money
import com.paperledger.ui.PushedTopRow
import com.paperledger.ui.sheets.categoriesOfType
import java.time.YearMonth
import com.paperledger.core.design.LocalToday

/**
 * The quiet budget line: what is left (or how far over) and a 2dp hairline that fills as the
 * month is spent. Shared by The Month, Home and the Budgets screen so the wording never drifts.
 */
@Composable
fun BudgetMeter(
    spentPaise: Long,
    budgetPaise: Long,
    modifier: Modifier = Modifier,
) {
    if (budgetPaise <= 0L) return
    val over = spentPaise > budgetPaise
    val left = budgetPaise - spentPaise
    val text = when {
        spentPaise == 0L -> "${Money.formatRupees(budgetPaise)} budget for the month"
        left >= 0L -> "${Money.formatRupees(left)} left of ${Money.formatRupees(budgetPaise)}"
        else -> "${Money.formatRupees(-left)} over the ${Money.formatRupees(budgetPaise)} budget"
    }
    val fraction = (spentPaise.toFloat() / budgetPaise.toFloat()).coerceIn(0f, 1f)
    // The fill sweeps out once on appearance (draw-phase only, no recomposition).
    val growth = remember { Animatable(0f) }
    LaunchedEffect(fraction) {
        growth.animateTo(1f, tween(560, easing = FastOutSlowInEasing))
    }
    Column(modifier.fillMaxWidth()) {
        Text(
            text = text,
            style = Type.caption.copy(fontSize = 13.5.sp, lineHeight = 19.sp),
            color = if (over) Ledger.Accent else Ledger.Muted,
        )
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(2.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Ledger.Track),
        ) {
            if (fraction > 0f) {
                Box(
                    Modifier
                        .fillMaxWidth(fraction)
                        .height(2.dp)
                        .graphicsLayer {
                            scaleX = growth.value
                            transformOrigin = TransformOrigin(0f, 0.5f)
                        }
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (over) Ledger.Accent else Ledger.Ink.copy(alpha = 0.78f)),
                )
            }
        }
    }
}

/**
 * Budgets: an optional overall monthly ceiling and optional ceilings per expense label.
 * Every row is editable in place through the budget sheet; unset rows simply invite a tap.
 */
@Composable
fun BudgetsScreen(
    snapshot: LedgerSnapshot,
    settings: LedgerSettings,
    onBack: () -> Unit,
    onOpenBudget: (String?) -> Unit,
) {
    val haptics = LocalHaptics.current
    val today = LocalToday.current
    val ym = remember(today) { YearMonth.from(today) }
    val range = remember(ym) { MonthMath.monthRange(ym) }
    val spentByCategory = remember(snapshot.transactions, range) {
        snapshot.transactions
            .filter { it.type == TxnType.EXPENSE && it.timestamp in range }
            .groupBy { it.categoryId }
            .mapValues { entry -> entry.value.sumOf { it.amountPaise } }
    }
    val totalSpent = spentByCategory.values.sum()
    val categories = remember(snapshot.categories) { categoriesOfType(snapshot.categories, TxnType.EXPENSE) }
    val setCount = categories.count { (settings.categoryBudgets[it.id] ?: 0L) > 0L }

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
            label = "Budgets",
            dateline = Dates.monthName(ym.monthValue),
            modifier = Modifier.padding(top = 4.dp),
        )
        Text("Budgets", style = Type.pageTitle, modifier = Modifier.padding(top = 14.dp))
        Text(
            text = "Optional monthly ceilings. They stay quiet — a hairline that fills as you spend, never an alarm.",
            style = Type.zeroLine.copy(textAlign = TextAlign.Start),
            modifier = Modifier.padding(top = 8.dp),
        )

        SectionHeader(
            left = "Monthly total",
            right = if (settings.monthlyBudgetPaise > 0L) "${Money.formatRupees(settings.monthlyBudgetPaise)} a month" else "not set",
            topPadding = 22.dp,
        )
        BudgetEditRow(
            title = "Overall budget",
            budgetPaise = settings.monthlyBudgetPaise,
            spentPaise = totalSpent,
            onClick = {
                haptics.select()
                onOpenBudget(null)
            },
        )

        SectionHeader(
            left = "Per label",
            right = if (setCount == 0) "none set" else "$setCount of ${categories.size} set",
            topPadding = 22.dp,
        )
        categories.forEach { cat ->
            val budget = settings.categoryBudgets[cat.id] ?: 0L
            BudgetEditRow(
                title = cat.name,
                budgetPaise = budget,
                spentPaise = spentByCategory[cat.id] ?: 0L,
                onClick = {
                    haptics.select()
                    onOpenBudget(cat.id)
                },
            )
        }

        Text(
            text = "Budgets are per calendar month and count expenses only — income plans never eat into them. Tap any row to change or remove its ceiling.",
            style = Type.caption,
            modifier = Modifier.padding(top = 16.dp),
        )
        // The bottom bar is persistent: leave room for it under the last row.
        Spacer(Modifier.height(66.dp + 28.dp))
    }
}

@Composable
private fun BudgetEditRow(
    title: String,
    budgetPaise: Long,
    spentPaise: Long,
    onClick: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .tap(onClick = onClick)
            .padding(vertical = 12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                style = Type.rowName,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.padding(start = 8.dp))
            if (budgetPaise > 0L) {
                Text(
                    text = Money.formatRupees(budgetPaise),
                    style = Type.value.copy(color = Ledger.Ink, fontSize = 13.sp),
                )
            } else {
                Text("Set", style = Type.kvLink)
            }
        }
        if (budgetPaise > 0L) {
            BudgetMeter(
                spentPaise = spentPaise,
                budgetPaise = budgetPaise,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
    Hairline()
}

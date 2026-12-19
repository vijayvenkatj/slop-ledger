package com.paperledger.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.paperledger.core.date.Dates
import com.paperledger.core.design.Hairline
import com.paperledger.core.design.Label
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LedgerSheet
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.Type
import com.paperledger.core.design.tap
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.model.TxnType
import com.paperledger.core.money.Money
import java.time.YearMonth

/** Spend/income tally for one month in the jumper. */
private class MonthTally {
    var expensePaise = 0L
    var expenseCount = 0
    var incomePaise = 0L
    var incomeCount = 0
    val hasPayments: Boolean get() = expenseCount + incomeCount > 0
}

/** One row of the jumper: the month, whether it has payments, and its one-line summary. */
private data class MonthRow(val ym: YearMonth, val hasPayments: Boolean, val summary: String)

/**
 * "Jump to a month": the current month, every month that has payments, and whichever empty month
 * Activity is currently on (so the terracotta dot always has a home) — newest first. Rows read
 * "December 2026" with the same spent / received summary Activity uses. Picking a row plays the
 * sheet's slide-out first, then reports the choice so Activity can jump, scroll to the top and
 * clear any day-specific drill-down.
 */
@Composable
fun MonthPickerSheet(
    snapshot: LedgerSnapshot,
    currentYm: YearMonth,
    visibleYm: YearMonth,
    onPick: (YearMonth) -> Unit,
    onDismiss: () -> Unit,
) {
    val haptics = LocalHaptics.current
    var chosen by remember { mutableStateOf<YearMonth?>(null) }
    var closeTick by remember { mutableIntStateOf(0) }

    val rows = remember(snapshot.transactions, currentYm, visibleYm) {
        val tallies = HashMap<YearMonth, MonthTally>()
        for (t in snapshot.transactions) {
            val ym = YearMonth.from(Dates.dateOfMillis(t.timestamp))
            if (ym > currentYm) continue
            val tally = tallies.getOrPut(ym) { MonthTally() }
            if (t.type == TxnType.INCOME) {
                tally.incomePaise += t.amountPaise
                tally.incomeCount += 1
            } else {
                tally.expensePaise += t.amountPaise
                tally.expenseCount += 1
            }
        }
        val months = buildSet {
            add(currentYm)
            addAll(tallies.keys)
            if (visibleYm <= currentYm) add(visibleYm)
        }.sortedDescending()
        months.map { ym ->
            val tally = tallies[ym]
            val summary = when {
                tally == null || !tally.hasPayments -> "No payments"
                tally.expenseCount > 0 ->
                    "${Money.formatRupees(tally.expensePaise)} spent · ${tally.expenseCount} ${if (tally.expenseCount == 1) "payment" else "payments"}"
                else ->
                    "${Money.formatRupees(tally.incomePaise)} received · ${tally.incomeCount} ${if (tally.incomeCount == 1) "payment" else "payments"}"
            }
            MonthRow(ym, tally?.hasPayments == true, summary)
        }
    }

    LedgerSheet(
        onDismissRequest = { chosen?.let(onPick) ?: onDismiss() },
        closeSignal = closeTick,
    ) {
        Label("Jump to a month", Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(8.dp))
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            rows.forEach { row ->
                val selected = row.ym == visibleYm
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .tap {
                            haptics.select()
                            chosen = row.ym
                            closeTick += 1
                        },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // A 3dp terracotta dot marks the month Activity is showing.
                    Box(
                        Modifier
                            .size(3.dp)
                            .clip(CircleShape)
                            .background(if (selected) Ledger.Accent else Color.Transparent),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "${Dates.monthName(row.ym.monthValue)} ${row.ym.year}",
                        style = Type.rowName,
                        color = if (row.hasPayments || selected) Ledger.Ink else Ledger.Muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = row.summary,
                        style = Type.tinyTight,
                        color = Ledger.Muted,
                        maxLines = 1,
                    )
                }
                Hairline()
            }
        }
    }
}

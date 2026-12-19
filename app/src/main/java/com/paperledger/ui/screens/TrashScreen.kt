package com.paperledger.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.paperledger.core.date.Dates
import com.paperledger.core.design.Hairline
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.Monogram
import com.paperledger.core.design.OrnamentRule
import com.paperledger.core.design.RowAmount
import com.paperledger.core.design.SectionHeader
import com.paperledger.core.design.Type
import com.paperledger.core.design.tap
import com.paperledger.core.model.Autopay
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.model.Txn
import com.paperledger.core.model.TxnType
import com.paperledger.core.model.category
import com.paperledger.core.model.displayName
import com.paperledger.core.money.Money
import com.paperledger.ui.PushedTopRow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.paperledger.core.design.ConfirmDialog
import com.paperledger.core.design.LocalToday

/**
 * The quiet safety net behind Undo: payments and autopay plans you removed wait here, newest
 * deletion first, each with one RESTORE action. Restoring a payment puts it back on its day.
 */
@Composable
fun TrashScreen(
    snapshot: LedgerSnapshot,
    deletedTxns: List<Txn>,
    deletedAutopays: List<Autopay>,
    onBack: () -> Unit,
    onRestoreTxn: (String) -> Unit,
    onRestoreAutopay: (String) -> Unit,
    onClearTxns: () -> Unit,
    onClearAutopays: () -> Unit,
) {
    val haptics = LocalHaptics.current
    val today = LocalToday.current
    val total = deletedTxns.size + deletedAutopays.size
    // Which section is asking to be emptied for good: "payments", "plans" or null.
    var pendingClear by remember { mutableStateOf<String?>(null) }

    when (pendingClear) {
        "payments" -> ConfirmDialog(
            kicker = "Empty deleted payments",
            title = "Delete ${deletedTxns.size} ${if (deletedTxns.size == 1) "payment" else "payments"} for good?",
            body = "They leave Recently deleted and can't be restored afterwards. Your active payments are untouched.",
            confirmLabel = "Delete for good",
            onConfirm = {
                pendingClear = null
                onClearTxns()
            },
            onDismiss = { pendingClear = null },
        )
        "plans" -> ConfirmDialog(
            kicker = "Empty deleted plans",
            title = "Delete ${deletedAutopays.size} ${if (deletedAutopays.size == 1) "plan" else "plans"} for good?",
            body = "They leave Recently deleted and can't be restored afterwards. Your active plans are untouched.",
            confirmLabel = "Delete for good",
            onConfirm = {
                pendingClear = null
                onClearAutopays()
            },
            onDismiss = { pendingClear = null },
        )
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
            label = "Recently deleted",
            dateline = if (total == 0) "empty" else "$total ${if (total == 1) "item" else "items"}",
            modifier = Modifier.padding(top = 4.dp),
        )
        Text("Recently deleted", style = Type.pageTitle, modifier = Modifier.padding(top = 14.dp))
        Text(
            text = "Payments and autopay plans you remove wait here. Restore one and it goes back to its day — nothing else changes.",
            style = Type.zeroLine.copy(textAlign = TextAlign.Start),
            modifier = Modifier.padding(top = 8.dp),
        )

        if (total == 0) {
            Column(
                Modifier.fillMaxWidth().padding(top = 40.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                OrnamentRule()
                Spacer(Modifier.height(20.dp))
                Text("Nothing deleted.", style = Type.zeroTitle)
                Spacer(Modifier.height(8.dp))
                Text(
                    "When you delete a payment or an autopay, it waits here so you can bring it back.",
                    style = Type.zeroLine,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }
        } else {
            if (deletedTxns.isNotEmpty()) {
                SectionHeader(
                    left = "Payments",
                    topPadding = 22.dp,
                    rightContent = { ClearAction(count = deletedTxns.size) { pendingClear = "payments" } },
                )
                deletedTxns.forEach { txn ->
                    val name = txn.displayName(snapshot.categories)
                    val cat = snapshot.category(txn.categoryId)?.name ?: "Other"
                    val date = Dates.dateOfMillis(txn.timestamp)
                    TrashRow(
                        monogram = name,
                        title = name,
                        subtitle = "$cat · ${Dates.formatShort(date, today)}",
                        amount = Money.formatAmount(txn.amountPaise),
                        prefix = if (txn.type == TxnType.INCOME) "+" else "",
                        onRestore = {
                            haptics.select()
                            onRestoreTxn(txn.id)
                        },
                    )
                }
            }
            if (deletedAutopays.isNotEmpty()) {
                SectionHeader(
                    left = "Autopay plans",
                    topPadding = 22.dp,
                    rightContent = { ClearAction(count = deletedAutopays.size) { pendingClear = "plans" } },
                )
                deletedAutopays.forEach { plan ->
                    TrashRow(
                        monogram = plan.name,
                        title = plan.name,
                        subtitle = "monthly plan · renews on the ${Dates.ordinal(plan.billingDay.coerceIn(1, 31))}",
                        amount = Money.formatAmount(plan.amountPaise),
                        prefix = "",
                        onRestore = {
                            haptics.select()
                            onRestoreAutopay(plan.id)
                        },
                    )
                }
            }
            Text(
                text = "Restored payments count towards their month again, and restored plans resume their reminders. Nothing here disappears on its own.",
                style = Type.caption,
                modifier = Modifier.padding(top = 18.dp),
            )
        }
        // The bottom bar is persistent: leave room for it under the last row.
        Spacer(Modifier.height(66.dp + 28.dp))
    }
}

/** "3 · Clear" in a section header: the count, then a comfortably padded Clear action. */
@Composable
private fun ClearAction(count: Int, onClear: () -> Unit) {
    val haptics = LocalHaptics.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("$count", style = Type.tiny)
        Spacer(Modifier.width(8.dp))
        Text(
            "CLEAR",
            style = Type.micro.copy(color = Ledger.Accent),
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .tap {
                    haptics.select()
                    onClear()
                }
                .padding(horizontal = 8.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun TrashRow(
    monogram: String,
    title: String,
    subtitle: String,
    amount: String,
    prefix: String,
    onRestore: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().height(58.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Monogram(monogram, soft = true, muted = true)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = Type.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(1.dp))
            Text(subtitle, style = Type.caption, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            RowAmount(text = amount, color = Ledger.Muted, prefix = prefix)
            Spacer(Modifier.height(1.dp))
            Text(
                "RESTORE",
                style = Type.micro.copy(color = Ledger.Accent),
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .tap(onClick = onRestore)
                    .padding(horizontal = 4.dp, vertical = 6.dp),
            )
        }
    }
    Hairline()
}

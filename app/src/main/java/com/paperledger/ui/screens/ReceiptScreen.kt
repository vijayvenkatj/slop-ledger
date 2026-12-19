package com.paperledger.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperledger.core.date.Dates
import com.paperledger.core.design.BigAmount
import com.paperledger.core.design.Chip
import com.paperledger.core.design.ConfirmDialog
import com.paperledger.core.design.Dot
import com.paperledger.core.design.InkButton
import com.paperledger.core.design.KeyValueRow
import com.paperledger.core.design.Label
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.RememberedCaption
import com.paperledger.core.design.Type
import com.paperledger.core.design.tap
import com.paperledger.core.domain.Categories
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.model.Txn
import com.paperledger.core.model.TxnType
import com.paperledger.core.model.category
import com.paperledger.core.model.displayName
import com.paperledger.core.model.merchantKey
import com.paperledger.core.money.Money
import com.paperledger.app.LedgerActions
import com.paperledger.ui.PushedTopRow
import com.paperledger.ui.LocalSheets
import com.paperledger.ui.sheets.categoriesOfType
import com.paperledger.core.design.entrance
import com.paperledger.core.design.LocalToday
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.style.TextOverflow

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReceiptScreen(
    vm: LedgerActions,
    snapshot: LedgerSnapshot,
    txnId: String,
    onBack: () -> Unit,
    onDuplicated: (String) -> Unit,
    onRepeat: (String) -> Unit,
) {
    val haptics = LocalHaptics.current
    val sheets = LocalSheets.current
    val today = LocalToday.current
    val txn: Txn? = snapshot.transactions.firstOrNull { it.id == txnId }
    if (txn == null) {
        // Gone (deleted, or the ledger was cleared): the caller already navigated away.
        Box(Modifier.fillMaxSize().background(Ledger.Bg))
        return
    }

    var confirmDelete by remember { mutableStateOf(false) }
    if (confirmDelete) {
        ConfirmDialog(
            kicker = "Delete payment",
            title = "Delete this payment?",
            body = "It will be removed from your ledger. You can bring it back with Undo right after.",
            confirmLabel = "Delete payment",
            onConfirm = {
                confirmDelete = false
                vm.deleteTxn(txn.id) { onBack() }
            },
            onDismiss = { confirmDelete = false },
        )
    }

    val cat = snapshot.category(txn.categoryId)
    val categories = remember(snapshot.categories, txn.type) { categoriesOfType(snapshot.categories, txn.type) }
    val who = txn.merchant.trim()
    val key = merchantKey(txn.merchant)
    val existingRule = snapshot.rules.firstOrNull { it.merchantKey == key }
    // The rule only counts if it applies to this payment's type (income rules live beside expense ones).
    val ruleCategory = existingRule?.let { r -> snapshot.categories.firstOrNull { it.id == r.categoryId && it.type == txn.type } }
    val autopay = txn.autopayId?.let { id -> snapshot.autopays.firstOrNull { it.id == id } }
    val sourceText = when {
        autopay != null -> "Autopay · ${autopay.name}"
        txn.autopayId != null -> "Marked paid from Autopay"
        txn.source == "sms" -> "SMS capture"
        else -> "Entered by hand"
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
            label = "Receipt",
            dateline = Dates.formatShortDate(txn.timestamp, today),
            modifier = Modifier.padding(top = 4.dp),
        )

        // ---- paid to / merchant / amount / context
        Column(Modifier.entrance(offsetY = 6.dp)) {
        Label(
            text = if (txn.type == TxnType.INCOME) "Received from" else "Paid to",
            modifier = Modifier.padding(top = 18.dp),
        )
        Text(
            text = txn.displayName(snapshot.categories),
            style = Type.pageTitle.copy(
                fontSize = 34.sp,
                letterSpacing = (-1.0).sp,
                lineHeight = 36.sp,
            ),
            modifier = Modifier.padding(top = 8.dp),
        )
        BigAmount(
            text = Money.formatAmount(txn.amountPaise),
            digitSize = 56,
            rupeeSize = 30,
            letterSpacing = (-1.9).sp,
            prefix = if (txn.type == TxnType.INCOME) "+" else "",
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            text = "${txn.type.label} · ${Dates.formatContext(txn.timestamp, today)}",
            style = Type.caption.copy(fontSize = 13.5.sp, lineHeight = 19.sp),
            color = Ledger.Muted,
            modifier = Modifier.padding(top = 8.dp),
        )

        }

        // ---- inline recategorise
        FlowRow(
            Modifier.fillMaxWidth().padding(top = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            categories.forEach { c ->
                Chip(
                    text = c.name,
                    selected = c.id == txn.categoryId,
                    small = true,
                    onClick = { vm.recategorize(txn.id, c.id) },
                )
            }
        }

        // Recategorising is "just this once": the caption explains what will happen next time
        // and offers to teach the rule. That includes merchants with no rule yet — their next
        // payment would start under Other — so the Always shortcut is always reachable.
        val otherForType = Categories.otherFor(txn.type)
        val otherName = snapshot.categories.firstOrNull { it.id == otherForType }?.name ?: "Other"
        if (who.isNotEmpty()) {
            val matchesRule = ruleCategory != null && ruleCategory.id == txn.categoryId
            when {
                matchesRule -> RememberedCaption(
                    text = "Next time, $who goes under ${ruleCategory.name}.",
                    modifier = Modifier.padding(top = 11.dp),
                )
                ruleCategory != null || txn.categoryId != otherForType -> JustThisOnceCaption(
                    sentence = if (ruleCategory != null) {
                        "Next time, $who still goes under ${ruleCategory.name}."
                    } else {
                        "Not remembered yet — next time, $who starts under $otherName."
                    },
                    onAlways = { vm.setRule(key, who, txn.categoryId, existingRule) },
                    modifier = Modifier.padding(top = 11.dp),
                )
            }
        }

        // A quiet dash — 2dp on, 3dp off — like the fold of a paper receipt.
        Canvas(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 2.dp).height(1.dp)) {
            drawLine(
                color = Ledger.Line,
                start = Offset(0f, size.height / 2f),
                end = Offset(size.width, size.height / 2f),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 3.dp.toPx()), 0f),
            )
        }

        // ---- key/value block
        KeyValueRow(key = "Date") {
            Text(Dates.formatReceiptDate(txn.timestamp, today), style = Type.kvValue)
        }
        KeyValueRow(key = "Time") {
            Text(Dates.formatTime(txn.timestamp), style = Type.kvValue)
        }
        KeyValueRow(key = "Note") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = txn.note.ifEmpty { "Add a note" },
                    style = Type.kvValue.copy(
                        color = if (txn.note.isEmpty()) Ledger.Muted else Ledger.Ink,
                        fontWeight = if (txn.note.isEmpty()) FontWeight.Normal else FontWeight.Medium,
                    ),
                    maxLines = 2,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "edit",
                    style = Type.kvLink,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .tap {
                            haptics.select()
                            sheets.open(com.paperledger.ui.Sheet.EditNote(txn.id))
                        }
                        .padding(horizontal = 2.dp, vertical = 6.dp),
                )
            }
        }
        KeyValueRow(key = "Source", showDivider = false) {
            if (autopay != null) {
                // A payment logged from a plan links straight back to it; fall back to plain
                // source text if the plan has since been deleted.
                Text(
                    text = "${autopay.name} plan ›",
                    style = Type.kvLink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .tap {
                            haptics.select()
                            sheets.openEditAutopay(autopay.id)
                        }
                        .padding(horizontal = 2.dp, vertical = 6.dp),
                )
            } else {
                Text(sourceText, style = Type.kvValue)
            }
        }

        InkButton(
            text = "Edit payment",
            height = 52.dp,
            modifier = Modifier.padding(top = 14.dp),
            haptic = { select() },
            onClick = {
                sheets.openEditPayment(txn.id)
            },
        )

        Row(
            Modifier.fillMaxWidth().padding(top = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // "Again" opens the Add sheet pre-filled for today — the same one-tap repeat as Home.
            Text(
                text = "Again",
                style = Type.italic.copy(color = Ledger.Ink, lineHeight = 20.sp),
                modifier = Modifier
                    .tap {
                        haptics.select()
                        onRepeat(txn.id)
                    }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
            Dot(Ledger.LinkDot, 3.dp, Modifier.padding(horizontal = 4.dp))
            Text(
                text = "Duplicate",
                style = Type.italic.copy(color = Ledger.Ink, lineHeight = 20.sp),
                modifier = Modifier
                    .tap {
                        haptics.select()
                        vm.duplicateTxn(txn.id) { newId -> onDuplicated(newId) }
                    }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
            Dot(Ledger.LinkDot, 3.dp, Modifier.padding(horizontal = 4.dp))
            Text(
                text = "Delete",
                style = Type.italic.copy(lineHeight = 20.sp),
                modifier = Modifier
                    .tap {
                        haptics.reject()
                        confirmDelete = true
                    }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
        // The bottom bar is persistent: leave room for it under the last row.
        Spacer(Modifier.height(66.dp + 28.dp))
    }
}

/**
 * Shown when a payment's label has been changed away from its merchant's remembered rule:
 * explains that it is a one-off and offers the explicit "Always" shortcut to teach the rule.
 */
@Composable
private fun JustThisOnceCaption(
    sentence: String,
    onAlways: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHaptics.current
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "JUST THIS ONCE",
            style = Type.micro.copy(color = Ledger.Muted),
            modifier = Modifier.align(Alignment.CenterVertically),
        )
        Text(
            text = sentence,
            style = Type.caption,
            color = Ledger.Muted,
            modifier = Modifier.align(Alignment.CenterVertically),
        )
        Text(
            text = "Always",
            style = Type.italic.copy(fontSize = 13.sp, color = Ledger.Accent),
            modifier = Modifier
                .align(Alignment.CenterVertically)
                .clip(RoundedCornerShape(6.dp))
                .tap {
                    haptics.select()
                    onAlways()
                }
                .padding(horizontal = 4.dp, vertical = 4.dp),
        )
    }
}

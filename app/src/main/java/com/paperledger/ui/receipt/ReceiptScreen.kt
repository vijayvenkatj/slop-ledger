package com.paperledger.ui.receipt

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.Type
import com.paperledger.core.designsystem.components.Chip
import com.paperledger.core.designsystem.components.ConfirmDialog
import com.paperledger.core.designsystem.components.DetailRow
import com.paperledger.core.designsystem.components.HeroAmount
import com.paperledger.core.designsystem.components.IconCircleButton
import com.paperledger.core.designsystem.components.Label
import com.paperledger.core.designsystem.components.ListCard
import com.paperledger.core.designsystem.components.ListDivider
import com.paperledger.core.designsystem.components.MonogramTile
import com.paperledger.core.designsystem.components.PrimaryButton
import com.paperledger.core.designsystem.components.PushedBottomSpacer
import com.paperledger.core.designsystem.components.PushedTopBar
import com.paperledger.core.designsystem.components.TextLink
import com.paperledger.core.designsystem.components.TicketCard
import com.paperledger.core.designsystem.icons.LedgerIcons
import com.paperledger.core.money.Money
import com.paperledger.ui.LocalNavigator
import com.paperledger.ui.LocalSheets
import com.paperledger.ui.Sheet
import com.paperledger.ui.ledgerViewModel

@Composable
fun ReceiptScreen(txnId: String) {
    val viewModel = ledgerViewModel {
        ReceiptViewModel(it.store, it.clock, it.actions, txnId)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val current = state ?: return
    val navigator = LocalNavigator.current
    val sheets = LocalSheets.current
    if (!current.exists) {
        LaunchedEffect(Unit) { navigator.back() }
        Box(Modifier.fillMaxSize().background(Ledger.Linen))
        return
    }
    ReceiptContent(
        state = current,
        onBack = { navigator.back() },
        onEdit = { sheets.openEditPayment(txnId) },
        onRepeat = { sheets.openRepeatPayment(txnId) },
        onDuplicate = {
            viewModel.duplicateTxn { newId ->
                navigator.openReceipt(newId, replace = true)
            }
        },
        onDelete = {
            viewModel.deleteTxn { navigator.back() }
        },
        onRecategorize = viewModel::recategorize,
        onTeachRule = { viewModel.teachRule(current.categoryId) },
        onEditNote = { sheets.open(Sheet.EditNote(txnId)) },
        onOpenPlan = { id -> sheets.openEditAutopay(id) },
    )
}

@Composable
private fun ReceiptContent(
    state: ReceiptUiState,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onRepeat: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onRecategorize: (String) -> Unit,
    onTeachRule: () -> Unit,
    onEditNote: () -> Unit,
    onOpenPlan: (String) -> Unit,
) {
    val haptics = LocalHaptics.current
    var confirmDelete by remember { mutableStateOf(false) }
    if (confirmDelete) {
        ConfirmDialog(
            title = "Delete this payment?",
            body = "${state.title} · ${Money.formatRupees(state.amountPaise)} · ${state.relativeDayText}. You can undo this for a few seconds after it goes.",
            confirmLabel = "Delete",
            onConfirm = {
                confirmDelete = false
                onDelete()
            },
            onDismiss = { confirmDelete = false },
        )
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Ledger.Linen)
            .verticalScroll(rememberScrollState()),
    ) {
        PushedTopBar(
            title = "Receipt",
            onBack = onBack,
            trailing = {
                IconCircleButton(
                    icon = LedgerIcons.Edit,
                    contentDescription = "Edit payment",
                    onClick = onEdit,
                    size = 36.dp,
                )
            },
        )
        Spacer(Modifier.height(12.dp))
        TicketCard(
            modifier = Modifier.padding(horizontal = 20.dp),
            top = {
                MonogramTile(text = state.initial, size = 50.dp)
                Spacer(Modifier.height(9.dp))
                Text(
                    text = state.title,
                    style = Type.sheetTitle.copy(fontSize = 19.sp, lineHeight = 25.sp),
                    color = Ledger.Ink,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = state.metaLine,
                    style = Type.meta,
                    color = Ledger.Muted,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(10.dp))
                HeroAmount(
                    paise = state.amountPaise,
                    style = Type.receiptAmount,
                )
            },
            bottom = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Label(text = "Label")
                    Text(
                        text = "Just this once",
                        style = Type.caption,
                        color = Ledger.Muted,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    state.categories.forEach { category ->
                        Chip(
                            text = category.name,
                            selected = category.id == state.categoryId,
                            onClick = { onRecategorize(category.id) },
                            small = true,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                val caption = state.ruleCaption
                when (caption) {
                    is ReceiptRuleCaption.Remembered -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 28.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(Ledger.Ink),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = caption.text,
                                style = Type.caption,
                                color = Ledger.Muted,
                                modifier = Modifier.weight(1f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    is ReceiptRuleCaption.Ask -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 28.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = caption.question,
                                style = Type.caption.copy(lineHeight = 15.sp),
                                color = Ledger.Muted,
                                modifier = Modifier.weight(1f),
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.width(8.dp))
                            TextLink(
                                text = "Always",
                                onClick = onTeachRule,
                            )
                        }
                    }
                    null -> Unit
                }
            },
        )
        Spacer(Modifier.height(12.dp))
        ListCard(modifier = Modifier.padding(horizontal = 20.dp)) {
            DetailRow(key = "Date", value = state.dateText)
            ListDivider(inset = 16.dp, endInset = 16.dp)
            DetailRow(key = "Time", value = state.timeText)
            ListDivider(inset = 16.dp, endInset = 16.dp)
            DetailRow(
                key = "Note",
                value = state.note.ifEmpty { "—" },
                onClick = onEditNote,
                modifier = Modifier.semantics { contentDescription = "Edit note" },
            )
            ListDivider(inset = 16.dp, endInset = 16.dp)
            DetailRow(key = "Source", value = state.sourceText)
            val planId = state.autopayId
            val planName = state.autopayName
            if (planId != null && planName != null) {
                ListDivider(inset = 16.dp, endInset = 16.dp)
                DetailRow(
                    key = "Plan",
                    value = "$planName plan ›",
                    onClick = { onOpenPlan(planId) },
                )
            }
        }
        Spacer(Modifier.height(15.dp))
        PrimaryButton(
            text = "Edit payment",
            onClick = onEdit,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextLink(text = "Again", onClick = onRepeat)
            Spacer(Modifier.width(22.dp))
            TextLink(text = "Duplicate", onClick = onDuplicate)
            Spacer(Modifier.width(22.dp))
            TextLink(
                text = "Delete",
                onClick = {
                    haptics.reject()
                    confirmDelete = true
                },
                destructive = true,
            )
        }
        PushedBottomSpacer()
    }
}

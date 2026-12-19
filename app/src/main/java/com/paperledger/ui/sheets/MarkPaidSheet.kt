package com.paperledger.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperledger.core.date.Dates
import com.paperledger.core.design.BigAmount
import com.paperledger.core.design.Chip
import com.paperledger.core.design.Hairline
import com.paperledger.core.design.InkButton
import com.paperledger.core.design.KeyValueRow
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LedgerSheet
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.SansFamily
import com.paperledger.core.design.Type
import com.paperledger.core.design.tap
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.model.TxnType
import com.paperledger.core.money.Money
import com.paperledger.app.LedgerActions
import com.paperledger.ui.nextRenewalLabel
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.util.Locale
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.width
import androidx.compose.ui.text.input.KeyboardType
import com.paperledger.core.design.SerifDisplayFamily
import androidx.compose.foundation.background
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import com.paperledger.core.design.LocalToday

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MarkPaidSheet(
    vm: LedgerActions,
    snapshot: LedgerSnapshot,
    autopayId: String,
    onClose: () -> Unit,
    closeSignal: Int = 0,
    onDismissed: () -> Unit = onClose,
) {
    val haptics = LocalHaptics.current
    val today = LocalToday.current
    val plan = snapshot.autopays.firstOrNull { it.id == autopayId }
    if (plan == null || plan.paused) {
        LaunchedEffect(Unit) { onClose() }
        return
    }

    val due = LocalDate.ofEpochDay(plan.nextDueEpochDay)
    val next = Dates.nextDueAfterHandled(due, plan.billingDay, today, plan.intervalMonths)
    var categoryId by remember { mutableStateOf(plan.categoryId) }
    var payMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    var note by remember { mutableStateOf("") }
    var editingNote by remember { mutableStateOf(false) }
    var noteDraft by remember { mutableStateOf("") }
    var showWhen by remember { mutableStateOf(false) }
    // One-off amount: a price change can be logged at the new figure without editing the plan.
    var amountDraft by remember { mutableStateOf(rawFromPaise(plan.amountPaise)) }
    var editingAmount by remember { mutableStateOf(false) }
    // Synchronous guard: a second tap before the sheet slides away must never log the plan twice.
    var submitted by remember { mutableStateOf(false) }

    val parsedAmount = Money.parseInputToPaise(amountDraft)
    val amountOk = parsedAmount > 0
    val paidPaise = if (amountOk) parsedAmount else plan.amountPaise

    val focusRequester = remember { FocusRequester() }
    val amountFocusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    fun closeAmountEditor() {
        amountDraft = rawFromPaise(plan.amountPaise)
        editingAmount = false
        keyboard?.hide()
        focusManager.clearFocus()
    }

    fun commitAmount() {
        if (!amountOk) amountDraft = rawFromPaise(plan.amountPaise)
        editingAmount = false
        keyboard?.hide()
        focusManager.clearFocus()
    }

    LaunchedEffect(editingAmount) {
        if (editingAmount) {
            delay(90)
            runCatching { amountFocusRequester.requestFocus() }
            keyboard?.show()
        }
    }

    fun closeNoteEditor(save: Boolean) {
        if (save) note = noteDraft.trim().take(200) else noteDraft = note
        editingNote = false
        keyboard?.hide()
        focusManager.clearFocus()
    }

    LaunchedEffect(editingNote) {
        if (editingNote) {
            delay(90)
            runCatching { focusRequester.requestFocus() }
            keyboard?.show()
        }
    }

    val income = plan.type == TxnType.INCOME
    val categories = remember(snapshot.categories, plan.type) { categoriesOfType(snapshot.categories, plan.type) }
    val catName = snapshot.categories.firstOrNull { it.id == categoryId }?.name ?: "Other"
    val payDate = Dates.dateOfMillis(payMillis)
    val payDateLabel = if (payDate == today) "Today, ${Dates.formatShort(payDate, today)}"
    else Dates.formatShort(payDate, today)

    LedgerSheet(onDismissRequest = onDismissed, closeSignal = closeSignal) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
        Text(
            text = "${plan.name} · due ${Dates.formatShort(due, today)}".uppercase(Locale.ROOT),
            style = Type.kvKey,
            color = Ledger.Muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        )
        BigAmount(
            text = Money.formatAmount(paidPaise),
            digitSize = 56,
            rupeeSize = 30,
            letterSpacing = (-1.9).sp,
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp),
        )
        if (editingAmount) {
            // Inline one-off amount editor; the big figure above previews what will be logged.
            Column(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "₹",
                        style = TextStyle(fontFamily = SerifDisplayFamily, fontSize = 22.sp, color = Ledger.Muted),
                    )
                    Spacer(Modifier.width(4.dp))
                    BasicTextField(
                        value = amountDraft,
                        onValueChange = { amountDraft = sanitizeAmount(it) },
                        singleLine = true,
                        textStyle = TextStyle(
                            fontFamily = SerifDisplayFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 26.sp,
                            color = Ledger.Ink,
                            textAlign = TextAlign.Center,
                            fontFeatureSettings = "tnum",
                        ),
                        cursorBrush = SolidColor(Ledger.Accent),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { commitAmount() }),
                        modifier = Modifier.width(150.dp).focusRequester(amountFocusRequester),
                    )
                }
                Box(Modifier.padding(top = 2.dp).width(180.dp).height(1.dp).background(Ledger.ChipBorder))
                Row(
                    Modifier.padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Cancel",
                        style = Type.kvLink.copy(color = Ledger.Muted),
                        modifier = Modifier.tap { closeAmountEditor() }.padding(6.dp),
                    )
                    Text(
                        "Done",
                        style = Type.kvLink,
                        modifier = Modifier.tap { commitAmount() }.padding(6.dp),
                    )
                }
                if (!amountOk) {
                    Text(
                        text = "Enter an amount to mark it paid.",
                        style = Type.caption.copy(color = Ledger.Accent, fontSize = 12.5.sp),
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        } else {
            Row(
                Modifier.fillMaxWidth().padding(top = 7.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = when {
                        plan.isOneTime -> "One-time plan"
                        income -> "${Dates.monthName(due.monthValue)} income"
                        else -> "${Dates.monthName(due.monthValue)} renewal"
                    },
                    style = Type.caption.copy(fontSize = 13.5.sp, lineHeight = 19.sp),
                    color = Ledger.Muted,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "change amount",
                    style = Type.kvLink.copy(fontSize = 11.sp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .tap {
                            haptics.select()
                            amountDraft = rawFromPaise(plan.amountPaise)
                            editingAmount = true
                        }
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                )
            }
        }

        FlowRow(
            Modifier.fillMaxWidth().padding(top = if (editingAmount) 10.dp else 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            categories.forEach { cat ->
                Chip(text = cat.name, selected = cat.id == categoryId, onClick = { categoryId = cat.id })
            }
        }

        Spacer(Modifier.height(16.dp))
        Hairline()
        KeyValueRow(key = "Pay date") {
            Text(payDateLabel, style = Type.kvValue)
            Text(
                "change",
                style = Type.kvLink,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .tap {
                        haptics.select()
                        showWhen = true
                    }
                    .padding(start = 6.dp, top = 4.dp, bottom = 4.dp, end = 2.dp),
            )
        }

        if (!editingNote) {
            KeyValueRow(key = "Note", showDivider = false) {
                Text(
                    text = note.ifEmpty { "Add a note (optional)" },
                    style = Type.kvValue.copy(
                        color = if (note.isEmpty()) Ledger.Muted else Ledger.Ink,
                        fontWeight = if (note.isEmpty()) FontWeight.Normal else FontWeight.Medium,
                        textAlign = TextAlign.End,
                    ),
                    maxLines = 2,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clip(RoundedCornerShape(4.dp))
                        .tap {
                            haptics.select()
                            noteDraft = note
                            editingNote = true
                        }
                        .padding(vertical = 4.dp),
                )
            }
        } else {
            Column(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("NOTE", style = Type.kvKey)
                    Spacer(Modifier.padding(start = 14.dp))
                    BasicTextField(
                        value = noteDraft,
                        onValueChange = { if (it.length <= 200) noteDraft = it.replace("\n", " ") },
                        singleLine = true,
                        textStyle = TextStyle(
                            fontFamily = SansFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            color = Ledger.Ink,
                        ),
                        cursorBrush = SolidColor(Ledger.Accent),
                        modifier = Modifier.weight(1f).focusRequester(focusRequester),
                        decorationBox = { inner ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (noteDraft.isEmpty()) {
                                    Text(
                                        "Add a note (optional)",
                                        style = Type.kvValue.copy(color = Ledger.Muted, fontWeight = FontWeight.Normal),
                                    )
                                }
                                inner()
                            }
                        },
                    )
                }
                Spacer(Modifier.height(6.dp))
                Hairline()
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Cancel",
                        style = Type.kvLink.copy(color = Ledger.Muted),
                        modifier = Modifier.tap { closeNoteEditor(save = false) }.padding(6.dp),
                    )
                    Spacer(Modifier.padding(start = 12.dp))
                    Text(
                        "Done",
                        style = Type.kvLink,
                        modifier = Modifier.tap { closeNoteEditor(save = true) }.padding(6.dp),
                    )
                }
            }
        }

        InkButton(
            text = when {
                submitted -> if (income) "Marking received…" else "Marking paid…"
                income -> "Mark received · ${Money.formatRupees(paidPaise)}"
                else -> "Mark paid · ${Money.formatRupees(paidPaise)}"
            },
            enabled = !submitted && amountOk,
            height = 52.dp,
            modifier = Modifier.padding(top = 16.dp),
            onClick = {
                if (submitted) return@InkButton
                submitted = true
                vm.markPaid(
                    autopayId = plan.id,
                    categoryId = categoryId,
                    note = if (editingNote) noteDraft.trim().take(200) else note,
                    payTimestamp = payMillis,
                    amountPaise = paidPaise,
                    onDone = onClose,
                )
            },
        )
        Text(
            text = when {
                plan.isOneTime -> "Adds a ${Money.formatRupees(paidPaise)} ${if (income) "income" else "expense"} to $catName and marks this one-time plan done."
                income -> "Adds a ${Money.formatRupees(paidPaise)} income to $catName and moves the next one to ${nextRenewalLabel(next, today)}."
                else -> "Adds a ${Money.formatRupees(paidPaise)} expense to $catName and moves the next renewal to ${nextRenewalLabel(next, today)}."
            },
            style = Type.caption,
            color = Ledger.Muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        )
        }
    }

    if (showWhen) {
        WhenPickerSheet(
            initialMillis = payMillis,
            maxDate = today,
            showTime = false,
            kicker = "Pay date",
            onDismiss = { showWhen = false },
            onPicked = {
                payMillis = it
                showWhen = false
            },
        )
    }
}

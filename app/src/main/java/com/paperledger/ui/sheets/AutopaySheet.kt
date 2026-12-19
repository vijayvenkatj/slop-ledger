package com.paperledger.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperledger.core.date.Dates
import com.paperledger.core.design.Chip
import com.paperledger.core.design.ConfirmDialog
import com.paperledger.core.design.Dot
import com.paperledger.core.design.Hairline
import com.paperledger.core.design.InkButton
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LedgerSheet
import com.paperledger.core.design.LedgerToggle
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.SansFamily
import com.paperledger.core.design.Type
import com.paperledger.core.design.tap
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.model.TxnType
import com.paperledger.core.money.Money
import com.paperledger.app.LedgerActions
import java.time.LocalDate
import java.util.Locale
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.platform.LocalDensity
import com.paperledger.core.design.StepKey
import androidx.compose.foundation.shape.RoundedCornerShape
import com.paperledger.core.design.LocalToday
import java.time.LocalTime

internal fun sanitizeAmount(incoming: String): String {
    val filtered = incoming.filter { it.isDigit() || it == '.' }
    val firstDot = filtered.indexOf('.')
    val intRaw = (if (firstDot >= 0) filtered.substring(0, firstDot) else filtered).take(9)
    if (firstDot < 0) return intRaw
    val rest = filtered.substring(firstDot + 1).filter { it.isDigit() }
    val dec = rest.take(2)
    val intPart = intRaw.ifEmpty { "0" }
    return if (rest.isEmpty()) "$intPart." else "$intPart.$dec"
}

internal fun rawFromPaise(paise: Long): String {
    val rupees = paise / 100
    val rem = paise % 100
    return if (rem == 0L) rupees.toString() else "$rupees.${rem.toString().padStart(2, '0')}"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AutopaySheet(
    vm: LedgerActions,
    snapshot: LedgerSnapshot,
    editId: String?,
    initialType: TxnType = TxnType.EXPENSE,
    onMarkPaid: (String) -> Unit = {},
    onClose: () -> Unit,
    closeSignal: Int = 0,
    onDismissed: () -> Unit = onClose,
) {
    val haptics = LocalHaptics.current
    val today = LocalToday.current
    val existing = remember(editId) { editId?.let { id -> snapshot.autopays.firstOrNull { it.id == id } } }
    if (editId != null && existing == null) {
        LaunchedEffect(Unit) { onClose() }
        return
    }

    // Expense plans are bills (autopay); income plans are recurring money coming in (salary).
    var type by remember { mutableStateOf(existing?.type ?: initialType) }
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var raw by remember { mutableStateOf(existing?.let { rawFromPaise(it.amountPaise) } ?: "") }
    var categoryId by remember {
        mutableStateOf(
            existing?.categoryId ?: com.paperledger.core.domain.Categories.otherFor(existing?.type ?: initialType)
        )
    }
    fun setType(newType: TxnType) {
        if (newType == type) return
        type = newType
        categoryId = com.paperledger.core.domain.Categories.otherFor(newType)
    }
    var billingDay by remember { mutableStateOf(existing?.billingDay ?: today.dayOfMonth.coerceIn(1, 31)) }
    // When the plan repeats: 0 once, 1 monthly, 3 quarterly, 12 yearly, or any custom 2–36 months.
    var intervalMonths by remember { mutableStateOf(existing?.intervalMonths?.coerceIn(0, 60) ?: 1) }
    var customMonths by remember {
        val saved = existing?.intervalMonths ?: 1
        mutableStateOf(if (saved in CUSTOM_MIN..CUSTOM_MAX && saved !in setOf(0, 1, 3, 12)) saved else 6)
    }
    // Chips read: Once · Monthly · Quarterly · Yearly · Custom.
    val repeatChoice = when (intervalMonths) {
        0 -> 0
        1 -> 1
        3 -> 2
        12 -> 3
        else -> 4
    }
    // The next due date: kept as-is for active plans, auto-computed for new, paused or completed
    // ones (so reviving them lands in the future), and freely choosable from a calendar.
    var nextDueDate by remember {
        mutableStateOf(
            if (existing != null && !existing.paused && existing.completedAt == null) LocalDate.ofEpochDay(existing.nextDueEpochDay)
            else Dates.nextDueOnOrAfter(today, billingDay)
        )
    }
    fun nudgeDay(newDay: Int) {
        billingDay = newDay
        val candidate = Dates.dateForDay(nextDueDate.year, nextDueDate.monthValue, newDay)
        nextDueDate = if (!candidate.isBefore(today)) candidate else Dates.nextDueOnOrAfter(today, newDay)
    }
    var reminderEnabled by remember { mutableStateOf(existing?.reminderEnabled ?: true) }
    var pendingDelete by remember { mutableStateOf(false) }
    var showWhen by remember { mutableStateOf(false) }
    // Synchronous guard: a second tap before the sheet slides away must never add twice.
    var submitted by remember { mutableStateOf(false) }

    if (pendingDelete && existing != null) {
        val next = if (!existing.paused && existing.completedAt == null && existing.billingDay == billingDay) LocalDate.ofEpochDay(existing.nextDueEpochDay)
        else Dates.nextDueOnOrAfter(today, billingDay)
        val income = existing.type == TxnType.INCOME
        ConfirmDialog(
            kicker = if (income) "Delete income" else "Delete autopay",
            title = "Delete ${existing.name}?",
            body = when {
                income -> "Its past entries stay in your ledger. The next one on ${Dates.formatDayMonth(next)} will be removed."
                existing.isOneTime -> "Its past payments stay in your ledger. This one-time plan on ${Dates.formatDayMonth(next)} will be removed."
                else -> "Its past payments stay in your ledger. The next renewal on ${Dates.formatDayMonth(next)} will be removed."
            },
            confirmLabel = if (income) "Delete income" else "Delete autopay",
            onConfirm = {
                vm.deleteAutopay(existing.id) {
                    pendingDelete = false
                    onClose()
                }
            },
            onDismiss = { pendingDelete = false },
        )
    }

    val paise = Money.parseInputToPaise(raw)
    val valid = name.trim().isNotEmpty() && paise > 0
    // Track record of this plan: how often it has been paid/received, the total and the last date.
    val history = remember(existing?.id, snapshot.transactions) {
        val id = existing?.id ?: return@remember null
        val mine = snapshot.transactions.filter { it.autopayId == id }
        if (mine.isEmpty()) null
        else Triple(mine.size, mine.sumOf { it.amountPaise }, mine.maxOf { it.timestamp })
    }
    val categories = remember(snapshot.categories, type) { categoriesOfType(snapshot.categories, type) }
    val previewNext = nextDueDate

    LedgerSheet(onDismissRequest = onDismissed, closeSignal = closeSignal) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            // Expense (a bill to pay) or Income (salary, recurring money in). The labels below
            // follow the choice, so an income plan files under Salary / Refund / Other.
            SheetSegmented(
                options = listOf("Expense", "Income"),
                selectedIndex = if (type == TxnType.EXPENSE) 0 else 1,
                onSelect = { index -> setType(if (index == 0) TxnType.EXPENSE else TxnType.INCOME) },
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 2.dp, bottom = 10.dp),
            )
            Text(
                text = when {
                    existing == null && type == TxnType.INCOME -> "New income"
                    existing == null -> "New autopay"
                    type == TxnType.INCOME -> "Edit income"
                    else -> "Edit autopay"
                },
                style = Type.kvKey,
                color = Ledger.Muted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 12.dp),
            )

            // ---- name
            FormRow(label = "Name") {
                BasicTextField(
                    value = name,
                    onValueChange = { v -> if (v.length <= 60) name = v.replace("\n", " ") },
                    singleLine = true,
                    textStyle = TextStyle(
                        fontFamily = SansFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        letterSpacing = (-0.1).sp,
                        color = Ledger.Ink,
                        textAlign = TextAlign.End,
                    ),
                    cursorBrush = SolidColor(Ledger.Accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterEnd) {
                            if (name.isEmpty()) {
                                Text(if (type == TxnType.INCOME) "e.g. Salary" else "e.g. Netflix", style = Type.kvValue.copy(color = Ledger.Muted, fontWeight = FontWeight.Normal))
                            }
                            inner()
                        }
                    },
                )
            }

            // ---- amount
            FormRow(label = "Amount") {
                // Right-aligned figure with the rupee glyph seated just before the digits.
                // The field keeps a fixed width so the gutter lines up with Name and the chips;
                // the glyph follows the measured digit width so it never floats mid-row.
                var digitsWidth by remember { mutableStateOf(9.dp) }
                val density = LocalDensity.current
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    BasicTextField(
                        value = raw,
                        onValueChange = { raw = sanitizeAmount(it) },
                        singleLine = true,
                        textStyle = TextStyle(
                            fontFamily = SansFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            color = Ledger.Ink,
                            textAlign = TextAlign.End,
                            fontFeatureSettings = "tnum",
                        ),
                        cursorBrush = SolidColor(Ledger.Accent),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                        modifier = Modifier.fillMaxWidth(),
                        onTextLayout = { layout ->
                            val px = layout.getLineRight(0) - layout.getLineLeft(0)
                            val w = with(density) { px.toDp() }
                            digitsWidth = if (raw.isEmpty() || w <= 0.dp) 9.dp else w
                        },
                        decorationBox = { inner ->
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                                inner()
                                Text(
                                    "₹",
                                    style = Type.kvValue.copy(color = Ledger.Muted, fontWeight = FontWeight.Normal),
                                    modifier = Modifier
                                        .align(Alignment.CenterEnd)
                                        .offset(x = -(digitsWidth + 4.dp)),
                                )
                                if (raw.isEmpty()) {
                                    Text("0", style = Type.kvValue.copy(color = Ledger.Muted, fontWeight = FontWeight.Normal))
                                }
                            }
                        },
                    )
                }
            }

            // ---- category
            Text(
                "CATEGORY",
                style = Type.kvKey,
                modifier = Modifier.padding(top = 14.dp, bottom = 10.dp),
            )
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                categories.forEach { cat ->
                    Chip(text = cat.name, selected = cat.id == categoryId, onClick = { categoryId = cat.id })
                }
            }

            Spacer(Modifier.height(16.dp))
            // ---- how often it repeats: once, monthly (default), quarterly, yearly or a custom interval
            Text("REPEATS", style = Type.kvKey, modifier = Modifier.padding(bottom = 8.dp))
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("Once", "Monthly", "Quarterly", "Yearly", "Custom").forEachIndexed { index, label ->
                    Chip(
                        text = label,
                        selected = repeatChoice == index,
                        small = true,
                        onClick = {
                            intervalMonths = when (index) {
                                0 -> 0
                                1 -> 1
                                2 -> 3
                                3 -> 12
                                else -> customMonths
                            }
                            // A one-time plan can't be due in the past: start from today.
                            if (index == 0 && nextDueDate.isBefore(today)) nextDueDate = today
                        },
                    )
                }
            }
            if (repeatChoice == 4) {
                Spacer(Modifier.height(10.dp))
                FormRow(label = "Every") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DayKey("−") {
                            haptics.step()
                            customMonths = if (customMonths <= CUSTOM_MIN) CUSTOM_MAX else customMonths - 1
                            intervalMonths = customMonths
                        }
                        Text(
                            if (customMonths == 1) "1 month" else "$customMonths months",
                            style = Type.kvValue.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(96.dp),
                        )
                        DayKey("+") {
                            haptics.step()
                            customMonths = if (customMonths >= CUSTOM_MAX) CUSTOM_MIN else customMonths + 1
                            intervalMonths = customMonths
                        }
                    }
                }
            }
            Spacer(Modifier.height(if (repeatChoice == 4) 4.dp else 12.dp))
            // ---- renewal day (the day of the month it lands on); a one-time plan only has its date
            if (repeatChoice != 0) {
                FormRow(label = "Renewal day") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DayKey("−") {
                            haptics.step()
                            nudgeDay(if (billingDay <= 1) 31 else billingDay - 1)
                        }
                        Text(
                            Dates.ordinal(billingDay),
                            style = Type.kvValue.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(58.dp),
                        )
                        DayKey("+") {
                            haptics.step()
                            nudgeDay(if (billingDay >= 31) 1 else billingDay + 1)
                        }
                    }
                }
            }
            val nextYearSuffix = if (previewNext.year != today.year) " ${previewNext.year}" else ""
            val shorterNote = if (repeatChoice != 0 && billingDay >= 29) " · shorter months use the last day" else ""
            // Tapping the next due date opens a calendar: any custom date from today onward.
            Text(
                text = "Next due ${Dates.formatDayMonth(previewNext)}$nextYearSuffix$shorterNote ›",
                style = Type.italic.copy(fontSize = 13.5.sp, lineHeight = 19.sp, color = Ledger.Accent),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .tap {
                        haptics.select()
                        showWhen = true
                    }
                    .padding(top = 8.dp, bottom = 4.dp, start = 2.dp, end = 6.dp),
            )
            if (existing != null) {
                val verb = if (existing.type == TxnType.INCOME) "Received" else "Paid"
                val completedAt = existing.completedAt
                val historyText = when {
                    history != null -> "${verb} ${history.first}× · ${Money.formatRupees(history.second)} · last ${Dates.formatShortDate(history.third, today)}"
                    completedAt != null -> "Completed ${Dates.formatShortDate(completedAt, today)}"
                    else -> "$verb never yet"
                }
                Text(
                    text = historyText,
                    style = Type.caption.copy(fontSize = 13.sp),
                    color = Ledger.Muted,
                    modifier = Modifier.padding(top = 2.dp, bottom = 2.dp),
                )
            }

            Spacer(Modifier.height(10.dp))
            Hairline()
            Row(
                Modifier.fillMaxWidth().padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Reminder", style = Type.body)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        when {
                            intervalMonths <= 0 -> "the day before this date"
                            type == TxnType.INCOME -> "the day before each expected date"
                            else -> "the day before each renewal"
                        },
                        style = Type.caption,
                    )
                }
                Spacer(Modifier.width(12.dp))
                LedgerToggle(checked = reminderEnabled, onChange = { reminderEnabled = it })
            }
            Hairline()

            // A saved plan can always be marked paid/received from here — even days before it is
            // due, when the row's quick pill isn't showing yet. Completed one-time plans have no
            // payment left to make.
            if (existing != null && existing.completedAt == null && !submitted) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = if (existing.type == TxnType.INCOME) "Mark received…" else "Mark paid…",
                        style = Type.italic.copy(fontSize = 14.sp, color = Ledger.Accent),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .tap {
                                haptics.select()
                                onMarkPaid(existing.id)
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
            }
            InkButton(
                text = when {
                    submitted -> "Saving…"
                    existing == null && type == TxnType.INCOME -> "Add income"
                    existing == null -> "Add autopay"
                    else -> "Save changes"
                },
                enabled = valid && !submitted,
                height = 52.dp,
                modifier = Modifier.padding(top = if (existing != null) 6.dp else 16.dp),
                onClick = {
                    if (submitted) return@InkButton
                    submitted = true
                    vm.saveAutopay(
                        editId = existing?.id,
                        name = name,
                        amountPaise = paise,
                        categoryId = categoryId,
                        billingDay = billingDay,
                        reminderEnabled = reminderEnabled,
                        type = type,
                        intervalMonths = intervalMonths,
                        nextDue = nextDueDate,
                        onSaved = onClose,
                    )
                },
            )

            if (existing != null) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 16.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (existing.completedAt == null) {
                        Text(
                            text = if (existing.paused) "Resume plan" else "Pause plan",
                            style = Type.italic.copy(fontSize = 14.sp, color = Ledger.Ink),
                            modifier = Modifier
                                .tap {
                                    haptics.select()
                                    vm.setAutopayPaused(existing.id, !existing.paused, onDone = onClose)
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                        )
                        Dot(Ledger.LinkDot, 3.dp, Modifier.padding(horizontal = 6.dp))
                    }
                    Text(
                        text = if (existing.type == TxnType.INCOME) "Delete income" else "Delete autopay",
                        style = Type.italic.copy(fontSize = 14.sp, color = Ledger.Accent),
                        modifier = Modifier
                            .tap {
                                haptics.reject()
                                pendingDelete = true
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }

    if (showWhen) {
        WhenPickerSheet(
            initialMillis = Dates.millisOf(nextDueDate, LocalTime.NOON),
            maxDate = today.plusYears(5),
            minDate = today,
            showTime = false,
            kicker = "Next due",
            onDismiss = { showWhen = false },
            onPicked = { millis ->
                val picked = Dates.dateOfMillis(millis)
                nextDueDate = if (picked.isBefore(today)) today else picked
                billingDay = nextDueDate.dayOfMonth.coerceIn(1, 31)
                showWhen = false
            },
        )
    }
}

/** Bounds for the "Custom" repeat interval. */
private const val CUSTOM_MIN = 2
private const val CUSTOM_MAX = 36

@Composable
private fun FormRow(label: String, modifier: Modifier = Modifier, value: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().defaultMinSize(minHeight = 45.dp).padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label.uppercase(Locale.ROOT), style = Type.kvKey)
            Spacer(Modifier.width(16.dp))
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End) {
                value()
            }
        }
        Hairline()
    }
}

@Composable
private fun DayKey(symbol: String, onClick: () -> Unit) {
    StepKey(symbol = symbol, onClick = onClick)
}

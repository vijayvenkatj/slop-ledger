package com.paperledger.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.paperledger.app.LedgerActions
import com.paperledger.app.LedgerStore
import com.paperledger.app.TodayClock
import com.paperledger.core.date.Dates
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.Type
import com.paperledger.core.designsystem.components.ChipPicker
import com.paperledger.core.designsystem.components.ConfirmDialog
import com.paperledger.core.designsystem.components.Label
import com.paperledger.core.designsystem.components.LedgerSheet
import com.paperledger.core.designsystem.components.LedgerTextField
import com.paperledger.core.designsystem.components.LedgerToggle
import com.paperledger.core.designsystem.components.MetaField
import com.paperledger.core.designsystem.components.PrimaryButton
import com.paperledger.core.designsystem.components.SegmentedControl
import com.paperledger.core.designsystem.components.StepArrows
import com.paperledger.core.designsystem.components.TextLink
import com.paperledger.core.domain.Categories
import com.paperledger.core.model.Autopay
import com.paperledger.core.model.Category
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.model.TxnType
import com.paperledger.core.money.Money
import com.paperledger.ui.LocalSheets
import com.paperledger.ui.ledgerViewModel
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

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

@Immutable
data class AutopaySheetUiState(
    val today: LocalDate,
    val existing: Autopay?,
    val expenseCategories: List<Category>,
    val incomeCategories: List<Category>,
    val historyCount: Int?,
    val historyTotalPaise: Long?,
    val historyLastLabel: String?,
    val completedLabel: String?,
    val missing: Boolean,
)

class AutopaySheetViewModel(
    store: LedgerStore,
    clock: TodayClock,
    private val actions: LedgerActions,
    private val editId: String?,
) : ViewModel() {

    val state: StateFlow<AutopaySheetUiState?> =
        combine(
            store.snapshot.filterNotNull(),
            clock.today,
        ) { snapshot, today ->
            autopaySheetUiState(snapshot, editId, today, clock.zone)
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun saveAutopay(
        editId: String?,
        name: String,
        amountPaise: Long,
        categoryId: String,
        billingDay: Int,
        reminderEnabled: Boolean,
        type: TxnType,
        intervalMonths: Int,
        nextDue: LocalDate,
        onSaved: () -> Unit,
    ) {
        actions.saveAutopay(
            editId = editId,
            name = name,
            amountPaise = amountPaise,
            categoryId = categoryId,
            billingDay = billingDay,
            reminderEnabled = reminderEnabled,
            type = type,
            intervalMonths = intervalMonths,
            nextDue = nextDue,
            onSaved = onSaved,
        )
    }

    fun deleteAutopay(autopayId: String, onDeleted: () -> Unit) {
        actions.deleteAutopay(autopayId, onDeleted)
    }

    fun setPaused(autopayId: String, paused: Boolean, onDone: () -> Unit) {
        actions.setAutopayPaused(autopayId, paused, onDone)
    }

    fun skipAutopay(autopayId: String) {
        actions.skipAutopay(autopayId)
    }
}

private fun autopaySheetUiState(
    snapshot: LedgerSnapshot,
    editId: String?,
    today: LocalDate,
    zone: ZoneId,
): AutopaySheetUiState {
    val existing = editId?.let { id -> snapshot.autopays.firstOrNull { it.id == id } }
    val history = existing?.let { plan ->
        val mine = snapshot.transactions.filter { it.autopayId == plan.id }
        if (mine.isEmpty()) null
        else Triple(mine.size, mine.sumOf { it.amountPaise }, mine.maxOf { it.timestamp })
    }
    return AutopaySheetUiState(
        today = today,
        existing = existing,
        expenseCategories = categoriesFor(snapshot.categories, TxnType.EXPENSE),
        incomeCategories = categoriesFor(snapshot.categories, TxnType.INCOME),
        historyCount = history?.first,
        historyTotalPaise = history?.second,
        historyLastLabel = history?.third?.let { Dates.formatShortDate(it, today, zone) },
        completedLabel = existing?.completedAt?.let { Dates.formatShortDate(it, today, zone) },
        missing = editId != null && existing == null,
    )
}

private fun categoriesFor(categories: List<Category>, type: TxnType): List<Category> =
    categories.filter { it.type == type }
        .sortedWith(compareBy({ it.id == Categories.otherFor(type) }, { it.sortOrder }))

private const val CUSTOM_MIN = 2
private const val CUSTOM_MAX = 36

@Composable
fun AutopaySheet(
    editId: String?,
    initialType: TxnType,
    onClose: () -> Unit,
    closeSignal: Int = 0,
    onDismissed: () -> Unit = onClose,
) {
    val viewModel = ledgerViewModel(
        key = "autopay-sheet-${editId ?: "new"}-${initialType.key}",
    ) { container ->
        AutopaySheetViewModel(container.store, container.clock, container.actions, editId)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val current = state ?: return
    LaunchedEffect(current.missing) {
        if (current.missing) onClose()
    }
    if (current.missing) return
    val haptics = LocalHaptics.current
    val sheets = LocalSheets.current
    val today = current.today
    val existing = current.existing

    var type by remember(existing?.id, initialType) {
        mutableStateOf(existing?.type ?: initialType)
    }
    var name by remember(existing?.id) { mutableStateOf(existing?.name ?: "") }
    var raw by remember(existing?.id) {
        mutableStateOf(existing?.let { rawFromPaise(it.amountPaise) } ?: "")
    }
    var categoryId by remember(existing?.id) {
        mutableStateOf(existing?.categoryId ?: Categories.otherFor(existing?.type ?: initialType))
    }
    var nameTouched by remember { mutableStateOf(false) }
    var amountTouched by remember { mutableStateOf(false) }
    var billingDay by remember(existing?.id) {
        mutableStateOf(existing?.billingDay ?: today.dayOfMonth.coerceIn(1, 31))
    }
    var intervalMonths by remember(existing?.id) {
        mutableStateOf(existing?.intervalMonths?.coerceIn(0, 60) ?: 1)
    }
    var customMonths by remember(existing?.id) {
        val saved = existing?.intervalMonths ?: 1
        mutableStateOf(if (saved in CUSTOM_MIN..CUSTOM_MAX && saved !in setOf(0, 1, 3, 12)) saved else 6)
    }
    val repeatChoice = when (intervalMonths) {
        0 -> 0
        1 -> 1
        3 -> 2
        12 -> 3
        else -> 4
    }
    var nextDueDate by remember(existing?.id) {
        mutableStateOf(
            if (existing != null && !existing.paused && existing.completedAt == null) {
                LocalDate.ofEpochDay(existing.nextDueEpochDay)
            } else {
                Dates.nextDueOnOrAfter(today, billingDay)
            },
        )
    }
    var reminderEnabled by remember(existing?.id) {
        mutableStateOf(existing?.reminderEnabled ?: true)
    }
    var pendingDelete by remember { mutableStateOf(false) }
    var showWhen by remember { mutableStateOf(false) }
    var submitted by remember { mutableStateOf(false) }

    fun setType(newType: TxnType) {
        if (newType == type) return
        type = newType
        categoryId = Categories.otherFor(newType)
    }

    fun nudgeDay(newDay: Int) {
        billingDay = newDay
        val candidate = Dates.dateForDay(nextDueDate.year, nextDueDate.monthValue, newDay)
        nextDueDate = if (!candidate.isBefore(today)) candidate else Dates.nextDueOnOrAfter(today, newDay)
    }

    fun stepCustomMonths(delta: Int) {
        customMonths = if (delta < 0) {
            if (customMonths <= CUSTOM_MIN) CUSTOM_MAX else customMonths - 1
        } else {
            if (customMonths >= CUSTOM_MAX) CUSTOM_MIN else customMonths + 1
        }
        intervalMonths = customMonths
    }

    if (pendingDelete && existing != null) {
        val next = if (!existing.paused && existing.completedAt == null && existing.billingDay == billingDay) {
            LocalDate.ofEpochDay(existing.nextDueEpochDay)
        } else {
            Dates.nextDueOnOrAfter(today, billingDay)
        }
        val income = existing.type == TxnType.INCOME
        ConfirmDialog(
            title = "Delete ${existing.name}?",
            body = when {
                income -> "Its past entries stay in your ledger. The next one on ${Dates.formatDayMonth(next)} will be removed."
                existing.isOneTime -> "Its past payments stay in your ledger. This one-time plan on ${Dates.formatDayMonth(next)} will be removed."
                else -> "Its past payments stay in your ledger. The next renewal on ${Dates.formatDayMonth(next)} will be removed."
            },
            confirmLabel = if (income) "Delete income" else "Delete autopay",
            onConfirm = {
                viewModel.deleteAutopay(existing.id) {
                    pendingDelete = false
                    onClose()
                }
            },
            onDismiss = { pendingDelete = false },
            kicker = if (income) "Delete income" else "Delete autopay",
        )
    }

    val paise = Money.parseInputToPaise(raw)
    val valid = name.trim().isNotEmpty() && paise > 0
    val categoryOptions = if (type == TxnType.INCOME) current.incomeCategories else current.expenseCategories
    val selectedCategory = categoryOptions.firstOrNull { it.id == categoryId } ?: categoryOptions.firstOrNull()
    val repeatOptions = remember { listOf("Once", "Monthly", "Quarterly", "Yearly", "Custom") }
    val sheetTitle = when {
        existing == null && type == TxnType.INCOME -> "Add income"
        existing == null -> "Add an autopay"
        else -> "Edit plan"
    }
    val reminderSummary = when {
        intervalMonths <= 0 -> "This date"
        type == TxnType.INCOME -> "Expected date"
        else -> "The day before each renewal"
    }
    val nextDueText = "${nextDueDate.dayOfMonth} ${Dates.monthShort(nextDueDate.monthValue)} ${nextDueDate.year}"

    LedgerSheet(
        onDismissRequest = onDismissed,
        closeSignal = closeSignal,
        title = sheetTitle,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            if (existing == null) {
                SegmentedControl(
                    options = listOf("Expense", "Income"),
                    selectedIndex = if (type == TxnType.EXPENSE) 0 else 1,
                    onSelect = { index -> setType(if (index == 0) TxnType.EXPENSE else TxnType.INCOME) },
                    modifier = Modifier.padding(top = 2.dp, bottom = 12.dp),
                )
            }
            LedgerTextField(
                value = name,
                onValueChange = { incoming ->
                    nameTouched = true
                    if (incoming.length <= 60) name = incoming.replace("\n", " ")
                },
                modifier = Modifier.fillMaxWidth(),
                label = "Name",
                placeholder = if (type == TxnType.INCOME) "Salary" else "Netflix",
                error = if (nameTouched && name.trim().isEmpty()) "Give this plan a name." else null,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            )
            Spacer(Modifier.height(12.dp))
            LedgerTextField(
                value = "₹$raw",
                onValueChange = { incoming ->
                    amountTouched = true
                    raw = sanitizeAmount(incoming)
                },
                modifier = Modifier.fillMaxWidth(),
                label = "Amount",
                placeholder = "₹0",
                error = if (amountTouched && paise <= 0) "Add an amount." else null,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done,
                ),
            )
            Spacer(Modifier.height(12.dp))
            Label(text = "Category")
            Spacer(Modifier.height(6.dp))
            ChipPicker(
                options = categoryOptions,
                selected = selectedCategory,
                label = { it.name },
                onSelect = { category -> categoryId = category.id },
                small = true,
            )
            Spacer(Modifier.height(14.dp))
            Label(text = "Repeats")
            Spacer(Modifier.height(8.dp))
            ChipPicker(
                options = repeatOptions,
                selected = repeatOptions[repeatChoice],
                label = { it },
                onSelect = { choice ->
                    val index = repeatOptions.indexOf(choice)
                    intervalMonths = when (index) {
                        0 -> 0
                        1 -> 1
                        2 -> 3
                        3 -> 12
                        else -> customMonths
                    }
                    if (index == 0 && nextDueDate.isBefore(today)) nextDueDate = today
                },
                small = true,
            )
            if (repeatChoice == 4) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Every $customMonths months",
                        style = Type.body.copy(
                            fontSize = 13.5.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = Ledger.Ink,
                    )
                    StepArrows(
                        onPrevious = { stepCustomMonths(-1) },
                        onNext = { stepCustomMonths(1) },
                        previousLabel = "Fewer months",
                        nextLabel = "More months",
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            MetaField(
                label = "Next due",
                value = nextDueText,
                onClick = { showWhen = true },
                modifier = Modifier.fillMaxWidth(),
            )
            if (repeatChoice != 0) {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Renews on day $billingDay",
                        style = Type.body.copy(
                            fontSize = 13.5.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = Ledger.Ink,
                    )
                    StepArrows(
                        onPrevious = { nudgeDay(if (billingDay <= 1) 31 else billingDay - 1) },
                        onNext = { nudgeDay(if (billingDay >= 31) 1 else billingDay + 1) },
                        previousLabel = "Previous day",
                        nextLabel = "Next day",
                    )
                }
                if (billingDay >= 29) {
                    Text(
                        text = "Shorter months use the last day.",
                        style = Type.caption,
                        color = Ledger.Muted,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Remind me",
                        style = Type.bodyStrong,
                        color = Ledger.Ink,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = reminderSummary,
                        style = Type.meta.copy(fontSize = 12.sp, lineHeight = 16.sp),
                        color = Ledger.Muted,
                    )
                }
                Spacer(Modifier.width(12.dp))
                LedgerToggle(
                    checked = reminderEnabled,
                    onCheckedChange = { reminderEnabled = it },
                    contentDescription = "Remind me",
                )
            }
            Spacer(Modifier.height(12.dp))
            if (existing != null) {
                val verb = if (existing.type == TxnType.INCOME) "Received" else "Paid"
                val historyText = remember(
                    existing.id,
                    existing.completedAt,
                    current.historyCount,
                    current.historyTotalPaise,
                    current.historyLastLabel,
                    current.completedLabel,
                ) {
                    buildAnnotatedString {
                        val strong = SpanStyle(color = Ledger.Ink, fontWeight = FontWeight.Medium)
                        when {
                            current.historyCount != null && current.historyTotalPaise != null && current.historyLastLabel != null -> {
                                append(verb)
                                append(" ")
                                withStyle(strong) { append("${current.historyCount}×") }
                                append(" · ")
                                withStyle(strong) { append(Money.formatRupees(current.historyTotalPaise)) }
                                append(" · last ")
                                withStyle(strong) { append(current.historyLastLabel) }
                            }
                            existing.completedAt != null -> {
                                append("Completed ")
                                withStyle(strong) { append(current.completedLabel ?: "") }
                            }
                            else -> append("$verb never yet")
                        }
                    }
                }
                Text(
                    text = historyText,
                    style = Type.meta,
                    color = Ledger.Muted,
                )
                if (existing.completedAt == null && !submitted) {
                    Spacer(Modifier.height(2.dp))
                    TextLink(
                        text = if (existing.type == TxnType.INCOME) "Mark received…" else "Mark paid…",
                        onClick = { sheets.openMarkPaid(existing.id) },
                    )
                }
                Spacer(Modifier.height(12.dp))
            }
            Spacer(Modifier.height(4.dp))
            PrimaryButton(
                text = when {
                    submitted -> "Saving…"
                    existing == null && type == TxnType.INCOME -> "Save income"
                    existing == null -> "Save autopay"
                    else -> "Save changes"
                },
                onClick = {
                    if (submitted) return@PrimaryButton
                    submitted = true
                    viewModel.saveAutopay(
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
                enabled = valid && !submitted,
                modifier = Modifier.fillMaxWidth(),
            )
            if (existing != null) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (existing.completedAt == null) {
                        TextLink(
                            text = if (existing.paused) "Resume" else "Pause",
                            onClick = {
                                viewModel.setPaused(existing.id, !existing.paused, onDone = onClose)
                            },
                        )
                        Spacer(Modifier.width(20.dp))
                        if (!existing.paused) {
                            TextLink(
                                text = "Skip",
                                onClick = {
                                    viewModel.skipAutopay(existing.id)
                                    onClose()
                                },
                            )
                            Spacer(Modifier.width(20.dp))
                        }
                    }
                    TextLink(
                        text = "Delete",
                        onClick = {
                            haptics.reject()
                            pendingDelete = true
                        },
                        destructive = true,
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

package com.paperledger.ui.sheets

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.paperledger.app.LedgerActions
import com.paperledger.app.LedgerStore
import com.paperledger.app.TodayClock
import com.paperledger.core.date.Dates
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.Type
import com.paperledger.core.designsystem.components.ChipPicker
import com.paperledger.core.designsystem.components.Label
import com.paperledger.core.designsystem.components.LedgerSheet
import com.paperledger.core.designsystem.components.LedgerTextField
import com.paperledger.core.designsystem.components.MetaField
import com.paperledger.core.designsystem.components.PrimaryButton
import com.paperledger.core.domain.Categories
import com.paperledger.core.model.Autopay
import com.paperledger.core.model.Category
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.model.TxnType
import com.paperledger.core.money.Money
import com.paperledger.ui.ledgerViewModel
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

@Immutable
data class MarkPaidSheetUiState(
    val today: LocalDate,
    val plan: Autopay?,
    val categories: List<Category>,
    val contextMeta: String,
    val nextRenewalLabel: String,
    val missing: Boolean,
)

class MarkPaidSheetViewModel(
    store: LedgerStore,
    clock: TodayClock,
    private val actions: LedgerActions,
    private val autopayId: String,
) : ViewModel() {

    val state: StateFlow<MarkPaidSheetUiState?> =
        combine(
            store.snapshot.filterNotNull(),
            clock.today,
        ) { snapshot, today ->
            markPaidSheetUiState(snapshot, autopayId, today)
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun markPaid(
        autopayId: String,
        categoryId: String,
        note: String,
        payTimestamp: Long,
        amountPaise: Long,
        onDone: () -> Unit,
    ) {
        actions.markPaid(
            autopayId = autopayId,
            categoryId = categoryId,
            note = note,
            payTimestamp = payTimestamp,
            amountPaise = amountPaise,
            onDone = onDone,
        )
    }
}

private fun markPaidSheetUiState(
    snapshot: LedgerSnapshot,
    autopayId: String,
    today: LocalDate,
): MarkPaidSheetUiState {
    val plan = snapshot.autopays.firstOrNull { it.id == autopayId }
    val missing = plan == null || plan.paused
    val due = plan?.let { LocalDate.ofEpochDay(it.nextDueEpochDay) }
    val next = plan?.let { p ->
        Dates.nextDueAfterHandled(due ?: today, p.billingDay, today, p.intervalMonths)
    }
    val contextMeta = if (plan == null || due == null) {
        ""
    } else {
        val short = Dates.formatShort(due, today)
        val month = Dates.monthName(due.monthValue)
        when {
            plan.isOneTime -> "Due $short"
            plan.type == TxnType.INCOME -> "Due $short · $month income"
            else -> "Due $short · $month renewal"
        }
    }
    val categories = if (plan == null) {
        emptyList()
    } else {
        snapshot.categories
            .filter { it.type == plan.type }
            .sortedWith(compareBy({ it.id == Categories.otherFor(plan.type) }, { it.sortOrder }))
    }
    val nextLabel = next?.let { Dates.formatDayMonth(it) } ?: ""
    return MarkPaidSheetUiState(
        today = today,
        plan = plan,
        categories = categories,
        contextMeta = contextMeta,
        nextRenewalLabel = nextLabel,
        missing = missing,
    )
}

@Composable
fun MarkPaidSheet(
    autopayId: String,
    onClose: () -> Unit,
    closeSignal: Int = 0,
    onDismissed: () -> Unit = onClose,
) {
    val viewModel = ledgerViewModel(key = "mark-paid-$autopayId") { container ->
        MarkPaidSheetViewModel(container.store, container.clock, container.actions, autopayId)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val current = state ?: return
    LaunchedEffect(current.missing) {
        if (current.missing) onClose()
    }
    if (current.missing) return
    val plan = current.plan ?: return
    val today = current.today
    val income = plan.type == TxnType.INCOME
    val title = if (income) "Mark received" else "Mark paid"

    var categoryId by remember(plan.id) { mutableStateOf(plan.categoryId) }
    var payMillis by remember(plan.id) { mutableStateOf(System.currentTimeMillis()) }
    var note by remember(plan.id) { mutableStateOf("") }
    var amountDraft by remember(plan.id) { mutableStateOf(rawFromPaise(plan.amountPaise)) }
    var amountTouched by remember { mutableStateOf(false) }
    var showWhen by remember { mutableStateOf(false) }
    var submitted by remember { mutableStateOf(false) }

    val parsedAmount = Money.parseInputToPaise(amountDraft)
    val amountOk = parsedAmount > 0
    val paidPaise = if (amountOk) parsedAmount else plan.amountPaise
    val selectedCategory = current.categories.firstOrNull { it.id == categoryId }
        ?: current.categories.firstOrNull()
    val catName = selectedCategory?.name ?: "Other"
    val payDate = Dates.dateOfMillis(payMillis)
    val payDateLabel = if (payDate == today) {
        "Today, ${Dates.formatShort(payDate, today)}"
    } else {
        Dates.formatShort(payDate, today)
    }
    val caption = when {
        plan.isOneTime -> "Adds a ${Money.formatRupees(paidPaise)} ${if (income) "income" else "expense"} to $catName and marks this one-time plan done."
        income -> "Adds a ${Money.formatRupees(paidPaise)} income to $catName and moves the next one to ${current.nextRenewalLabel}."
        else -> "Adds a ${Money.formatRupees(paidPaise)} expense to $catName and moves the next renewal to ${current.nextRenewalLabel}."
    }

    LedgerSheet(
        onDismissRequest = onDismissed,
        closeSignal = closeSignal,
        title = title,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            if (plan.isOneTime) {
                Label(text = "One-time plan")
                Spacer(Modifier.height(4.dp))
            }
            Text(
                text = plan.name,
                style = Type.sectionTitle,
                color = Ledger.Ink,
                maxLines = 1,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = current.contextMeta,
                style = Type.meta,
                color = Ledger.Muted,
            )
            Spacer(Modifier.height(14.dp))
            LedgerTextField(
                value = "₹$amountDraft",
                onValueChange = { incoming ->
                    amountTouched = true
                    amountDraft = sanitizeAmount(incoming)
                },
                modifier = Modifier.fillMaxWidth(),
                label = "Amount",
                placeholder = "₹0",
                error = if (amountTouched && !amountOk) "Add an amount." else null,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done,
                ),
            )
            Spacer(Modifier.height(14.dp))
            ChipPicker(
                options = current.categories,
                selected = selectedCategory,
                label = { it.name },
                onSelect = { category -> categoryId = category.id },
                small = true,
            )
            Spacer(Modifier.height(12.dp))
            MetaField(
                label = "When",
                value = payDateLabel,
                onClick = { showWhen = true },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            LedgerTextField(
                value = note,
                onValueChange = { incoming ->
                    if (incoming.length <= 200) note = incoming.replace("\n", " ")
                },
                modifier = Modifier.fillMaxWidth(),
                label = "Note",
                placeholder = "Add a note (optional)",
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = caption,
                style = Type.meta,
                color = Ledger.Muted,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(16.dp))
            PrimaryButton(
                text = when {
                    submitted -> if (income) "Marking received…" else "Marking paid…"
                    income -> "Mark received"
                    else -> "Mark paid"
                },
                onClick = {
                    if (submitted) return@PrimaryButton
                    submitted = true
                    viewModel.markPaid(
                        autopayId = plan.id,
                        categoryId = categoryId,
                        note = note.trim().take(200),
                        payTimestamp = payMillis,
                        amountPaise = paidPaise,
                        onDone = onClose,
                    )
                },
                enabled = !submitted && amountOk,
                modifier = Modifier.fillMaxWidth(),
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
            onPicked = { millis ->
                payMillis = millis
                showWhen = false
            },
        )
    }
}

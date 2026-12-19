package com.paperledger.ui.sheets

import kotlinx.coroutines.delay
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.paperledger.app.LedgerActions
import com.paperledger.app.LedgerStore
import com.paperledger.app.TodayClock
import com.paperledger.core.data.LedgerSettings
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.Type
import com.paperledger.core.designsystem.components.LedgerSheet
import com.paperledger.core.designsystem.components.LedgerTextField
import com.paperledger.core.designsystem.components.PrimaryButton
import com.paperledger.core.designsystem.components.TextLink
import com.paperledger.core.domain.MonthMath
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.model.TxnType
import com.paperledger.core.money.Money
import com.paperledger.ui.ledgerViewModel
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

@Immutable
data class BudgetSheetUiState(
    val categoryId: String?,
    val title: String,
    val subtitle: String,
    val spentLine: String,
    val existingPaise: Long,
)

internal fun budgetSheetUiState(
    snapshot: LedgerSnapshot,
    settings: LedgerSettings,
    today: LocalDate,
    zone: ZoneId,
    categoryId: String?,
): BudgetSheetUiState {
    val name = categoryId?.let { id -> snapshot.categories.firstOrNull { it.id == id }?.name } ?: "Other"
    val existing = if (categoryId == null) {
        settings.monthlyBudgetPaise
    } else {
        settings.categoryBudgets[categoryId] ?: 0L
    }
    val range = MonthMath.monthRange(YearMonth.from(today), zone)
    val spent = snapshot.transactions
        .filter {
            it.type == TxnType.EXPENSE && it.timestamp in range &&
                (categoryId == null || it.categoryId == categoryId)
        }
        .sumOf { it.amountPaise }
    val spentLine = when {
        spent > 0L && categoryId == null -> "You've spent ${Money.formatRupees(spent)} this month so far."
        spent > 0L -> "You've spent ${Money.formatRupees(spent)} on $name this month so far."
        else -> "Nothing spent here yet this month."
    }
    return BudgetSheetUiState(
        categoryId = categoryId,
        title = if (categoryId == null) "Monthly budget" else "$name budget",
        subtitle = if (categoryId == null) "A ceiling for the month." else "A ceiling for $name.",
        spentLine = spentLine,
        existingPaise = existing,
    )
}

class BudgetSheetViewModel(
    store: LedgerStore,
    clock: TodayClock,
    private val actions: LedgerActions,
    private val categoryId: String?,
) : ViewModel() {

    val state: StateFlow<BudgetSheetUiState?> =
        combine(
            store.snapshot.filterNotNull(),
            store.settings,
            clock.today,
        ) { snapshot, settings, today ->
            budgetSheetUiState(snapshot, settings, today, clock.zone, categoryId)
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setBudget(paise: Long) {
        if (categoryId == null) {
            actions.setMonthlyBudget(paise)
        } else {
            actions.setCategoryBudget(categoryId, paise)
        }
    }
}

@Composable
fun BudgetSheet(
    categoryId: String?,
    onClose: () -> Unit,
    closeSignal: Int = 0,
    onDismissed: () -> Unit = onClose,
) {
    val viewModel = ledgerViewModel(key = "budget-sheet-${categoryId ?: "overall"}") {
        BudgetSheetViewModel(it.store, it.clock, it.actions, categoryId)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val current = state ?: return
    BudgetSheetContent(
        state = current,
        viewModel = viewModel,
        onClose = onClose,
        closeSignal = closeSignal,
        onDismissed = onDismissed,
    )
}

@Composable
private fun BudgetSheetContent(
    state: BudgetSheetUiState,
    viewModel: BudgetSheetViewModel,
    onClose: () -> Unit,
    closeSignal: Int,
    onDismissed: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var raw by remember(state.existingPaise) {
        mutableStateOf(if (state.existingPaise > 0L) rawFromPaise(state.existingPaise) else "")
    }
    var submitted by remember { mutableStateOf(false) }
    val paise = Money.parseInputToPaise(raw)
    val hasExisting = state.existingPaise > 0L

    fun submit() {
        if (submitted || paise <= 0L) return
        submitted = true
        keyboard?.hide()
        focusManager.clearFocus()
        viewModel.setBudget(paise)
        onClose()
    }

    fun remove() {
        if (submitted) return
        submitted = true
        keyboard?.hide()
        focusManager.clearFocus()
        viewModel.setBudget(0L)
        onClose()
    }

    val amountFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(220)
        runCatching { amountFocus.requestFocus() }
    }
    LedgerSheet(
        title = state.title,
        onDismissRequest = onDismissed,
        closeSignal = closeSignal,
        footer = {
            PrimaryButton(
                text = if (hasExisting) "Save budget" else "Set budget",
                enabled = paise > 0L && !submitted,
                onClick = { submit() },
            )
            if (hasExisting) {
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    TextLink(
                        text = "Remove budget",
                        onClick = { remove() },
                        destructive = true,
                    )
                }
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                text = state.subtitle,
                style = Type.meta,
                color = Ledger.Muted,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = state.spentLine,
                style = Type.meta,
                color = Ledger.Muted,
            )
            Spacer(Modifier.height(16.dp))
            LedgerTextField(
                value = "₹$raw",
                onValueChange = { incoming -> raw = sanitizeAmount(incoming) },
                modifier = Modifier.fillMaxWidth(),
                focusRequester = amountFocus,
                label = "Amount",
                placeholder = "₹0",
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { submit() }),
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Per calendar month, expenses only. Optional — remove it any time.",
                style = Type.caption,
                color = Ledger.Muted,
            )
            Spacer(Modifier.height(4.dp))
        }
    }
}

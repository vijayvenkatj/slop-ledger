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
import com.paperledger.core.data.LedgerSettings
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.Type
import com.paperledger.core.designsystem.components.LedgerSheet
import com.paperledger.core.designsystem.components.LedgerTextField
import com.paperledger.core.designsystem.components.PrimaryButton
import com.paperledger.core.designsystem.components.TextLink
import com.paperledger.core.money.Money
import com.paperledger.ui.ledgerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@Immutable
data class SavingsTargetSheetUiState(
    val existingPaise: Long,
)

internal fun savingsTargetSheetUiState(settings: LedgerSettings): SavingsTargetSheetUiState =
    SavingsTargetSheetUiState(existingPaise = settings.monthlySavingsTargetPaise)

class SavingsTargetSheetViewModel(
    store: LedgerStore,
    private val actions: LedgerActions,
) : ViewModel() {

    val state: StateFlow<SavingsTargetSheetUiState?> = store.settings
        .map { settings -> savingsTargetSheetUiState(settings) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setTarget(paise: Long) {
        actions.setSavingsTarget(paise)
    }
}

@Composable
fun SavingsTargetSheet(
    onClose: () -> Unit,
    closeSignal: Int = 0,
    onDismissed: () -> Unit = onClose,
) {
    val viewModel = ledgerViewModel(key = "savings-target-sheet") {
        SavingsTargetSheetViewModel(it.store, it.actions)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val current = state ?: return
    SavingsTargetSheetContent(
        state = current,
        viewModel = viewModel,
        onClose = onClose,
        closeSignal = closeSignal,
        onDismissed = onDismissed,
    )
}

@Composable
private fun SavingsTargetSheetContent(
    state: SavingsTargetSheetUiState,
    viewModel: SavingsTargetSheetViewModel,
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
        viewModel.setTarget(paise)
        onClose()
    }

    fun remove() {
        if (submitted) return
        submitted = true
        keyboard?.hide()
        focusManager.clearFocus()
        viewModel.setTarget(0L)
        onClose()
    }

    val amountFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(220)
        runCatching { amountFocus.requestFocus() }
    }
    LedgerSheet(
        title = "A little to keep.",
        onDismissRequest = onDismissed,
        closeSignal = closeSignal,
        footer = {
            PrimaryButton(
                text = if (hasExisting) "Save target" else "Set target",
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
                        text = "Remove target",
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
                text = "An optional monthly goal for what stays after expenses.",
                style = Type.meta,
                color = Ledger.Muted,
            )
            Spacer(Modifier.height(16.dp))
            LedgerTextField(
                value = "₹$raw",
                onValueChange = { incoming -> raw = sanitizeAmount(incoming) },
                modifier = Modifier.fillMaxWidth(),
                focusRequester = amountFocus,
                label = "Savings target",
                placeholder = "₹0",
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { submit() }),
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Per calendar month: income minus expenses. Optional — remove it any time.",
                style = Type.caption,
                color = Ledger.Muted,
            )
            Spacer(Modifier.height(4.dp))
        }
    }
}

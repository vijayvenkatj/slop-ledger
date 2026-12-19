package com.paperledger.ui.sheets

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.paperledger.app.LedgerActions
import com.paperledger.app.LedgerStore
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.Type
import com.paperledger.core.designsystem.components.ChipPicker
import com.paperledger.core.designsystem.components.Label
import com.paperledger.core.designsystem.components.LedgerSheet
import com.paperledger.core.designsystem.components.LedgerTextField
import com.paperledger.core.designsystem.components.PrimaryButton
import com.paperledger.core.designsystem.components.TextLink
import com.paperledger.core.domain.Categories
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.model.MerchantRule
import com.paperledger.core.model.TxnType
import com.paperledger.core.model.merchantKey
import com.paperledger.ui.ledgerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@Immutable
private data class RuleCategoryOption(
    val id: String,
    val name: String,
)

@Immutable
private data class RuleSheetUiState(
    val existing: MerchantRule?,
    val categories: List<RuleCategoryOption>,
)

private fun ruleSheetUiState(
    snapshot: LedgerSnapshot,
    merchantKeyArg: String?,
): RuleSheetUiState {
    val existing = merchantKeyArg?.let { key -> snapshot.rules.firstOrNull { it.merchantKey == key } }
    val categories = snapshot.categories
        .filter { it.type == TxnType.EXPENSE }
        .sortedWith(compareBy({ it.id == Categories.OTHER }, { it.sortOrder }))
        .map { RuleCategoryOption(id = it.id, name = it.name) }
    return RuleSheetUiState(existing = existing, categories = categories)
}

private class RuleSheetViewModel(
    private val merchantKeyArg: String?,
    private val store: LedgerStore,
    private val actions: LedgerActions,
) : ViewModel() {
    val state: StateFlow<RuleSheetUiState?> = store.snapshot
        .filterNotNull()
        .map { snapshot -> ruleSheetUiState(snapshot, merchantKeyArg) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun saveRule(key: String, display: String, categoryId: String, existing: MerchantRule?) {
        val previous = existing ?: store.snapshot.value?.rules?.firstOrNull { it.merchantKey == key }
        actions.setRule(merchantKey = key, display = display, categoryId = categoryId, previous = previous)
    }

    fun deleteRule(rule: MerchantRule) = actions.deleteRule(rule)
}

@Composable
fun RuleSheet(
    merchantKey: String?,
    onClose: () -> Unit,
    closeSignal: Int = 0,
    onDismissed: () -> Unit = onClose,
) {
    val viewModel = ledgerViewModel { RuleSheetViewModel(merchantKey, it.store, it.actions) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val current = state ?: return
    RuleSheetContent(
        state = current,
        viewModel = viewModel,
        onClose = onClose,
        closeSignal = closeSignal,
        onDismissed = onDismissed,
    )
}

@Composable
private fun RuleSheetContent(
    state: RuleSheetUiState,
    viewModel: RuleSheetViewModel,
    onClose: () -> Unit,
    closeSignal: Int,
    onDismissed: () -> Unit,
) {
    val haptics = LocalHaptics.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val existing = state.existing
    var merchant by remember(existing?.merchantKey) { mutableStateOf(existing?.merchantDisplay.orEmpty()) }
    var categoryId by remember(existing?.merchantKey) { mutableStateOf(existing?.categoryId.orEmpty()) }
    val clean = merchant.trim()
    val key = merchantKey(clean)
    val valid = clean.isNotEmpty() && categoryId.isNotEmpty()

    fun submit() {
        if (!valid) return
        keyboard?.hide()
        focusManager.clearFocus()
        viewModel.saveRule(key, clean, categoryId, existing)
        onClose()
    }

    LedgerSheet(
        title = if (existing == null) "Add rule" else "Edit rule",
        onDismissRequest = onDismissed,
        closeSignal = closeSignal,
        footer = {
            PrimaryButton(
                text = if (existing == null) "Remember merchant" else "Save rule",
                enabled = valid,
                onClick = { submit() },
            )
            if (existing != null) {
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    TextLink(
                        text = "Forget ${existing.merchantDisplay}",
                        onClick = {
                            haptics.reject()
                            viewModel.deleteRule(existing)
                            onClose()
                        },
                        destructive = true,
                    )
                }
            }
        },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                text = "When a payment mentions this merchant, pre-select the category below.",
                style = Type.meta,
                color = Ledger.Muted,
            )
            Spacer(Modifier.height(12.dp))
            if (existing == null) {
                LedgerTextField(
                    value = merchant,
                    onValueChange = { value ->
                        if (value.length <= 60) merchant = value.replace("\n", " ")
                    },
                    label = "Merchant",
                    placeholder = "e.g. Swiggy",
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                )
            } else {
                Label(text = "Merchant")
                Spacer(Modifier.height(6.dp))
                Text(
                    text = existing.merchantDisplay,
                    style = Type.bodyStrong,
                    color = Ledger.Ink,
                )
            }
            Spacer(Modifier.height(14.dp))
            Label(text = "Goes under")
            Spacer(Modifier.height(10.dp))
            ChipPicker(
                options = state.categories,
                selected = state.categories.firstOrNull { it.id == categoryId },
                label = { it.name },
                onSelect = { option ->
                    categoryId = option.id
                },
            )
            if (clean.isNotEmpty() && existing != null && key != existing.merchantKey) {
                Text(
                    text = "A rule's merchant name can't be renamed — remove it and teach a new one.",
                    style = Type.meta,
                    color = Ledger.ClayInk,
                    modifier = Modifier.padding(top = 10.dp),
                )
            } else if (existing == null && categoryId.isEmpty()) {
                Text(
                    text = "Pick a category to remember this merchant.",
                    style = Type.meta,
                    color = Ledger.Muted,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

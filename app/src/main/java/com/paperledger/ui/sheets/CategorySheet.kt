package com.paperledger.ui.sheets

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
import androidx.compose.runtime.LaunchedEffect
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
import com.paperledger.core.designsystem.components.ConfirmDialog
import com.paperledger.core.designsystem.components.LedgerSheet
import com.paperledger.core.designsystem.components.LedgerTextField
import com.paperledger.core.designsystem.components.PrimaryButton
import com.paperledger.core.designsystem.components.SegmentedControl
import com.paperledger.core.designsystem.components.TextLink
import com.paperledger.core.domain.Categories
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.model.TxnType
import com.paperledger.ui.ledgerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@Immutable
private data class CategorySheetUiState(
    val existingId: String?,
    val existingName: String?,
    val existingType: TxnType?,
    val isOther: Boolean,
    val usageTxns: Int,
    val usageAutopays: Int,
)

private fun categorySheetUiState(
    snapshot: LedgerSnapshot,
    categoryId: String?,
): CategorySheetUiState {
    val existing = categoryId?.let { id -> snapshot.categories.firstOrNull { it.id == id } }
    return CategorySheetUiState(
        existingId = existing?.id,
        existingName = existing?.name,
        existingType = existing?.type,
        isOther = existing != null && existing.id == Categories.otherFor(existing.type),
        usageTxns = if (existing != null) snapshot.transactions.count { it.categoryId == existing.id } else 0,
        usageAutopays = if (existing != null) snapshot.autopays.count { it.categoryId == existing.id } else 0,
    )
}

private class CategorySheetViewModel(
    private val categoryId: String?,
    store: LedgerStore,
    private val actions: LedgerActions,
) : ViewModel() {
    val state: StateFlow<CategorySheetUiState?> = store.snapshot
        .filterNotNull()
        .map { snapshot -> categorySheetUiState(snapshot, categoryId) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun addCategory(name: String, type: TxnType, onResult: (Boolean) -> Unit) = actions.addCategory(name, type, onResult)

    fun renameCategory(id: String, newName: String, onResult: (Boolean) -> Unit) = actions.renameCategory(id, newName, onResult)

    fun deleteCategory(id: String) = actions.deleteCategory(id)
}

@Composable
fun CategorySheet(
    categoryId: String?,
    type: TxnType,
    onClose: () -> Unit,
    closeSignal: Int = 0,
    onDismissed: () -> Unit = onClose,
) {
    val viewModel = ledgerViewModel { CategorySheetViewModel(categoryId, it.store, it.actions) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val current = state ?: return
    CategorySheetContent(
        categoryId = categoryId,
        initialType = type,
        state = current,
        viewModel = viewModel,
        onClose = onClose,
        closeSignal = closeSignal,
        onDismissed = onDismissed,
    )
}

@Composable
private fun CategorySheetContent(
    categoryId: String?,
    initialType: TxnType,
    state: CategorySheetUiState,
    viewModel: CategorySheetViewModel,
    onClose: () -> Unit,
    closeSignal: Int,
    onDismissed: () -> Unit,
) {
    val haptics = LocalHaptics.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val hasExisting = categoryId != null && state.existingId != null

    if (categoryId != null && state.existingId == null) {
        LaunchedEffect(Unit) { onClose() }
        return
    }

    var name by remember(categoryId) { mutableStateOf(state.existingName.orEmpty()) }
    var selectedType by remember(categoryId) { mutableStateOf(state.existingType ?: initialType) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    val clean = name.trim()

    fun submit() {
        error = null
        if (clean.isEmpty()) {
            error = "Give the label a name first."
            haptics.reject()
            return
        }
        keyboard?.hide()
        focusManager.clearFocus()
        if (!hasExisting) {
            viewModel.addCategory(clean, selectedType) { ok ->
                if (ok) {
                    onClose()
                } else {
                    error = "You already have ${if (selectedType == TxnType.EXPENSE) "an expense" else "an income"} label called “$clean”."
                }
            }
        } else {
            val existingId = state.existingId ?: return
            if (clean == state.existingName) {
                onClose()
                return
            }
            viewModel.renameCategory(existingId, clean) { ok ->
                if (ok) {
                    onClose()
                } else {
                    error = "You already have a label called “$clean”."
                }
            }
        }
    }

    if (confirmDelete && hasExisting) {
        val existingId = state.existingId
        val existingName = state.existingName.orEmpty()
        if (existingId != null) {
            val moved = buildString {
                append("${state.usageTxns} ${if (state.usageTxns == 1) "payment" else "payments"}")
                if (state.usageAutopays > 0) {
                    append(" and ${state.usageAutopays} ${if (state.usageAutopays == 1) "autopay" else "autopays"}")
                }
                append(" will move to Other. Nothing is deleted.")
            }
            ConfirmDialog(
                kicker = "Remove label",
                title = "Remove $existingName?",
                body = moved,
                confirmLabel = "Remove label",
                onConfirm = {
                    confirmDelete = false
                    viewModel.deleteCategory(existingId)
                    onClose()
                },
                onDismiss = { confirmDelete = false },
            )
        }
    }

    LedgerSheet(
        title = if (hasExisting) "Edit label" else "Add label",
        onDismissRequest = onDismissed,
        closeSignal = closeSignal,
        footer = {
            PrimaryButton(
                text = if (hasExisting) "Save name" else "Add label",
                onClick = { submit() },
            )
            if (hasExisting && !state.isOther) {
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    TextLink(
                        text = "Remove label",
                        onClick = {
                            haptics.reject()
                            confirmDelete = true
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
            if (!hasExisting) {
                SegmentedControl(
                    options = listOf("Expense", "Income"),
                    selectedIndex = if (selectedType == TxnType.EXPENSE) 0 else 1,
                    onSelect = { index ->
                        selectedType = if (index == 0) TxnType.EXPENSE else TxnType.INCOME
                    },
                )
                Spacer(Modifier.height(12.dp))
            }
            LedgerTextField(
                value = name,
                onValueChange = { value ->
                    if (value.length <= 24) {
                        name = value.replace("\n", " ")
                        error = null
                    }
                },
                placeholder = "Label name",
                error = error,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
            )
            Spacer(Modifier.height(10.dp))
            if (error == null) {
                when {
                    state.isOther -> Text(
                        text = "Other is where unlabelled payments land, so it always stays.",
                        style = Type.meta,
                        color = Ledger.Muted,
                    )
                    hasExisting -> Text(
                        text = "Used by ${state.usageTxns} ${if (state.usageTxns == 1) "payment" else "payments"}" +
                            if (state.usageAutopays > 0) {
                                " and ${state.usageAutopays} ${if (state.usageAutopays == 1) "autopay" else "autopays"}."
                            } else {
                                "."
                            },
                        style = Type.meta,
                        color = Ledger.Muted,
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
fun SheetSegmented(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    SegmentedControl(
        options = options,
        selectedIndex = selectedIndex,
        onSelect = onSelect,
        modifier = modifier,
    )
}

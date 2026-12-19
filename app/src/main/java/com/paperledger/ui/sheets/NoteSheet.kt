package com.paperledger.ui.sheets

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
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
import com.paperledger.core.design.Type
import com.paperledger.core.designsystem.components.LedgerSheet
import com.paperledger.core.designsystem.components.LedgerTextField
import com.paperledger.core.designsystem.components.PrimaryButton
import com.paperledger.core.designsystem.components.TextLink
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.model.displayName
import com.paperledger.ui.ledgerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@Immutable
data class NoteSheetUiState(
    val exists: Boolean,
    val displayName: String,
    val note: String,
)

class NoteSheetViewModel(
    store: LedgerStore,
    private val actions: LedgerActions,
    private val txnId: String,
) : ViewModel() {

    val state: StateFlow<NoteSheetUiState?> =
        store.snapshot
            .filterNotNull()
            .map { snapshot -> noteSheetUiState(snapshot, txnId) }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun updateNote(note: String) {
        actions.updateNote(txnId, note)
    }
}

private fun noteSheetUiState(snapshot: LedgerSnapshot, txnId: String): NoteSheetUiState {
    val txn = snapshot.transactions.firstOrNull { it.id == txnId }
        ?: return NoteSheetUiState(exists = false, displayName = "", note = "")
    return NoteSheetUiState(
        exists = true,
        displayName = txn.displayName(snapshot.categories),
        note = txn.note,
    )
}

@Composable
fun NoteSheet(
    txnId: String,
    onClose: () -> Unit,
    closeSignal: Int = 0,
    onDismissed: () -> Unit = onClose,
) {
    val viewModel = ledgerViewModel(key = "note-sheet-$txnId") { container ->
        NoteSheetViewModel(container.store, container.actions, txnId)
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val current = state ?: return
    LaunchedEffect(current.exists) {
        if (!current.exists) onClose()
    }
    if (!current.exists) return
    var draft by remember { mutableStateOf(current.note) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val trimmed = draft.trim()
    val hadNote = current.note.isNotBlank()

    fun save() {
        keyboard?.hide()
        focusManager.clearFocus()
        viewModel.updateNote(draft)
        onClose()
    }

    LaunchedEffect(Unit) {
        delay(220)
        runCatching { focusManager.moveFocus(FocusDirection.Down) }
        keyboard?.show()
    }

    LedgerSheet(
        onDismissRequest = onDismissed,
        closeSignal = closeSignal,
        title = "Note",
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                text = current.displayName,
                style = Type.meta,
                color = Ledger.Muted,
                modifier = Modifier.padding(bottom = 10.dp),
            )
            LedgerTextField(
                value = draft,
                onValueChange = { incoming ->
                    if (incoming.length <= 200) draft = incoming.replace("\n", " ")
                },
                modifier = Modifier.fillMaxWidth(),
                label = "Note",
                placeholder = "Optional",
                singleLine = false,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { save() }),
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = when {
                        trimmed.isEmpty() && hadNote -> "Saving with an empty note removes it."
                        trimmed.isEmpty() -> "Optional — a few words to remember this by."
                        else -> "${draft.length}/200"
                    },
                    style = Type.caption,
                    color = Ledger.Muted,
                    modifier = Modifier.weight(1f),
                )
                if (draft.isNotEmpty()) {
                    TextLink(
                        text = "Clear",
                        onClick = { draft = "" },
                        destructive = true,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            PrimaryButton(
                text = if (trimmed.isEmpty() && hadNote) "Remove note" else "Save note",
                onClick = { save() },
                enabled = trimmed.isNotEmpty() || hadNote || draft != current.note,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

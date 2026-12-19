package com.paperledger.ui.sheets

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperledger.core.design.InkButton
import com.paperledger.core.design.Label
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LedgerSheet
import com.paperledger.core.design.Type
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.model.displayName
import com.paperledger.app.LedgerActions
import kotlinx.coroutines.delay

/** Small sheet for editing a payment's note from the Receipt. */
@Composable
fun NoteSheet(
    vm: LedgerActions,
    snapshot: LedgerSnapshot,
    txnId: String,
    onClose: () -> Unit,
    closeSignal: Int = 0,
    onDismissed: () -> Unit = onClose,
) {
    val txn = snapshot.transactions.firstOrNull { it.id == txnId }
    if (txn == null) {
        LaunchedEffect(Unit) { onClose() }
        return
    }
    var draft by remember { mutableStateOf(txn.note) }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    fun save() {
        keyboard?.hide()
        focusManager.clearFocus()
        vm.updateNote(txn.id, draft)
        onClose()
    }

    LaunchedEffect(Unit) {
        delay(220)
        runCatching { focusRequester.requestFocus() }
        keyboard?.show()
    }

    LedgerSheet(onDismissRequest = onDismissed, closeSignal = closeSignal) {
        Label("Note", Modifier.padding(top = 2.dp))
        Spacer(Modifier.height(6.dp))
        Text(
            text = txn.displayName(snapshot.categories),
            style = Type.serifTitleSheet,
            modifier = Modifier.padding(bottom = 14.dp),
        )
        Column(Modifier.fillMaxWidth()) {
            BasicTextField(
                value = draft,
                onValueChange = { if (it.length <= 200) draft = it.replace("\n", " ") },
                singleLine = true,
                textStyle = TextStyle(
                    fontFamily = com.paperledger.core.design.SansFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp,
                    color = Ledger.Ink,
                ),
                cursorBrush = SolidColor(Ledger.Accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { save() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester).padding(vertical = 6.dp),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (draft.isEmpty()) {
                            Text(
                                "Add a note (optional)",
                                style = Type.caption.copy(fontSize = 14.sp),
                            )
                        }
                        inner()
                    }
                },
            )
            Spacer(Modifier.height(4.dp))
            com.paperledger.core.design.Hairline()
        }
        val trimmed = draft.trim()
        val hadNote = txn.note.isNotBlank()
        Text(
            text = when {
                trimmed.isEmpty() && hadNote -> "Saving with an empty note removes it."
                trimmed.isEmpty() -> "Optional — a few words to remember this by."
                else -> "${draft.length}/200"
            },
            style = Type.caption,
            modifier = Modifier.padding(top = 8.dp),
        )
        InkButton(
            text = if (trimmed.isEmpty() && hadNote) "Remove note" else "Save note",
            enabled = trimmed.isNotEmpty() || hadNote || draft != txn.note,
            height = 52.dp,
            modifier = Modifier.padding(top = 16.dp),
            onClick = { save() },
        )
    }
}

package com.paperledger.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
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
import com.paperledger.core.design.ConfirmDialog
import com.paperledger.core.design.Dot
import com.paperledger.core.design.Hairline
import com.paperledger.core.design.InkButton
import com.paperledger.core.design.Label
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LedgerSheet
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.SansFamily
import com.paperledger.core.design.Type
import com.paperledger.core.design.tap
import com.paperledger.core.domain.Categories
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.model.TxnType
import com.paperledger.app.LedgerActions
import kotlinx.coroutines.delay
import com.paperledger.core.design.SegmentedControl

@Composable
fun CategorySheet(
    vm: LedgerActions,
    snapshot: LedgerSnapshot,
    categoryId: String?,
    initialType: TxnType,
    onClose: () -> Unit,
    closeSignal: Int = 0,
    onDismissed: () -> Unit = onClose,
) {
    val haptics = LocalHaptics.current
    val existing = remember(categoryId) { categoryId?.let { id -> snapshot.categories.firstOrNull { it.id == id } } }
    if (categoryId != null && existing == null) {
        LaunchedEffect(Unit) { onClose() }
        return
    }

    var name by remember { mutableStateOf(existing?.name ?: "") }
    var type by remember { mutableStateOf(existing?.type ?: initialType) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    val isOther = existing != null && existing.id == Categories.otherFor(existing.type)

    val usageTxns = remember(snapshot.transactions, existing?.id) {
        snapshot.transactions.count { it.categoryId == existing?.id }
    }
    val usageAutopays = remember(snapshot.autopays, existing?.id) {
        snapshot.autopays.count { it.categoryId == existing?.id }
    }

    if (confirmDelete && existing != null) {
        val moved = buildString {
            append("$usageTxns ${if (usageTxns == 1) "payment" else "payments"}")
            if (usageAutopays > 0) append(" and $usageAutopays ${if (usageAutopays == 1) "autopay" else "autopays"}")
            append(" will move to Other. Nothing is deleted.")
        }
        ConfirmDialog(
            kicker = "Remove label",
            title = "Remove ${existing.name}?",
            body = moved,
            confirmLabel = "Remove label",
            onConfirm = {
                confirmDelete = false
                vm.deleteCategory(existing.id)
                onClose()
            },
            onDismiss = { confirmDelete = false },
        )
    }

    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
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
        if (existing == null) {
            vm.addCategory(clean, type) { ok ->
                if (ok) onClose() else error = "You already have ${if (type == TxnType.EXPENSE) "an expense" else "an income"} label called “$clean”." 
            }
        } else {
            if (clean == existing.name) {
                onClose()
                return
            }
            vm.renameCategory(existing.id, clean) { ok ->
                if (ok) onClose() else error = "You already have a label called “$clean”."
            }
        }
    }

    LaunchedEffect(Unit) {
        delay(240)
        if (existing == null) {
            runCatching { focusRequester.requestFocus() }
            keyboard?.show()
        }
    }

    LedgerSheet(onDismissRequest = onDismissed, closeSignal = closeSignal) {
        Label(
            text = when {
                existing == null -> "New ${type.label.lowercase()} label"
                else -> "Rename label"
            },
            modifier = Modifier.padding(top = 2.dp),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (existing == null) "A new label" else existing.name,
            style = Type.serifTitleSheet,
            modifier = Modifier.padding(bottom = 14.dp),
        )

        if (existing == null) {
            SheetSegmented(
                options = listOf("Expense", "Income"),
                selectedIndex = if (type == TxnType.EXPENSE) 0 else 1,
                onSelect = { index ->
                    type = if (index == 0) TxnType.EXPENSE else TxnType.INCOME
                },
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 16.dp),
            )
        }

        BasicTextField(
            value = name,
            onValueChange = { v -> if (v.length <= 24) { name = v.replace("\n", " "); error = null } },
            singleLine = true,
            textStyle = TextStyle(
                fontFamily = SansFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 16.sp,
                color = Ledger.Ink,
            ),
            cursorBrush = SolidColor(Ledger.Accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester).padding(vertical = 6.dp),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (name.isEmpty()) {
                        Text("Label name", style = Type.caption.copy(fontSize = 14.sp))
                    }
                    inner()
                }
            },
        )
        Spacer(Modifier.height(4.dp))
        Hairline()

        if (error != null) {
            Text(
                text = error ?: "",
                style = Type.caption.copy(fontFamily = SansFamily, fontStyle = androidx.compose.ui.text.font.FontStyle.Normal),
                color = Ledger.Error,
                modifier = Modifier.padding(top = 8.dp),
            )
        } else if (isOther) {
            Text(
                text = "Other is where unlabelled payments land, so it always stays.",
                style = Type.caption,
                modifier = Modifier.padding(top = 8.dp),
            )
        } else if (existing != null) {
            Text(
                text = "Used by $usageTxns ${if (usageTxns == 1) "payment" else "payments"}" +
                    if (usageAutopays > 0) " and $usageAutopays ${if (usageAutopays == 1) "autopay" else "autopays"}." else ".",
                style = Type.caption,
                modifier = Modifier.padding(top = 8.dp),
            )
        }

        InkButton(
            text = if (existing == null) "Add label" else "Save name",
            height = 52.dp,
            modifier = Modifier.padding(top = 16.dp),
            onClick = { submit() },
        )

        if (existing != null && !isOther) {
            Row(
                Modifier.fillMaxWidth().padding(top = 14.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Remove label",
                    style = Type.italic.copy(fontSize = 14.sp, lineHeight = 20.sp),
                    modifier = Modifier
                        .tap {
                            haptics.reject()
                            confirmDelete = true
                        }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                )
                Dot(Ledger.LinkDot, 3.dp, Modifier.padding(horizontal = 4.dp))
                Text(
                    "Cancel",
                    style = Type.italic.copy(color = Ledger.Ink, lineHeight = 20.sp),
                    modifier = Modifier
                        .tap { onClose() }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                )
            }
        }
    }
}

/** Shared paper-style Expense / Income segmented control for sheets. */
@Composable
fun SheetSegmented(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    SegmentedControl(options = options, selectedIndex = selectedIndex, onSelect = onSelect, modifier = modifier)
}

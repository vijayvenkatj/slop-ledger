package com.paperledger.ui.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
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
import com.paperledger.core.design.Chip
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
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.model.TxnType
import com.paperledger.core.model.merchantKey
import com.paperledger.app.LedgerActions
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RuleSheet(
    vm: LedgerActions,
    snapshot: LedgerSnapshot,
    merchantKeyArg: String?,
    onClose: () -> Unit,
    closeSignal: Int = 0,
    onDismissed: () -> Unit = onClose,
) {
    val haptics = LocalHaptics.current
    val existing = remember(merchantKeyArg) {
        merchantKeyArg?.let { key -> snapshot.rules.firstOrNull { it.merchantKey == key } }
    }

    var merchant by remember { mutableStateOf(existing?.merchantDisplay ?: "") }
    var categoryId by remember { mutableStateOf(existing?.categoryId ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    val categories = remember(snapshot.categories) { categoriesOfType(snapshot.categories, TxnType.EXPENSE) }
    val clean = merchant.trim()
    val key = merchantKey(clean)
    val existingForTyped = snapshot.rules.firstOrNull { it.merchantKey == key }
    val valid = clean.isNotEmpty() && categoryId.isNotEmpty()

    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    fun submit() {
        if (!valid) return
        keyboard?.hide()
        focusManager.clearFocus()
        vm.setRule(
            merchantKey = key,
            display = clean,
            categoryId = categoryId,
            previous = existing ?: existingForTyped,
        )
        onClose()
    }

    LaunchedEffect(Unit) {
        if (existing == null) {
            delay(240)
            runCatching { focusRequester.requestFocus() }
            keyboard?.show()
        }
    }

    LedgerSheet(onDismissRequest = onDismissed, closeSignal = closeSignal) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            Label(if (existing == null) "Teach a rule" else "Merchant rule", Modifier.padding(top = 2.dp))
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (existing == null) "Remember a merchant" else existing.merchantDisplay,
                style = Type.serifTitleSheet,
                modifier = Modifier.padding(bottom = 12.dp),
            )
            Text(
                text = "When a payment mentions this merchant, pre-select the category below.",
                style = Type.caption,
                modifier = Modifier.padding(bottom = 14.dp),
            )

            if (existing == null) {
                BasicTextField(
                    value = merchant,
                    onValueChange = { v -> if (v.length <= 60) { merchant = v.replace("\n", " "); error = null } },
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
                            if (merchant.isEmpty()) {
                                Text("Merchant name (e.g. Swiggy)", style = Type.caption.copy(fontSize = 14.sp))
                            }
                            inner()
                        }
                    },
                )
                Spacer(Modifier.height(4.dp))
                Hairline()
                Spacer(Modifier.height(16.dp))
            }

            Text("GOES UNDER", style = Type.kvKey, modifier = Modifier.padding(bottom = 10.dp))
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                categories.forEach { cat ->
                    Chip(text = cat.name, selected = categoryId == cat.id, onClick = {
                        categoryId = cat.id
                        error = null
                    })
                }
            }

            if (error != null) {
                Text(
                    text = error ?: "",
                    style = Type.caption.copy(fontFamily = SansFamily, fontStyle = androidx.compose.ui.text.font.FontStyle.Normal),
                    color = Ledger.Error,
                    modifier = Modifier.padding(top = 10.dp),
                )
            } else if (clean.isNotEmpty() && existing != null && key != existing.merchantKey) {
                Text(
                    text = "A rule's merchant name can't be renamed — remove it and teach a new one.",
                    style = Type.caption,
                    color = Ledger.Error,
                    modifier = Modifier.padding(top = 10.dp),
                )
            } else if (existing == null && categoryId.isEmpty()) {
                Text(
                    text = "Pick a category to remember this merchant.",
                    style = Type.caption,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }

            InkButton(
                text = if (existing == null) "Remember merchant" else "Save rule",
                enabled = valid,
                height = 52.dp,
                modifier = Modifier.padding(top = 16.dp),
                onClick = { submit() },
            )

            if (existing != null) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 14.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Forget ${existing.merchantDisplay}",
                        style = Type.italic.copy(fontSize = 14.sp, lineHeight = 20.sp),
                        modifier = Modifier
                            .tap {
                                haptics.reject()
                                vm.deleteRule(existing)
                                onClose()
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
}

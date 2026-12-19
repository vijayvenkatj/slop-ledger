package com.paperledger.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperledger.core.data.LedgerSettings
import com.paperledger.core.design.Dot
import com.paperledger.core.design.InkButton
import com.paperledger.core.design.Label
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LedgerSheet
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.SerifDisplayFamily
import com.paperledger.core.design.Type
import com.paperledger.core.design.tap
import com.paperledger.core.domain.MonthMath
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.model.TxnType
import com.paperledger.core.money.Money
import com.paperledger.app.LedgerActions
import kotlinx.coroutines.delay
import java.time.YearMonth
import com.paperledger.core.design.LocalToday

/**
 * Sets (or clears) one monthly budget: the overall ceiling when [categoryId] is null, otherwise
 * a ceiling for that expense label. Optional by design — an empty budget just means "no ceiling".
 */
@Composable
fun BudgetSheet(
    vm: LedgerActions,
    snapshot: LedgerSnapshot,
    settings: LedgerSettings,
    categoryId: String?,
    onClose: () -> Unit,
    closeSignal: Int = 0,
    onDismissed: () -> Unit = onClose,
) {
    val haptics = LocalHaptics.current
    val today = LocalToday.current
    val name = categoryId?.let { id -> snapshot.categories.firstOrNull { it.id == id }?.name } ?: "Other"
    val existing = if (categoryId == null) settings.monthlyBudgetPaise else settings.categoryBudgets[categoryId] ?: 0L
    var raw by remember { mutableStateOf(if (existing > 0L) rawFromPaise(existing) else "") }
    var submitted by remember { mutableStateOf(false) }
    val paise = Money.parseInputToPaise(raw)

    val spent = remember(snapshot.transactions, categoryId, today) {
        val range = MonthMath.monthRange(YearMonth.from(today))
        snapshot.transactions
            .filter {
                it.type == TxnType.EXPENSE && it.timestamp in range &&
                    (categoryId == null || it.categoryId == categoryId)
            }
            .sumOf { it.amountPaise }
    }

    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    fun leave(after: () -> Unit) {
        keyboard?.hide()
        focusManager.clearFocus()
        after()
        onClose()
    }

    fun save() {
        if (submitted || paise <= 0L) return
        submitted = true
        leave {
            if (categoryId == null) vm.setMonthlyBudget(paise) else vm.setCategoryBudget(categoryId, paise)
        }
    }

    fun remove() {
        if (submitted) return
        submitted = true
        leave {
            if (categoryId == null) vm.setMonthlyBudget(0L) else vm.setCategoryBudget(categoryId, 0L)
        }
    }

    LaunchedEffect(Unit) {
        delay(220)
        runCatching { focusRequester.requestFocus() }
        keyboard?.show()
    }

    LedgerSheet(onDismissRequest = onDismissed, closeSignal = closeSignal) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            Label(if (categoryId == null) "Monthly budget" else "Budget · $name", Modifier.padding(top = 2.dp))
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (categoryId == null) "A ceiling for the month." else "A ceiling for $name.",
                style = Type.serifTitleSheet,
            )
            Text(
                text = when {
                    spent > 0L && categoryId == null -> "You've spent ${Money.formatRupees(spent)} this month so far."
                    spent > 0L -> "You've spent ${Money.formatRupees(spent)} on $name this month so far."
                    else -> "Nothing spent here yet this month."
                },
                style = Type.caption,
                modifier = Modifier.padding(top = 8.dp, bottom = 8.dp),
            )

            // The amount, in the same editorial serif as every other figure in the app.
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = "₹",
                    style = TextStyle(
                        fontFamily = SerifDisplayFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 28.sp,
                        lineHeight = 32.sp,
                        color = Ledger.Muted,
                    ),
                    modifier = Modifier.alignByBaseline().offset(y = (-5).dp),
                )
                Spacer(Modifier.width(4.dp))
                BasicTextField(
                    value = raw,
                    onValueChange = { raw = sanitizeAmount(it) },
                    singleLine = true,
                    textStyle = TextStyle(
                        fontFamily = SerifDisplayFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 52.sp,
                        letterSpacing = (-1.8).sp,
                        lineHeight = 58.sp,
                        color = if (raw.isEmpty()) Ledger.AmountZero else Ledger.Ink,
                        textAlign = TextAlign.Center,
                        fontFeatureSettings = "pnum",
                    ),
                    cursorBrush = SolidColor(Ledger.Accent),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { save() }),
                    modifier = Modifier.widthIn(min = 110.dp, max = 230.dp).focusRequester(focusRequester),
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.Center) {
                            if (raw.isEmpty()) {
                                Text(
                                    "0",
                                    style = TextStyle(
                                        fontFamily = SerifDisplayFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 52.sp,
                                        lineHeight = 58.sp,
                                        color = Ledger.AmountZero,
                                    ),
                                )
                            }
                            inner()
                        }
                    },
                )
            }
            Box(Modifier.align(Alignment.CenterHorizontally).width(200.dp).height(1.dp).background(Ledger.ChipBorder))
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Per calendar month, expenses only. Optional — remove it any time.",
                style = Type.caption,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )

            InkButton(
                text = if (existing > 0L) "Save budget" else "Set budget",
                enabled = paise > 0L && !submitted,
                height = 52.dp,
                modifier = Modifier.padding(top = 18.dp),
                onClick = { save() },
            )

            if (existing > 0L) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Remove budget",
                        style = Type.italic.copy(fontSize = 14.sp, lineHeight = 20.sp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .tap {
                                haptics.reject()
                                remove()
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                    Dot(Ledger.LinkDot, 3.dp, Modifier.padding(horizontal = 4.dp))
                    Text(
                        "Cancel",
                        style = Type.italic.copy(color = Ledger.Ink, lineHeight = 20.sp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .tap { onClose() }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

package com.paperledger.ui.sheets

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperledger.core.date.Dates
import com.paperledger.core.design.BackspaceIcon
import com.paperledger.core.design.Chip
import com.paperledger.core.design.Hairline
import com.paperledger.core.design.InkButton
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LedgerSheet
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.LocalToday
import com.paperledger.core.design.RememberedCaption
import com.paperledger.core.design.SansFamily
import com.paperledger.core.design.SerifDisplayFamily
import com.paperledger.core.design.SerifFamily
import com.paperledger.core.design.Type
import com.paperledger.core.design.tap
import com.paperledger.core.domain.Categories
import com.paperledger.core.model.Category
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.model.MerchantRule
import com.paperledger.core.model.Txn
import com.paperledger.core.model.TxnType
import com.paperledger.core.model.merchantKey
import com.paperledger.core.money.Money
import com.paperledger.app.LedgerActions
import kotlinx.coroutines.delay
import com.paperledger.core.design.SegmentedControl

/** Category pre-guess: merchant rule when one matches the type, otherwise "Other". */
fun guessCategory(merchant: String, type: TxnType, rules: List<MerchantRule>, categories: List<Category>): String {
    val key = merchantKey(merchant)
    if (key.isEmpty()) return Categories.otherFor(type)
    val rule = rules.firstOrNull { it.merchantKey == key } ?: return Categories.otherFor(type)
    val match = categories.firstOrNull { it.id == rule.categoryId && it.type == type }
    return match?.id ?: Categories.otherFor(type)
}

/** Categories of one type, with "Other" always last. */
fun categoriesOfType(categories: List<Category>, type: TxnType): List<Category> =
    categories.filter { it.type == type }
        .sortedWith(compareBy({ it.id == Categories.otherFor(type) }, { it.sortOrder }))

/**
 * Which line of the sheet is currently holding the keyboard. At most one at a time, so the
 * keypad always yields to the system keyboard in the same predictable way.
 */
private enum class PaymentEditor { AMOUNT, NOTE, MERCHANT }

/**
 * The Add / Edit payment sheet, winner of the "amount first" idea but calmer.
 *
 * Reading order is the order of importance:
 *   1. amount (the hero, with the custom keypad underneath),
 *   2. **note** — a real, always-visible line right under the amount, editable in place,
 *   3. label chips (with the remembered caption in a fixed slot so it never shifts the page),
 *   4. merchant and date as a quiet meta line.
 *
 * The amount can be entered two ways: the custom keypad, or — by tapping the figure or its
 * caret — the system number keyboard right in place (the keypad gives way to it). Every
 * editable line lives in a fixed-height slot: opening an editor swaps the text inside the slot,
 * suggestions sit in their own fixed-height horizontal strip, and the remembered caption fades
 * into a reserved slot. Nothing below the line being edited moves while you type.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun AddPaymentSheet(
    vm: LedgerActions,
    snapshot: LedgerSnapshot,
    editId: String?,
    repeatFrom: String? = null,
    onClose: () -> Unit,
    closeSignal: Int = 0,
    onDismissed: () -> Unit = onClose,
) {
    val haptics = LocalHaptics.current
    val today = LocalToday.current
    val editing: Txn? = remember(editId) {
        editId?.let { id -> snapshot.transactions.firstOrNull { it.id == id } }
    }
    if (editId != null && editing == null) {
        LaunchedEffect(Unit) { onClose() }
        return
    }

    // "Again" from Home: the same payment, dated now. Amount, merchant and label are pre-filled
    // and remain fully editable; the note starts fresh.
    val repeated: Txn? = remember(repeatFrom) {
        repeatFrom?.let { id -> snapshot.transactions.firstOrNull { it.id == id } }
    }
    val startType = editing?.type ?: repeated?.type ?: TxnType.EXPENSE
    var type by remember { mutableStateOf(startType) }
    // The amount draft is shared by the keypad and the number keyboard.
    var raw by remember {
        mutableStateOf(editing?.let { rawFromPaise(it.amountPaise) } ?: repeated?.let { rawFromPaise(it.amountPaise) } ?: "")
    }
    var merchant by remember { mutableStateOf(editing?.merchant ?: repeated?.merchant ?: "") }
    var categoryId by remember {
        mutableStateOf(editing?.categoryId ?: repeated?.categoryId ?: Categories.otherFor(startType))
    }
    var timestamp by remember { mutableStateOf(editing?.timestamp ?: System.currentTimeMillis()) }
    var note by remember { mutableStateOf(editing?.note ?: "") }

    var editor by remember { mutableStateOf<PaymentEditor?>(null) }
    val editingAmount = editor == PaymentEditor.AMOUNT
    val editingNote = editor == PaymentEditor.NOTE
    val editingMerchant = editor == PaymentEditor.MERCHANT
    var merchantDraft by remember { mutableStateOf("") }
    var noteDraft by remember { mutableStateOf("") }
    var showWhen by remember { mutableStateOf(false) }

    val amountFocus = remember { FocusRequester() }
    val noteFocus = remember { FocusRequester() }
    val merchantFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    /** Writes the merchant draft into state and, when a rule remembers it, its label. */
    fun applyMerchantDraft() {
        val clean = merchantDraft.trim().take(60)
        merchant = clean
        // Only a remembered rule may move the label here. A category picked by hand is kept
        // when a new merchant is named — guessing "Other" for an unknown merchant would
        // silently discard the choice (and stop the rule from being learned).
        if (clean.isNotEmpty()) {
            val rule = snapshot.rules.firstOrNull { it.merchantKey == merchantKey(clean) }
            val remembered = rule?.let { r -> snapshot.categories.firstOrNull { it.id == r.categoryId && it.type == type } }
            if (remembered != null) categoryId = remembered.id
        }
    }

    /** Tidies an amount typed on the system keyboard: no dangling dot, no leading zeroes. */
    fun tidyAmount() {
        var s = raw.trimEnd('.')
        if (s.startsWith(".")) s = "0$s"
        s = s.trimStart('0')
        raw = when {
            s.isEmpty() -> ""
            s.startsWith(".") -> "0$s"
            else -> s
        }
    }

    /** Saves whatever is being edited into state without leaving the editor. */
    fun applyEditor() {
        when (editor) {
            PaymentEditor.AMOUNT -> tidyAmount()
            PaymentEditor.NOTE -> note = noteDraft.trim().take(200)
            PaymentEditor.MERCHANT -> applyMerchantDraft()
            null -> Unit
        }
    }

    /** Closes the active editor (committing its draft) and lets the keypad return. */
    fun commitEditor() {
        if (editor == null) return
        applyEditor()
        editor = null
        focusManager.clearFocus()
        keyboard?.hide()
    }

    /** Opens [target], committing whatever other line was being edited first. */
    fun openEditor(target: PaymentEditor) {
        if (editor == target) return
        applyEditor()
        when (target) {
            PaymentEditor.NOTE -> noteDraft = note
            PaymentEditor.MERCHANT -> merchantDraft = merchant
            PaymentEditor.AMOUNT -> Unit
        }
        editor = target
    }

    fun setType(newType: TxnType) {
        if (newType == type) return
        if (editingMerchant) applyMerchantDraft()
        if (editingAmount) tidyAmount()
        type = newType
        categoryId = guessCategory(merchant, newType, snapshot.rules, snapshot.categories)
    }

    // One focus request for every editor: moves the caret to the right line and shows the IME.
    LaunchedEffect(editor) {
        val target = editor ?: return@LaunchedEffect
        delay(90)
        runCatching {
            when (target) {
                PaymentEditor.AMOUNT -> amountFocus.requestFocus()
                PaymentEditor.NOTE -> noteFocus.requestFocus()
                PaymentEditor.MERCHANT -> merchantFocus.requestFocus()
            }
        }
        keyboard?.show()
    }

    // Synchronous guard: a second tap before the sheet slides away must never save twice.
    var submitted by remember { mutableStateOf(false) }
    val paise = Money.parseInputToPaise(raw)
    val hasAmount = paise > 0
    val categories = remember(snapshot.categories, type) { categoriesOfType(snapshot.categories, type) }
    val selectedCategory = snapshot.categories.firstOrNull { it.id == categoryId }

    val key = merchantKey(merchant)
    val existingRule = snapshot.rules.firstOrNull { it.merchantKey == key }
    val ruleMatchesType = existingRule != null &&
        snapshot.categories.firstOrNull { it.id == existingRule.categoryId && it.type == type } != null
    val willRemember = merchant.isNotBlank() && (ruleMatchesType || categoryId != Categories.otherFor(type))
    val rememberedText = "${merchant.trim()} goes under ${selectedCategory?.name ?: "Other"} next time."

    // Past merchants, newest first, matching what is being typed. Shown in a single fixed-height
    // strip so filtering the list while typing never changes the height of the sheet.
    val suggestions = remember(merchantDraft, snapshot.transactions) {
        val seen = LinkedHashSet<String>()
        for (t in snapshot.transactions) {
            val m = t.merchant.trim()
            if (m.isNotEmpty()) seen.add(m)
        }
        val prefix = merchantDraft.trim().lowercase()
        seen.filter { prefix.isEmpty() || it.lowercase().startsWith(prefix) }.take(6)
    }

    val amountTextStyle = TextStyle(
        fontFamily = SerifDisplayFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 56.sp,
        letterSpacing = (-1.9).sp,
        lineHeight = 62.sp,
        color = Ledger.Ink,
        fontFeatureSettings = "pnum",
    )

    LedgerSheet(onDismissRequest = onDismissed, elevated = true, closeSignal = closeSignal) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            // ---- Expense / Income (shared sliding-thumb segmented control)
            SegmentedControl(
                options = listOf("Expense", "Income"),
                selectedIndex = if (type == TxnType.EXPENSE) 0 else 1,
                onSelect = { index -> setType(if (index == 0) TxnType.EXPENSE else TxnType.INCOME) },
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 12.dp),
            )

            // ---- amount: the hero. Tap the figure (or its caret) to type it on the number keyboard.
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                val rowModifier = if (editingAmount) {
                    Modifier
                } else {
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .semantics {
                            contentDescription = "Amount ${if (raw.isEmpty()) "0" else raw} rupees. Tap to type it on the keyboard."
                        }
                        .tap(role = Role.Button) {
                            haptics.select()
                            openEditor(PaymentEditor.AMOUNT)
                        }
                        .padding(horizontal = 14.dp, vertical = 2.dp)
                }
                Row(
                    modifier = rowModifier,
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Text(
                        text = "₹",
                        style = TextStyle(
                            fontFamily = SerifDisplayFamily,
                            fontWeight = FontWeight.Normal,
                            fontSize = 30.sp,
                            lineHeight = 34.sp,
                            color = Ledger.Muted,
                        ),
                        modifier = Modifier.alignByBaseline().offset(y = (-5).dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    if (editingAmount) {
                        BasicTextField(
                            value = raw,
                            onValueChange = { raw = sanitizeAmount(it) },
                            singleLine = true,
                            textStyle = amountTextStyle,
                            cursorBrush = SolidColor(Ledger.Accent),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { commitEditor() }),
                            modifier = Modifier
                                .widthIn(min = 28.dp, max = 280.dp)
                                .alignByBaseline()
                                .focusRequester(amountFocus),
                            decorationBox = { inner ->
                                Box {
                                    inner()
                                    if (raw.isEmpty()) {
                                        Text(
                                            "0",
                                            style = amountTextStyle.copy(color = Ledger.AmountZero),
                                            modifier = Modifier.padding(start = 4.dp),
                                        )
                                    }
                                }
                            },
                        )
                    } else {
                        Text(
                            text = if (raw.isEmpty()) "0" else raw,
                            style = amountTextStyle,
                            color = if (raw.isEmpty()) Ledger.AmountZero else Ledger.Ink,
                            modifier = Modifier.alignByBaseline(),
                        )
                        Box(
                            Modifier
                                .padding(start = 4.dp)
                                .offset(y = (-6).dp)
                                .width(2.dp)
                                .height(46.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Ledger.Accent),
                        )
                    }
                }
            }

            // ---- note: first-class, right under the amount, in a fixed 38dp slot
            Box(
                Modifier.fillMaxWidth().heightIn(min = 38.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (editingNote) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        BasicTextField(
                            value = noteDraft,
                            onValueChange = { v -> if (v.length <= 200) noteDraft = v.replace("\n", " ") },
                            singleLine = true,
                            textStyle = TextStyle(
                                fontFamily = SerifFamily,
                                fontStyle = FontStyle.Italic,
                                fontWeight = FontWeight.Normal,
                                fontSize = 15.sp,
                                lineHeight = 20.sp,
                                color = Ledger.Ink,
                                textAlign = TextAlign.Center,
                            ),
                            cursorBrush = SolidColor(Ledger.Accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { commitEditor() }),
                            modifier = Modifier.width(280.dp).focusRequester(noteFocus),
                            decorationBox = { inner ->
                                Box(contentAlignment = Alignment.Center) {
                                    if (noteDraft.isEmpty()) {
                                        Text(
                                            "Add a note (optional)",
                                            style = Type.caption.copy(fontSize = 15.sp, lineHeight = 20.sp),
                                            color = Ledger.Muted,
                                        )
                                    }
                                    inner()
                                }
                            },
                        )
                        Box(Modifier.padding(top = 4.dp).width(280.dp).height(1.dp).background(Ledger.ChipBorder))
                    }
                } else {
                    val hasNote = note.isNotBlank()
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 38.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .tap {
                                haptics.select()
                                openEditor(PaymentEditor.NOTE)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (hasNote) note else "+ Add a note",
                            style = Type.italic.copy(
                                fontSize = if (hasNote) 14.5.sp else 14.sp,
                                lineHeight = 19.sp,
                                color = if (hasNote) Ledger.Ink else Ledger.Accent,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .widthIn(max = 290.dp)
                                .dottedUnderline()
                                .padding(bottom = 2.dp),
                        )
                    }
                }
            }

            // ---- meta: merchant · date, secondary to the note, in a fixed 34dp slot
            Box(
                Modifier.fillMaxWidth().heightIn(min = 34.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (editingMerchant) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        BasicTextField(
                            value = merchantDraft,
                            onValueChange = { v -> if (v.length <= 60) merchantDraft = v.replace("\n", " ") },
                            singleLine = true,
                            textStyle = TextStyle(
                                fontFamily = SansFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.5.sp,
                                letterSpacing = (-0.09).sp,
                                color = Ledger.Ink,
                                textAlign = TextAlign.Center,
                            ),
                            cursorBrush = SolidColor(Ledger.Accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { commitEditor() }),
                            modifier = Modifier.width(250.dp).focusRequester(merchantFocus),
                            decorationBox = { inner ->
                                Box(contentAlignment = Alignment.Center) {
                                    if (merchantDraft.isEmpty()) {
                                        Text(
                                            "Merchant (optional)",
                                            style = Type.bodyRegular.copy(fontSize = 13.5.sp, color = Ledger.Muted, textAlign = TextAlign.Center),
                                        )
                                    }
                                    inner()
                                }
                            },
                        )
                        Box(Modifier.padding(top = 4.dp).width(250.dp).height(1.dp).background(Ledger.ChipBorder))
                    }
                } else {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (merchant.isBlank()) {
                            Text(
                                "Add merchant",
                                style = Type.bodyRegular.copy(fontSize = 13.sp, color = Ledger.Muted, lineHeight = 18.sp),
                                maxLines = 1,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .tap {
                                        haptics.select()
                                        openEditor(PaymentEditor.MERCHANT)
                                    }
                                    .dottedUnderline()
                                    .padding(bottom = 2.dp, start = 6.dp, end = 6.dp, top = 4.dp),
                            )
                        } else {
                            Text(
                                merchant,
                                style = Type.body.copy(fontSize = 13.sp, lineHeight = 18.sp),
                                color = Ledger.Ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .widthIn(max = 170.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .tap {
                                        haptics.select()
                                        openEditor(PaymentEditor.MERCHANT)
                                    }
                                    .dottedUnderline()
                                    .padding(bottom = 2.dp, start = 6.dp, end = 6.dp, top = 4.dp),
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        Text("·", style = Type.caption, color = Ledger.Muted)
                        Spacer(Modifier.width(4.dp))
                        Text(
                            Dates.formatContext(timestamp, today),
                            style = Type.caption.copy(fontSize = 13.sp),
                            color = Ledger.Muted,
                            maxLines = 1,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .tap {
                                    haptics.select()
                                    commitEditor()
                                    showWhen = true
                                }
                                .dottedUnderline()
                                .padding(bottom = 2.dp, start = 6.dp, end = 6.dp, top = 4.dp),
                        )
                    }
                }
            }

            // ---- past merchants: one calm, horizontally scrolling strip (fixed height)
            if (editingMerchant) {
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(top = 6.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (suggestions.isNotEmpty()) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            suggestions.forEach { s ->
                                Chip(
                                    text = s,
                                    selected = false,
                                    small = true,
                                    onClick = {
                                        merchantDraft = s
                                        commitEditor()
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // ---- label chips. Tapping one commits any open editor first, so the draft is never lost.
            FlowRow(
                Modifier.fillMaxWidth().padding(top = if (editingMerchant) 8.dp else 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                categories.forEach { cat ->
                    Chip(
                        text = cat.name,
                        selected = cat.id == categoryId,
                        onClick = {
                            if (editor != null) commitEditor()
                            categoryId = cat.id
                        },
                    )
                }
            }

            // ---- remembered caption lives in a reserved slot: it fades in, the page never shifts
            Box(
                Modifier.fillMaxWidth().heightIn(min = 30.dp).padding(top = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    AnimatedVisibility(
                        visible = willRemember,
                        enter = fadeIn(tween(160)),
                        exit = fadeOut(tween(120)),
                    ) {
                        RememberedCaption(
                            text = rememberedText,
                            modifier = Modifier.padding(top = 2.dp),
                            alignCenter = true,
                        )
                    }
                }
            }

            if (editor == null) {
                Spacer(Modifier.height(2.dp))
                Hairline(color = Ledger.Line.copy(alpha = 0.9f))
                Spacer(Modifier.height(6.dp))
                // ---- custom keypad: no key boxes; serif figures that echo the amount above
                val keyStyle = TextStyle(
                    fontFamily = SerifDisplayFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 28.sp,
                    letterSpacing = 0.sp,
                    lineHeight = 32.sp,
                    color = Ledger.Ink,
                    textAlign = TextAlign.Center,
                )
                val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", ".", "0", "back")
                for (rowIndex in 0 until 4) {
                    Row(Modifier.fillMaxWidth()) {
                        for (colIndex in 0 until 3) {
                            val k = keys[rowIndex * 3 + colIndex]
                            if (k == "back") {
                                val interaction = remember { MutableInteractionSource() }
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .padding(vertical = 2.dp)
                                        .semantics { contentDescription = "Delete. Hold to clear." }
                                        .combinedClickable(
                                            interactionSource = interaction,
                                            indication = null,
                                            role = Role.Button,
                                            onClick = {
                                                if (raw.isNotEmpty()) {
                                                    raw = raw.dropLast(1)
                                                    haptics.tick()
                                                } else {
                                                    haptics.reject()
                                                }
                                            },
                                            onLongClick = {
                                                if (raw.isNotEmpty()) {
                                                    raw = ""
                                                    haptics.longPress()
                                                } else {
                                                    haptics.reject()
                                                }
                                            },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    BackspaceIcon()
                                }
                            } else {
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .padding(vertical = 2.dp)
                                        .tap(role = Role.Button) {
                                            val next = Money.applyKey(raw, k[0])
                                            if (next == null) {
                                                haptics.reject()
                                            } else {
                                                raw = next
                                                haptics.key()
                                            }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(k, style = keyStyle)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            InkButton(
                text = when {
                    !hasAmount -> "Enter an amount"
                    submitted -> "Saving…"
                    editing != null -> "Save changes"
                    else -> "Save payment"
                },
                enabled = hasAmount && !submitted,
                height = 54.dp,
                onClick = {
                    if (submitted) return@InkButton
                    submitted = true
                    // An editor that is still open is saved as-is: its draft is the truth.
                    val finalMerchant = (if (editingMerchant) merchantDraft else merchant).trim().take(60)
                    var finalCategory = categoryId
                    if (editingMerchant && finalMerchant.isNotEmpty()) {
                        val remembered = snapshot.rules.firstOrNull { it.merchantKey == merchantKey(finalMerchant) }
                            ?.let { r -> snapshot.categories.firstOrNull { it.id == r.categoryId && it.type == type } }
                        if (remembered != null) finalCategory = remembered.id
                    }
                    vm.savePayment(
                        editId = editId,
                        type = type,
                        amountPaise = paise,
                        merchant = finalMerchant,
                        categoryId = finalCategory,
                        note = (if (editingNote) noteDraft else note).trim().take(200),
                        timestamp = timestamp,
                        onSaved = onClose,
                    )
                },
            )
        }
    }

    if (showWhen) {
        WhenPickerSheet(
            initialMillis = timestamp,
            maxDate = today,
            showTime = true,
            kicker = "Date & time",
            onDismiss = { showWhen = false },
            onPicked = {
                timestamp = it
                showWhen = false
            },
        )
    }
}

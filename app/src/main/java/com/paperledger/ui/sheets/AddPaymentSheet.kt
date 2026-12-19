package com.paperledger.ui.sheets

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.paperledger.app.LedgerActions
import com.paperledger.app.LedgerStore
import com.paperledger.app.TodayClock
import com.paperledger.core.date.Dates
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.Radius
import com.paperledger.core.design.Type
import com.paperledger.core.designsystem.components.AmountField
import com.paperledger.core.designsystem.components.Chip
import com.paperledger.core.designsystem.components.ChipPicker
import com.paperledger.core.designsystem.components.Keypad
import com.paperledger.core.designsystem.components.LedgerSheet
import com.paperledger.core.designsystem.components.MetaField
import com.paperledger.core.designsystem.components.NoteChip
import com.paperledger.core.designsystem.components.PrimaryButton
import com.paperledger.core.designsystem.components.SegmentedControl
import com.paperledger.core.designsystem.icons.LedgerIcon
import com.paperledger.core.designsystem.icons.LedgerIcons
import com.paperledger.core.domain.Categories
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.model.TxnType
import com.paperledger.core.model.merchantKey
import com.paperledger.core.money.Money
import com.paperledger.ui.ledgerViewModel
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

@Immutable
data class AddPaymentCategory(
    val id: String,
    val name: String,
)

@Immutable
data class AddPaymentRule(
    val merchantKey: String,
    val categoryId: String,
)

@Immutable
data class AddPaymentUiState(
    val missing: Boolean,
    val editing: Boolean,
    val startType: TxnType,
    val startRaw: String,
    val startMerchant: String,
    val startCategoryId: String,
    val startNote: String,
    val editingTimestamp: Long?,
    val today: LocalDate,
    val zone: ZoneId,
    val expenseCategories: List<AddPaymentCategory>,
    val incomeCategories: List<AddPaymentCategory>,
    val rules: List<AddPaymentRule>,
    val pastMerchants: List<String>,
) {
    fun categoriesFor(type: TxnType): List<AddPaymentCategory> =
        if (type == TxnType.EXPENSE) expenseCategories else incomeCategories

    fun categoryName(id: String): String =
        (expenseCategories + incomeCategories).firstOrNull { it.id == id }?.name ?: "Other"

    private fun ruleCategoryId(merchant: String, type: TxnType): String? {
        val key = merchantKey(merchant)
        if (key.isEmpty()) return null
        val rule = rules.firstOrNull { it.merchantKey == key } ?: return null
        return categoriesFor(type).firstOrNull { it.id == rule.categoryId }?.id
    }

    fun guessCategory(merchant: String, type: TxnType): String =
        ruleCategoryId(merchant, type) ?: Categories.otherFor(type)

    fun rememberedCategoryId(merchant: String, type: TxnType): String? =
        ruleCategoryId(merchant, type)

    fun willRemember(merchant: String, type: TxnType, categoryId: String): Boolean =
        merchant.isNotBlank() &&
            (ruleCategoryId(merchant, type) != null || categoryId != Categories.otherFor(type))

    fun rememberedCaption(merchant: String, type: TxnType, categoryId: String): String? {
        if (!willRemember(merchant, type, categoryId)) return null
        val clean = merchant.trim()
        val name = categoryName(categoryId)
        val ruleId = ruleCategoryId(clean, type)
        return if (ruleId != null && ruleId == categoryId) {
            "Remembered · $clean is saved as $name"
        } else {
            "$clean goes under $name next time."
        }
    }
}

internal fun addPaymentUiState(
    snapshot: LedgerSnapshot,
    editId: String?,
    repeatFrom: String?,
    initialType: TxnType,
    today: LocalDate,
    zone: ZoneId,
): AddPaymentUiState {
    val editing = editId?.let { id -> snapshot.transactions.firstOrNull { it.id == id } }
    if (editId != null && editing == null) {
        return AddPaymentUiState(
            missing = true,
            editing = false,
            startType = initialType,
            startRaw = "",
            startMerchant = "",
            startCategoryId = Categories.otherFor(initialType),
            startNote = "",
            editingTimestamp = null,
            today = today,
            zone = zone,
            expenseCategories = emptyList(),
            incomeCategories = emptyList(),
            rules = emptyList(),
            pastMerchants = emptyList(),
        )
    }
    val repeated = repeatFrom?.let { id -> snapshot.transactions.firstOrNull { it.id == id } }
    val source = editing ?: repeated
    val startType = source?.type ?: initialType
    val expenseCategories = snapshot.categories
        .filter { it.type == TxnType.EXPENSE }
        .sortedWith(compareBy({ it.id == Categories.otherFor(TxnType.EXPENSE) }, { it.sortOrder }))
        .map { AddPaymentCategory(it.id, it.name) }
    val incomeCategories = snapshot.categories
        .filter { it.type == TxnType.INCOME }
        .sortedWith(compareBy({ it.id == Categories.otherFor(TxnType.INCOME) }, { it.sortOrder }))
        .map { AddPaymentCategory(it.id, it.name) }
    val pastMerchants = snapshot.transactions
        .asSequence()
        .map { it.merchant.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
        .toList()
    return AddPaymentUiState(
        missing = false,
        editing = editing != null,
        startType = startType,
        startRaw = source?.let { rawFromPaise(it.amountPaise) } ?: "",
        startMerchant = source?.merchant ?: "",
        startCategoryId = source?.categoryId ?: Categories.otherFor(startType),
        startNote = editing?.note ?: "",
        editingTimestamp = editing?.timestamp,
        today = today,
        zone = zone,
        expenseCategories = expenseCategories,
        incomeCategories = incomeCategories,
        rules = snapshot.rules.map { AddPaymentRule(it.merchantKey, it.categoryId) },
        pastMerchants = pastMerchants,
    )
}

class AddPaymentViewModel(
    store: LedgerStore,
    clock: TodayClock,
    private val actions: LedgerActions,
    private val editId: String?,
    private val repeatFrom: String?,
    private val initialType: TxnType,
) : ViewModel() {

    val state: StateFlow<AddPaymentUiState?> =
        combine(
            store.snapshot.filterNotNull(),
            clock.today,
        ) { snapshot, today ->
            addPaymentUiState(snapshot, editId, repeatFrom, initialType, today, clock.zone)
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun save(
        type: TxnType,
        amountPaise: Long,
        merchant: String,
        categoryId: String,
        note: String,
        timestamp: Long,
        onSaved: () -> Unit,
    ) {
        actions.savePayment(
            editId = editId,
            type = type,
            amountPaise = amountPaise,
            merchant = merchant,
            categoryId = categoryId,
            note = note,
            timestamp = timestamp,
            onSaved = onSaved,
        )
    }
}

private enum class PaymentEditor { AMOUNT, NOTE, MERCHANT }

@Composable
fun AddPaymentSheet(
    editId: String?,
    repeatFrom: String?,
    initialType: TxnType,
    onClose: () -> Unit,
    closeSignal: Int = 0,
    onDismissed: () -> Unit = onClose,
) {
    val viewModel = ledgerViewModel(
        key = "add-payment-${editId.orEmpty()}-${repeatFrom.orEmpty()}-${initialType.name}",
    ) { container ->
        AddPaymentViewModel(
            store = container.store,
            clock = container.clock,
            actions = container.actions,
            editId = editId,
            repeatFrom = repeatFrom,
            initialType = initialType,
        )
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val current = state ?: return
    LaunchedEffect(current.missing) {
        if (current.missing) onClose()
    }
    if (current.missing) return
    AddPaymentContent(
        state = current,
        onSave = { type, amountPaise, merchant, categoryId, note, timestamp ->
            viewModel.save(
                type = type,
                amountPaise = amountPaise,
                merchant = merchant,
                categoryId = categoryId,
                note = note,
                timestamp = timestamp,
                onSaved = onClose,
            )
        },
        closeSignal = closeSignal,
        onDismissed = onDismissed,
    )
}

@Composable
private fun AddPaymentContent(
    state: AddPaymentUiState,
    onSave: (TxnType, Long, String, String, String, Long) -> Unit,
    closeSignal: Int,
    onDismissed: () -> Unit,
) {
    val haptics = LocalHaptics.current
    val today = state.today
    val zone = state.zone
    val openedAt = remember { System.currentTimeMillis() }

    var type by remember { mutableStateOf(state.startType) }
    var raw by remember { mutableStateOf(state.startRaw) }
    var merchant by remember { mutableStateOf(state.startMerchant) }
    var categoryId by remember { mutableStateOf(state.startCategoryId) }
    var timestamp by remember { mutableStateOf(state.editingTimestamp ?: openedAt) }
    var note by remember { mutableStateOf(state.startNote) }
    var editor by remember { mutableStateOf<PaymentEditor?>(null) }
    var merchantDraft by remember { mutableStateOf("") }
    var noteDraft by remember { mutableStateOf("") }
    var showWhen by remember { mutableStateOf(false) }
    var submitted by remember { mutableStateOf(false) }

    val amountFocus = remember { FocusRequester() }
    val noteFocus = remember { FocusRequester() }
    val merchantFocus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    val editingAmount = editor == PaymentEditor.AMOUNT
    val editingNote = editor == PaymentEditor.NOTE
    val editingMerchant = editor == PaymentEditor.MERCHANT

    fun applyMerchantDraft() {
        val clean = merchantDraft.trim().take(60)
        merchant = clean
        if (clean.isNotEmpty()) {
            val remembered = state.rememberedCategoryId(clean, type)
            if (remembered != null) categoryId = remembered
        }
    }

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

    fun applyEditor() {
        when (editor) {
            PaymentEditor.AMOUNT -> tidyAmount()
            PaymentEditor.NOTE -> note = noteDraft.trim().take(200)
            PaymentEditor.MERCHANT -> applyMerchantDraft()
            null -> Unit
        }
    }

    fun commitEditor() {
        if (editor == null) return
        applyEditor()
        editor = null
        focusManager.clearFocus()
        keyboard?.hide()
    }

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
        categoryId = state.guessCategory(merchant, newType)
    }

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

    val paise = Money.parseInputToPaise(raw)
    val hasAmount = paise > 0L
    val categories = remember(state, type) { state.categoriesFor(type) }
    val selectedCategory = categories.firstOrNull { it.id == categoryId }
    val rememberedText = state.rememberedCaption(merchant, type, categoryId)
    val suggestions = remember(merchantDraft, state.pastMerchants) {
        val prefix = merchantDraft.trim().lowercase()
        state.pastMerchants
            .filter { prefix.isEmpty() || it.lowercase().startsWith(prefix) }
            .take(6)
    }
    val whenText = remember(timestamp, today, zone) {
        Dates.formatContext(timestamp, today, zone)
    }
    val title = if (state.editing) "Edit payment" else "Add payment"
    val primaryText = when {
        submitted -> "Saving…"
        state.editing -> "Save changes"
        type == TxnType.INCOME -> "Save income"
        else -> "Save payment"
    }

    LedgerSheet(
        onDismissRequest = onDismissed,
        elevated = true,
        closeSignal = closeSignal,
        title = title,
        footer = {
            PrimaryButton(
                text = primaryText,
                onClick = {
                    if (submitted) return@PrimaryButton
                    submitted = true
                    val finalMerchant = (if (editingMerchant) merchantDraft else merchant).trim().take(60)
                    var finalCategory = categoryId
                    if (editingMerchant && finalMerchant.isNotEmpty()) {
                        val remembered = state.rememberedCategoryId(finalMerchant, type)
                        if (remembered != null) finalCategory = remembered
                    }
                    onSave(
                        type,
                        paise,
                        finalMerchant,
                        finalCategory,
                        (if (editingNote) noteDraft else note).trim().take(200),
                        timestamp,
                    )
                },
                enabled = hasAmount && !submitted,
                modifier = Modifier.fillMaxWidth(),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            SegmentedControl(
                options = listOf("Expense", "Income"),
                selectedIndex = if (type == TxnType.EXPENSE) 0 else 1,
                onSelect = { index -> setType(if (index == 0) TxnType.EXPENSE else TxnType.INCOME) },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                if (editingAmount) {
                    AmountEditor(
                        raw = raw,
                        onValueChange = { raw = sanitizeAmount(it) },
                        focusRequester = amountFocus,
                        onDone = { commitEditor() },
                    )
                } else {
                    AmountField(
                        text = "₹$raw",
                        onTap = { openEditor(PaymentEditor.AMOUNT) },
                        showCaret = true,
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            if (editingNote) {
                NoteEditorField(
                    value = noteDraft,
                    onValueChange = { value ->
                        if (value.length <= 200) noteDraft = value.replace("\n", " ")
                    },
                    focusRequester = noteFocus,
                    onDone = { commitEditor() },
                    placeholder = "Add a note",
                )
            } else {
                NoteChip(
                    text = note,
                    placeholder = "Add a note",
                    onClick = { openEditor(PaymentEditor.NOTE) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(4.dp))
            ChipPicker(
                options = categories,
                selected = selectedCategory,
                label = { it.name },
                onSelect = { category ->
                    if (editor != null) commitEditor()
                    categoryId = category.id
                },
                small = true,
            )
            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (editingMerchant) {
                    MerchantEditorField(
                        value = merchantDraft,
                        onValueChange = { value ->
                            if (value.length <= 60) merchantDraft = value.replace("\n", " ")
                        },
                        focusRequester = merchantFocus,
                        onDone = { commitEditor() },
                        placeholder = "Add merchant",
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    MetaField(
                        label = "Paid to",
                        value = merchant,
                        placeholder = "Add merchant",
                        onClick = { openEditor(PaymentEditor.MERCHANT) },
                        modifier = Modifier.weight(1f),
                    )
                }
                MetaField(
                    label = "When",
                    value = whenText,
                    onClick = {
                        commitEditor()
                        showWhen = true
                    },
                    modifier = Modifier.weight(1f),
                )
            }
            if (editingMerchant) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 40.dp)
                        .padding(top = 6.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (suggestions.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            suggestions.forEach { suggestion ->
                                Chip(
                                    text = suggestion,
                                    selected = false,
                                    small = true,
                                    role = Role.Button,
                                    onClick = {
                                        merchantDraft = suggestion
                                        commitEditor()
                                    },
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(7.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(15.dp),
                contentAlignment = Alignment.Center,
            ) {
                RememberedCaptionRow(caption = rememberedText)
            }
            Spacer(Modifier.height(7.dp))
            if (editor == null) {
                Keypad(
                    onKey = { key ->
                        val next = Money.applyKey(raw, key)
                        if (next == null) {
                            haptics.reject()
                        } else {
                            raw = next
                        }
                    },
                    onBackspace = {
                        if (raw.isNotEmpty()) {
                            raw = raw.dropLast(1)
                        } else {
                            haptics.reject()
                        }
                    },
                    onClear = {
                        if (raw.isNotEmpty()) {
                            raw = ""
                        } else {
                            haptics.reject()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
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

@Composable
private fun RememberedCaptionRow(caption: String?) {
    AnimatedVisibility(
        visible = caption != null,
        enter = fadeIn(tween(160)),
        exit = fadeOut(tween(120)),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Box(
                Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(Ledger.Ink),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = caption.orEmpty(),
                style = Type.caption,
                color = Ledger.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AmountEditor(
    raw: String,
    onValueChange: (String) -> Unit,
    focusRequester: FocusRequester,
    onDone: () -> Unit,
) {
    val zero = raw.isEmpty() || raw.toDoubleOrNull() == 0.0
    val baseColor = if (zero) Ledger.Muted else Ledger.Ink
    val digitStyle = Type.sheetAmount.copy(color = baseColor)
    val rupeeStyle = Type.sheetAmount.copy(
        fontSize = (Type.sheetAmount.fontSize.value * 0.6f).sp,
        lineHeight = (Type.sheetAmount.lineHeight.value * 0.6f).sp,
        letterSpacing = (-0.02f * Type.sheetAmount.fontSize.value).sp,
        fontWeight = FontWeight.Medium,
        color = baseColor.copy(alpha = 0.72f),
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                text = "₹",
                style = rupeeStyle,
                modifier = Modifier.alignByBaseline(),
            )
            Spacer(Modifier.width(1.dp))
            BasicTextField(
                value = raw,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = digitStyle,
                cursorBrush = SolidColor(Ledger.Clay),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { onDone() }),
                modifier = Modifier
                    .widthIn(min = 28.dp, max = 280.dp)
                    .alignByBaseline()
                    .focusRequester(focusRequester),
                decorationBox = { inner ->
                    Box {
                        inner()
                        if (raw.isEmpty()) {
                            Text(
                                text = "0",
                                style = digitStyle.copy(color = Ledger.Muted),
                            )
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun NoteEditorField(
    value: String,
    onValueChange: (String) -> Unit,
    focusRequester: FocusRequester,
    onDone: () -> Unit,
    placeholder: String,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 314.dp)
                .heightIn(min = 38.dp)
                .clip(Radius.small)
                .background(Ledger.Paper)
                .border(1.25.dp, Ledger.Ink, Radius.small)
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LedgerIcon(
                icon = LedgerIcons.Edit,
                contentDescription = null,
                size = 14.dp,
                tint = Ledger.Muted,
            )
            Spacer(Modifier.width(7.dp))
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = Type.body.copy(
                    fontSize = 13.5.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Medium,
                    color = Ledger.Ink,
                ),
                cursorBrush = SolidColor(Ledger.Clay),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onDone() }),
                modifier = Modifier
                    .width(236.dp)
                    .focusRequester(focusRequester),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) {
                            Text(
                                text = placeholder,
                                style = Type.body.copy(
                                    fontSize = 13.5.sp,
                                    lineHeight = 18.sp,
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = Ledger.Muted,
                                maxLines = 1,
                            )
                        }
                        inner()
                    }
                },
            )
        }
    }
}

@Composable
private fun MerchantEditorField(
    value: String,
    onValueChange: (String) -> Unit,
    focusRequester: FocusRequester,
    onDone: () -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .heightIn(min = 50.dp)
            .clip(Radius.field)
            .background(Ledger.Paper)
            .border(1.25.dp, Ledger.Ink, Radius.field)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "PAID TO",
            style = Type.fieldLabel,
            color = Ledger.Muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = Type.body.copy(
                fontSize = 13.5.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Medium,
                color = Ledger.Ink,
            ),
            cursorBrush = SolidColor(Ledger.Clay),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = Type.body.copy(
                                fontSize = 13.5.sp,
                                lineHeight = 18.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = Ledger.Muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    inner()
                }
            },
        )
    }
}

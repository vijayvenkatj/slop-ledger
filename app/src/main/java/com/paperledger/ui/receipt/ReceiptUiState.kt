package com.paperledger.ui.receipt

import androidx.compose.runtime.Immutable
import com.paperledger.core.date.Dates
import com.paperledger.core.domain.Categories
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.model.TxnType
import com.paperledger.core.model.displayName
import com.paperledger.core.model.merchantKey
import java.time.LocalDate
import java.time.ZoneId

@Immutable
data class ReceiptCategory(
    val id: String,
    val name: String,
)

@Immutable
sealed interface ReceiptRuleCaption {
    data class Remembered(val text: String) : ReceiptRuleCaption
    data class Ask(val question: String) : ReceiptRuleCaption
}

@Immutable
data class ReceiptUiState(
    val exists: Boolean,
    val type: TxnType,
    val title: String,
    val initial: String,
    val metaLine: String,
    val amountPaise: Long,
    val categoryId: String,
    val categories: List<ReceiptCategory>,
    val ruleCaption: ReceiptRuleCaption?,
    val dateText: String,
    val timeText: String,
    val relativeDayText: String,
    val note: String,
    val sourceText: String,
    val autopayId: String?,
    val autopayName: String?,
)

internal fun receiptUiState(
    snapshot: LedgerSnapshot,
    txnId: String,
    today: LocalDate,
    zone: ZoneId,
): ReceiptUiState {
    val txn = snapshot.transactions.firstOrNull { it.id == txnId }
        ?: return ReceiptUiState(
            exists = false,
            type = TxnType.EXPENSE,
            title = "",
            initial = "·",
            metaLine = "",
            amountPaise = 0L,
            categoryId = "",
            categories = emptyList(),
            ruleCaption = null,
            dateText = "",
            timeText = "",
            relativeDayText = "",
            note = "",
            sourceText = "",
            autopayId = null,
            autopayName = null,
        )
    val displayName = txn.displayName(snapshot.categories)
    val title = if (txn.type == TxnType.INCOME) "Received from $displayName" else displayName
    val initial = displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "·"
    val categoryName = snapshot.categories.firstOrNull { it.id == txn.categoryId }?.name ?: "Other"
    val metaLine = "${Dates.formatContext(txn.timestamp, today, zone)} · $categoryName"
    val categories = snapshot.categories
        .filter { it.type == txn.type }
        .sortedWith(compareBy({ it.id == Categories.otherFor(txn.type) }, { it.sortOrder }))
        .map { ReceiptCategory(it.id, it.name) }
    val who = txn.merchant.trim()
    val ruleCaption = if (who.isEmpty()) {
        null
    } else {
        val key = merchantKey(txn.merchant)
        val existingRule = snapshot.rules.firstOrNull { it.merchantKey == key }
        val ruleCategory = existingRule?.let { rule ->
            snapshot.categories.firstOrNull { it.id == rule.categoryId && it.type == txn.type }
        }
        val otherForType = Categories.otherFor(txn.type)
        when {
            ruleCategory != null && ruleCategory.id == txn.categoryId ->
                ReceiptRuleCaption.Remembered("Remembered · $who goes under ${ruleCategory.name}.")
            ruleCategory != null || txn.categoryId != otherForType ->
                ReceiptRuleCaption.Ask(question = "Always use $categoryName for $who?")
            else -> null
        }
    }
    val autopay = txn.autopayId?.let { id -> snapshot.autopays.firstOrNull { it.id == id } }
    val sourceText = when {
        txn.autopayId != null -> "Marked paid from Autopay"
        txn.source == "csv" -> "Imported from CSV"
        txn.source == "sms" -> "SMS capture"
        else -> "Added by hand"
    }
    val txDate = Dates.dateOfMillis(txn.timestamp, zone)
    val relativeDayText = when (txDate) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> Dates.formatShortDate(txn.timestamp, today, zone)
    }
    return ReceiptUiState(
        exists = true,
        type = txn.type,
        title = title,
        initial = initial,
        metaLine = metaLine,
        amountPaise = txn.amountPaise,
        categoryId = txn.categoryId,
        categories = categories,
        ruleCaption = ruleCaption,
        dateText = Dates.formatReceiptDate(txn.timestamp, today, zone),
        timeText = Dates.formatTime(txn.timestamp, zone),
        relativeDayText = relativeDayText,
        note = txn.note,
        sourceText = sourceText,
        autopayId = autopay?.id,
        autopayName = autopay?.name,
    )
}

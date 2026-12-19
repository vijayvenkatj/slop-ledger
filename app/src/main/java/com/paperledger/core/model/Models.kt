package com.paperledger.core.model

import androidx.compose.runtime.Immutable

enum class TxnType(val key: String, val label: String) {
    EXPENSE("expense", "Expense"),
    INCOME("income", "Income");

    companion object {
        fun fromKey(key: String) = entries.firstOrNull { it.key == key } ?: EXPENSE
    }
}

@Immutable
data class Category(
    val id: String,
    val name: String,
    val type: TxnType,
    val isSeed: Boolean,
    val sortOrder: Int,
)

@Immutable
data class Txn(
    val id: String,
    val type: TxnType,
    val amountPaise: Long,
    val merchant: String,
    val categoryId: String,
    val note: String,
    val timestamp: Long,
    val autopayId: String?,
    val source: String = "manual",
)

@Immutable
data class Autopay(
    val id: String,
    val name: String,
    val amountPaise: Long,
    val categoryId: String,
    val billingDay: Int,
    val nextDueEpochDay: Long,
    val paused: Boolean,
    val reminderEnabled: Boolean,
    val lastPaidAt: Long?,
    /** Expense plans are bills to pay; income plans are recurring money coming in (salary). */
    val type: TxnType = TxnType.EXPENSE,
    /** How often the plan repeats, in months: 0 = once, 1 monthly, 3 quarterly, 12 yearly, 2–60 custom. */
    val intervalMonths: Int = 1,
    /** When a one-time plan was paid or skipped; null for active plans and recurring plans. */
    val completedAt: Long? = null,
) {
    val isIncome: Boolean get() = type == TxnType.INCOME
    val isOneTime: Boolean get() = intervalMonths <= 0
}

@Immutable
data class MerchantRule(
    val merchantKey: String,
    val merchantDisplay: String,
    val categoryId: String,
)

/** Everything the UI needs to label a transaction. */
@Immutable
data class LedgerSnapshot(
    val categories: List<Category> = emptyList(),
    val transactions: List<Txn> = emptyList(),
    val autopays: List<Autopay> = emptyList(),
    val rules: List<MerchantRule> = emptyList(),
)

enum class TxnFilter(val label: String) {
    ALL("All"), EXPENSE("Expense"), INCOME("Income")
}

fun LedgerSnapshot.category(id: String?): Category? = categories.firstOrNull { it.id == id }

fun Txn.displayName(categories: List<Category>): String =
    merchant.trim().ifEmpty { categories.firstOrNull { it.id == categoryId }?.name ?: "Payment" }

/** Normalised key used by merchant rules: trimmed, case-insensitive exact match. */
fun merchantKey(merchant: String): String = merchant.trim().lowercase()

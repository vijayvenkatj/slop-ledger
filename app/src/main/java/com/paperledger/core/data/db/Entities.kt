package com.paperledger.core.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Schema is backup-ready from day one: UUID text ids, updatedAt, soft-delete tombstones
 * (deletedAt) and a source/externalRef pair so SMS capture can slot in later.
 */

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String,
    val isSeed: Boolean,
    val sortOrder: Int,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?,
)

@Entity(
    tableName = "transactions",
    indices = [Index("timestamp"), Index("categoryId"), Index("autopayId")],
)
data class TransactionEntity(
    @PrimaryKey val id: String,
    val type: String,
    val amountPaise: Long,
    val merchant: String,
    val categoryId: String,
    val note: String,
    val timestamp: Long,
    val autopayId: String?,
    val source: String,
    val externalRef: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?,
)

@Entity(tableName = "autopays")
data class AutopayEntity(
    @PrimaryKey val id: String,
    val name: String,
    val amountPaise: Long,
    val categoryId: String,
    val billingDay: Int,
    val nextDueEpochDay: Long,
    val paused: Boolean,
    val reminderEnabled: Boolean,
    val lastPaidAt: Long?,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long?,
    /** "expense" (default) or "income" — added in schema v2. */
    val type: String = "expense",
    /** Repeat interval in months (0 once, 1 monthly, 3 quarterly, 12 yearly, 2–60 custom) — schema v3. */
    val intervalMonths: Int = 1,
    /** When a one-time plan was completed (paid/skipped); null otherwise — schema v4. */
    val completedAt: Long? = null,
) {
    val isOneTime: Boolean get() = intervalMonths <= 0
}

@Entity(tableName = "merchant_rules")
data class MerchantRuleEntity(
    @PrimaryKey val merchantKey: String,
    val merchantDisplay: String,
    val categoryId: String,
    val updatedAt: Long,
)

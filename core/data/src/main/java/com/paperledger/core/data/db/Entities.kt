package com.paperledger.core.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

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
    val type: String = "expense",
    val intervalMonths: Int = 1,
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

package com.paperledger.core.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories WHERE deletedAt IS NULL ORDER BY type, sortOrder, name")
    fun observeAll(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE deletedAt IS NULL")
    suspend fun getAll(): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(category: CategoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(categories: List<CategoryEntity>)

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun count(): Int

    @Query("UPDATE categories SET name = :name, updatedAt = :now WHERE id = :id")
    suspend fun rename(id: String, name: String, now: Long)

    @Query("UPDATE categories SET deletedAt = :now, updatedAt = :now WHERE id = :id")
    suspend fun softDelete(id: String, now: Long)

    @Query("UPDATE transactions SET categoryId = :to, updatedAt = :now WHERE categoryId = :from AND deletedAt IS NULL")
    suspend fun reassignTransactions(from: String, to: String, now: Long)

    @Query("UPDATE autopays SET categoryId = :to, updatedAt = :now WHERE categoryId = :from AND deletedAt IS NULL")
    suspend fun reassignAutopays(from: String, to: String, now: Long)

    @Query("DELETE FROM merchant_rules WHERE categoryId = :id")
    suspend fun deleteRulesFor(id: String)

    @Query("DELETE FROM categories")
    suspend fun deleteAll()
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions WHERE deletedAt IS NULL ORDER BY timestamp DESC, createdAt DESC")
    fun observeActive(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE deletedAt IS NULL ORDER BY timestamp DESC, createdAt DESC")
    suspend fun getAllActive(): List<TransactionEntity>

    /** Soft-deleted payments, newest deletion first: the "Recently deleted" bin. */
    @Query("SELECT * FROM transactions WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun observeDeleted(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE id = :id AND deletedAt IS NULL")
    suspend fun getActiveById(id: String): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getAnyById(id: String): TransactionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(txn: TransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(txns: List<TransactionEntity>)

    @Query("UPDATE transactions SET deletedAt = :now, updatedAt = :now WHERE id = :id")
    suspend fun softDelete(id: String, now: Long)

    @Query("UPDATE transactions SET deletedAt = NULL, updatedAt = :now WHERE id = :id")
    suspend fun restore(id: String, now: Long)

    @Query("SELECT id FROM transactions WHERE autopayId = :autopayId AND deletedAt IS NULL")
    suspend fun linkedIds(autopayId: String): List<String>

    @Query("UPDATE transactions SET autopayId = NULL, updatedAt = :now WHERE autopayId = :autopayId AND deletedAt IS NULL")
    suspend fun clearAutopayLinks(autopayId: String, now: Long)

    @Query("UPDATE transactions SET autopayId = :autopayId, updatedAt = :now WHERE id IN (:ids)")
    suspend fun relink(ids: List<String>, autopayId: String, now: Long)

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()

    /** Permanently removes what is already in the trash; active payments are untouched. */
    @Query("DELETE FROM transactions WHERE deletedAt IS NOT NULL")
    suspend fun purgeDeleted()
}

@Dao
interface AutopayDao {
    @Query("SELECT * FROM autopays WHERE deletedAt IS NULL ORDER BY paused ASC, nextDueEpochDay ASC, createdAt ASC")
    fun observeActive(): Flow<List<AutopayEntity>>

    @Query("SELECT * FROM autopays WHERE deletedAt IS NULL ORDER BY paused ASC, nextDueEpochDay ASC, createdAt ASC")
    suspend fun getAllActive(): List<AutopayEntity>

    /** Soft-deleted plans, newest deletion first: the "Recently deleted" bin. */
    @Query("SELECT * FROM autopays WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun observeDeleted(): Flow<List<AutopayEntity>>

    @Query("SELECT * FROM autopays WHERE id = :id AND deletedAt IS NULL")
    suspend fun getActiveById(id: String): AutopayEntity?

    @Query("SELECT * FROM autopays WHERE id = :id")
    suspend fun getAnyById(id: String): AutopayEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(autopay: AutopayEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(autopays: List<AutopayEntity>)

    @Query("UPDATE autopays SET deletedAt = :now, updatedAt = :now WHERE id = :id")
    suspend fun softDelete(id: String, now: Long)

    @Query("UPDATE autopays SET deletedAt = NULL, updatedAt = :now WHERE id = :id")
    suspend fun restore(id: String, now: Long)

    @Query("UPDATE autopays SET nextDueEpochDay = :epochDay, lastPaidAt = :lastPaidAt, categoryId = :categoryId, updatedAt = :now WHERE id = :id")
    suspend fun applyPayment(id: String, epochDay: Long, lastPaidAt: Long?, categoryId: String, now: Long)

    @Query("UPDATE autopays SET paused = :paused, nextDueEpochDay = :epochDay, updatedAt = :now WHERE id = :id")
    suspend fun setPaused(id: String, paused: Boolean, epochDay: Long, now: Long)

    @Query("UPDATE autopays SET nextDueEpochDay = :epochDay, updatedAt = :now WHERE id = :id")
    suspend fun setNextDue(id: String, epochDay: Long, now: Long)

    /** Sets (or clears, on undo) the completion moment of a one-time plan. */
    @Query("UPDATE autopays SET completedAt = :completedAt, updatedAt = :now WHERE id = :id")
    suspend fun setCompletedAt(id: String, completedAt: Long?, now: Long)

    @Query("DELETE FROM autopays")
    suspend fun deleteAll()

    /** Permanently removes trashed plans; active and paused plans are untouched. */
    @Query("DELETE FROM autopays WHERE deletedAt IS NOT NULL")
    suspend fun purgeDeleted()
}

@Dao
interface MerchantRuleDao {
    @Query("SELECT * FROM merchant_rules ORDER BY merchantDisplay COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<MerchantRuleEntity>>

    @Query("SELECT * FROM merchant_rules WHERE merchantKey = :key")
    suspend fun get(key: String): MerchantRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: MerchantRuleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(rules: List<MerchantRuleEntity>)

    @Query("DELETE FROM merchant_rules WHERE merchantKey = :key")
    suspend fun delete(key: String)

    @Query("SELECT COUNT(*) FROM merchant_rules WHERE categoryId = :categoryId")
    suspend fun countForCategory(categoryId: String): Int

    @Query("DELETE FROM merchant_rules")
    suspend fun deleteAll()
}

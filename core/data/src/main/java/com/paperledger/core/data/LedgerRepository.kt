package com.paperledger.core.data

import androidx.room.withTransaction
import com.paperledger.core.data.db.AutopayEntity
import com.paperledger.core.data.db.CategoryEntity
import com.paperledger.core.data.db.LedgerDatabase
import com.paperledger.core.data.db.MerchantRuleEntity
import com.paperledger.core.data.db.TransactionEntity
import com.paperledger.core.date.Dates
import com.paperledger.core.domain.Categories
import com.paperledger.core.domain.SampleData
import com.paperledger.core.model.Autopay
import com.paperledger.core.model.Category
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.model.MerchantRule
import com.paperledger.core.model.Txn
import com.paperledger.core.model.TxnType
import com.paperledger.core.model.merchantKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/** What a rule looked like before it was learned, so Undo can restore it exactly. */
data class RuleBefore(val key: String, val previous: MerchantRule?)

data class SaveTxnResult(val id: String, val ruleBefore: RuleBefore?)

data class RecategorizeUndo(val txnId: String, val previousCategoryId: String, val ruleBefore: RuleBefore?)

data class MarkPaidResult(
    val txnId: String,
    val autopayId: String,
    val previousNextDue: Long,
    val previousLastPaid: Long?,
    val previousCategoryId: String,
)

data class AutopayDeleteUndo(val autopay: Autopay, val linkedTxnIds: List<String>)

class LedgerRepository(private val db: LedgerDatabase) {

    private val categoryDao = db.categoryDao()
    private val txnDao = db.transactionDao()
    private val autopayDao = db.autopayDao()
    private val ruleDao = db.merchantRuleDao()

    val snapshot: Flow<LedgerSnapshot> = combine(
        categoryDao.observeAll(),
        txnDao.observeActive(),
        autopayDao.observeActive(),
        ruleDao.observeAll(),
    ) { categories, txns, autopays, rules ->
        LedgerSnapshot(
            categories = categories.map { it.toModel() },
            transactions = txns.map { it.toModel() },
            autopays = autopays.map { it.toModel() },
            rules = rules.map { it.toModel() },
        )
    }
        // If the database ever fails to open or emit, fall back to an empty ledger instead of
        // leaving the UI blank forever.
        .catch { emit(LedgerSnapshot()) }
        .flowOn(Dispatchers.Default)

    /** Soft-deleted payments for the "Recently deleted" bin (newest deletion first). */
    val deletedTxns: Flow<List<Txn>> = txnDao.observeDeleted()
        .map { list -> list.map { it.toModel() } }
        .flowOn(Dispatchers.Default)

    /** Soft-deleted autopay plans for the "Recently deleted" bin. */
    val deletedAutopays: Flow<List<Autopay>> = autopayDao.observeDeleted()
        .map { list -> list.map { it.toModel() } }
        .flowOn(Dispatchers.Default)

    /** Seeds the default categories exactly once (first launch). */
    suspend fun ensureSeeded() {
        if (categoryDao.count() == 0) {
            val now = System.currentTimeMillis()
            categoryDao.upsertAll(Categories.seeds().map { it.toEntity(now) })
        }
    }

    // ------------------------------------------------------------------ transactions

    /**
     * Creates or updates a payment. If the chosen category differs from what the merchant
     * would have been guessed as (its rule, or the type's "Other"), the merchant rule is
     * learned and the previous rule state is returned for Undo.
     */
    suspend fun saveTransaction(
        id: String?,
        type: TxnType,
        amountPaise: Long,
        merchant: String,
        categoryId: String,
        note: String,
        timestamp: Long,
    ): SaveTxnResult {
        val now = System.currentTimeMillis()
        val cleanMerchant = merchant.trim().take(60)
        val cleanNote = note.trim().take(200)
        val txnId = id ?: UUID.randomUUID().toString()
        val existing = if (id != null) txnDao.getAnyById(id) else null
        val entity = TransactionEntity(
            id = txnId,
            type = type.key,
            amountPaise = amountPaise,
            merchant = cleanMerchant,
            categoryId = categoryId,
            note = cleanNote,
            timestamp = timestamp,
            autopayId = existing?.autopayId,
            source = existing?.source ?: "manual",
            externalRef = existing?.externalRef,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            deletedAt = null,
        )
        val ruleBefore = learnRule(cleanMerchant, type, categoryId)
        txnDao.upsert(entity)
        return SaveTxnResult(txnId, ruleBefore)
    }

    private suspend fun learnRule(merchant: String, type: TxnType, categoryId: String): RuleBefore? {
        val key = merchantKey(merchant)
        if (key.isEmpty()) return null
        val existing = ruleDao.get(key)
        val guessed = existing?.categoryId ?: Categories.otherFor(type)
        if (categoryId == guessed) return null
        ruleDao.upsert(
            MerchantRuleEntity(key, merchant.trim().take(60), categoryId, System.currentTimeMillis())
        )
        return RuleBefore(key, existing?.toModel())
    }

    suspend fun restoreRule(before: RuleBefore?) {
        if (before == null) return
        val previous = before.previous
        if (previous != null) {
            ruleDao.upsert(MerchantRuleEntity(previous.merchantKey, previous.merchantDisplay, previous.categoryId, System.currentTimeMillis()))
        } else {
            ruleDao.delete(before.key)
        }
    }

    /** Re-files a transaction immediately (Receipt chips). Returns what Undo needs. */
    /**
     * Moves a payment to another category **for this payment only** — the merchant's remembered
     * rule is left untouched. Recategorising in the Receipt offers an explicit "Always" action
     * when the user wants future payments to follow.
     */
    suspend fun recategorize(txnId: String, newCategoryId: String): RecategorizeUndo? {
        val txn = txnDao.getActiveById(txnId) ?: return null
        if (txn.categoryId == newCategoryId) return null
        txnDao.upsert(txn.copy(categoryId = newCategoryId, updatedAt = System.currentTimeMillis()))
        return RecategorizeUndo(txnId, txn.categoryId, ruleBefore = null)
    }

    suspend fun undoRecategorize(undo: RecategorizeUndo) {
        val txn = txnDao.getAnyById(undo.txnId) ?: return
        txnDao.upsert(txn.copy(categoryId = undo.previousCategoryId, updatedAt = System.currentTimeMillis()))
        restoreRule(undo.ruleBefore)
    }

    suspend fun softDeleteTxn(id: String) {
        val now = System.currentTimeMillis()
        txnDao.softDelete(id, now)
    }

    /** Restores a transaction's editable fields to a previous snapshot (used by Undo). */
    suspend fun overwriteTxn(previous: Txn) {
        val existing = txnDao.getAnyById(previous.id) ?: return
        txnDao.upsert(
            existing.copy(
                type = previous.type.key,
                amountPaise = previous.amountPaise,
                merchant = previous.merchant,
                categoryId = previous.categoryId,
                note = previous.note,
                timestamp = previous.timestamp,
                updatedAt = System.currentTimeMillis(),
            )
        )
    }

    /**
     * Brings a soft-deleted payment back from the "Recently deleted" bin (or Undo). If its label
     * was removed in the meantime it lands under Other, and a link to an autopay that no longer
     * exists is cleared — so a restored payment is always fully part of the ledger.
     */
    suspend fun restoreTxn(id: String) {
        val now = System.currentTimeMillis()
        val txn = txnDao.getAnyById(id) ?: return
        val type = TxnType.fromKey(txn.type)
        val activeCats = categoryDao.getAll().map { it.id }.toSet()
        var catId = txn.categoryId
        if (catId !in activeCats) {
            val other = Categories.otherFor(type)
            if (other !in activeCats) {
                categoryDao.upsert(CategoryEntity(other, "Other", type.key, true, 99, now, now, null))
            }
            catId = other
        }
        val autopayAlive = txn.autopayId?.let { autopayDao.getActiveById(it) != null } ?: true
        txnDao.upsert(
            txn.copy(
                categoryId = catId,
                autopayId = if (autopayAlive) txn.autopayId else null,
                deletedAt = null,
                updatedAt = now,
            )
        )
    }

    suspend fun getActiveTxn(id: String): Txn? = txnDao.getActiveById(id)?.toModel()

    suspend fun activeTransactions(): List<Txn> = txnDao.getAllActive().map { it.toModel() }

    /** Copies a transaction with "now" as its date. Returns the new id. */
    suspend fun duplicateTxn(id: String, nowMillis: Long = System.currentTimeMillis()): String? {
        val txn = txnDao.getActiveById(id) ?: return null
        val newId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        txnDao.upsert(
            txn.copy(
                id = newId,
                timestamp = nowMillis,
                autopayId = null,
                createdAt = now,
                updatedAt = now,
                deletedAt = null,
            )
        )
        return newId
    }

    // ------------------------------------------------------------------ autopay

    /** Creates (id == null) or updates an autopay plan. Returns the plan id. */
    suspend fun saveAutopay(
        id: String?,
        name: String,
        amountPaise: Long,
        categoryId: String,
        billingDay: Int,
        reminderEnabled: Boolean,
        today: LocalDate,
        type: TxnType = TxnType.EXPENSE,
        intervalMonths: Int = 1,
        nextDue: LocalDate? = null,
    ): String {
        val now = System.currentTimeMillis()
        val cleanName = name.trim().take(60)
        val day = billingDay.coerceIn(1, 31)
        val step = intervalMonths.coerceIn(0, 60)
        if (id != null) {
            val existing = autopayDao.getActiveById(id) ?: return id
            // The sheet already resolved the next due date (kept, nudged, or picked). Fallback for
            // callers that don't pass one: recompute only when the schedule itself changed.
            val nextDueEpoch = (nextDue ?: if (existing.billingDay != day || existing.paused || existing.type != type.key) {
                Dates.nextDueOnOrAfter(today, day)
            } else {
                LocalDate.ofEpochDay(existing.nextDueEpochDay)
            }).toEpochDay()
            autopayDao.upsert(
                existing.copy(
                    name = cleanName,
                    amountPaise = amountPaise,
                    categoryId = categoryId,
                    billingDay = day,
                    nextDueEpochDay = nextDueEpoch,
                    reminderEnabled = reminderEnabled,
                    updatedAt = now,
                    type = type.key,
                    intervalMonths = step,
                    // A one-time plan stays completed when edited; switching it to a repeating
                    // schedule revives it as an active plan.
                    completedAt = if (step == 0) existing.completedAt else null,
                )
            )
            return id
        }
        val newId = UUID.randomUUID().toString()
        autopayDao.upsert(
            AutopayEntity(
                id = newId,
                name = cleanName,
                amountPaise = amountPaise,
                categoryId = categoryId,
                billingDay = day,
                nextDueEpochDay = (nextDue ?: Dates.nextDueOnOrAfter(today, day)).toEpochDay(),
                paused = false,
                reminderEnabled = reminderEnabled,
                lastPaidAt = null,
                createdAt = now,
                updatedAt = now,
                deletedAt = null,
                type = type.key,
                intervalMonths = step,
            )
        )
        return newId
    }

    /** Pauses or resumes a plan. Resuming moves next due to the next occurrence on/after today. Returns prior state. */
    suspend fun setPaused(id: String, paused: Boolean, today: LocalDate): Autopay? {
        val a = autopayDao.getActiveById(id) ?: return null
        if (a.completedAt != null || a.paused == paused) return null
        val nextDue = if (paused) a.nextDueEpochDay
        else Dates.firstDueFrom(LocalDate.ofEpochDay(a.nextDueEpochDay), a.billingDay, today, a.intervalMonths).toEpochDay()
        autopayDao.setPaused(id, paused, nextDue, System.currentTimeMillis())
        return a.toModel()
    }

    suspend fun restoreAutopay(autopay: Autopay) {
        autopayDao.upsert(autopay.toEntity(System.currentTimeMillis()))
    }

    /**
     * Skips one renewal, logging nothing: the due date moves to the next occurrence after
     * [today] (so skipping an overdue plan brings it current rather than leaving it in the past).
     * A one-time plan is simply marked done. Returns the plan as it was before, for Undo.
     */
    suspend fun skipAutopay(id: String, today: LocalDate = Dates.today()): Autopay? {
        val a = autopayDao.getActiveById(id) ?: return null
        if (a.paused || a.completedAt != null) return null
        val now = System.currentTimeMillis()
        if (a.isOneTime) {
            autopayDao.setCompletedAt(id, now, now)
            return a.toModel()
        }
        val next = Dates.nextDueAfterHandled(LocalDate.ofEpochDay(a.nextDueEpochDay), a.billingDay, today, a.intervalMonths)
        autopayDao.setNextDue(id, next.toEpochDay(), now)
        return a.toModel()
    }

    /**
     * Brings a soft-deleted plan back from the "Recently deleted" bin. A plan whose renewal
     * date passed while it was deleted is rolled forward to its next occurrence on or after
     * today, so its reminders fire again instead of sitting in the past.
     */
    suspend fun restoreDeletedAutopay(id: String) {
        val now = System.currentTimeMillis()
        val a = autopayDao.getAnyById(id) ?: return
        val today = Dates.today()
        autopayDao.restore(id, now)
        if (!a.paused && a.completedAt == null && a.nextDueEpochDay < today.toEpochDay()) {
            val rolled = Dates.firstDueFrom(LocalDate.ofEpochDay(a.nextDueEpochDay), a.billingDay, today, a.intervalMonths).toEpochDay()
            autopayDao.setNextDue(id, rolled, now)
        }
    }

    suspend fun deleteAutopay(id: String): AutopayDeleteUndo? {
        val a = autopayDao.getActiveById(id) ?: return null
        val linked = txnDao.linkedIds(id)
        val now = System.currentTimeMillis()
        db.withTransaction {
            autopayDao.softDelete(id, now)
            txnDao.clearAutopayLinks(id, now)
        }
        return AutopayDeleteUndo(a.toModel(), linked)
    }

    suspend fun undoDeleteAutopay(undo: AutopayDeleteUndo) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            autopayDao.restore(undo.autopay.id, now)
            if (undo.linkedTxnIds.isNotEmpty()) txnDao.relink(undo.linkedTxnIds, undo.autopay.id, now)
        }
    }

    /**
     * Marks a plan paid: creates a linked payment and advances next due from the scheduled date,
     * rolled forward past [today] so an overdue plan comes current in one go.
     * [amountPaise] overrides the plan's amount for this one payment (a price change), leaving
     * the plan itself untouched.
     */
    suspend fun markPaid(
        autopayId: String,
        categoryId: String,
        note: String,
        payTimestamp: Long,
        amountPaise: Long? = null,
        today: LocalDate = Dates.today(),
    ): MarkPaidResult? {
        val a = autopayDao.getActiveById(autopayId) ?: return null
        if (a.paused || a.completedAt != null) return null
        val paid = amountPaise?.takeIf { it > 0 } ?: a.amountPaise
        val now = System.currentTimeMillis()
        val scheduled = LocalDate.ofEpochDay(a.nextDueEpochDay)
        // A one-time plan keeps its date and simply completes; repeating plans move on.
        val nextEpochDay = if (a.isOneTime) a.nextDueEpochDay
        else Dates.nextDueAfterHandled(scheduled, a.billingDay, today, a.intervalMonths).toEpochDay()
        val txnId = UUID.randomUUID().toString()
        val txn = TransactionEntity(
            id = txnId,
            type = a.type,
            amountPaise = paid,
            merchant = a.name,
            categoryId = categoryId,
            note = note.trim().take(200),
            timestamp = payTimestamp,
            autopayId = a.id,
            source = "manual",
            externalRef = null,
            createdAt = now,
            updatedAt = now,
            deletedAt = null,
        )
        db.withTransaction {
            txnDao.upsert(txn)
            autopayDao.applyPayment(a.id, nextEpochDay, now, categoryId, now)
            if (a.isOneTime) autopayDao.setCompletedAt(a.id, now, now)
        }
        return MarkPaidResult(txnId, a.id, a.nextDueEpochDay, a.lastPaidAt, a.categoryId)
    }

    suspend fun undoMarkPaid(result: MarkPaidResult) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            txnDao.softDelete(result.txnId, now)
            autopayDao.applyPayment(result.autopayId, result.previousNextDue, result.previousLastPaid, result.previousCategoryId, now)
            // Re-opens a one-time plan that this payment completed (no-op for repeating plans).
            autopayDao.setCompletedAt(result.autopayId, null, now)
        }
    }

    /**
     * Adds rows read from a Paper Ledger CSV export as new payments. Labels are matched by name
     * and type against existing ones (case-insensitive); anything unknown lands under Other of
     * the same type. Merchant rules and autopay links are left alone, and every row is new.
     */
    suspend fun importTransactions(rows: List<CsvImportRow>): Int {
        if (rows.isEmpty()) return 0
        val now = System.currentTimeMillis()
        return db.withTransaction {
            val categories = categoryDao.getAll()
            val ensured = HashSet<String>()
            suspend fun resolve(type: TxnType, name: String): String {
                val clean = name.trim()
                if (clean.isNotEmpty()) {
                    val match = categories.firstOrNull { it.type == type.key && it.name.equals(clean, ignoreCase = true) }
                    if (match != null) return match.id
                }
                val other = Categories.otherFor(type)
                if (ensured.add(other) && categories.none { it.id == other }) {
                    categoryDao.upsert(CategoryEntity(other, "Other", type.key, true, 99, now, now, null))
                }
                return other
            }
            for (r in rows) {
                txnDao.upsert(
                    TransactionEntity(
                        id = UUID.randomUUID().toString(),
                        type = r.type.key,
                        amountPaise = r.amountPaise,
                        merchant = r.merchant,
                        categoryId = resolve(r.type, r.categoryName),
                        note = r.note,
                        timestamp = r.timestamp,
                        autopayId = null,
                        source = "csv",
                        externalRef = null,
                        createdAt = now,
                        updatedAt = now,
                        deletedAt = null,
                    )
                )
            }
            rows.size
        }
    }

    // ------------------------------------------------------------------ categories

    suspend fun addCategory(name: String, type: TxnType): String? {
        val clean = name.trim().take(24)
        if (clean.isEmpty()) return null
        val all = categoryDao.getAll()
        if (all.any { it.type == type.key && it.name.equals(clean, ignoreCase = true) }) return null
        val id = "cat_" + UUID.randomUUID()
        val order = (all.filter { it.type == type.key }.maxOfOrNull { it.sortOrder } ?: -1) + 1
        val now = System.currentTimeMillis()
        categoryDao.upsert(CategoryEntity(id, clean, type.key, isSeed = false, sortOrder = order, createdAt = now, updatedAt = now, deletedAt = null))
        return id
    }

    suspend fun renameCategory(id: String, newName: String): Boolean {
        val clean = newName.trim().take(24)
        if (clean.isEmpty()) return false
        val all = categoryDao.getAll()
        val target = all.firstOrNull { it.id == id } ?: return false
        if (all.any { it.id != id && it.type == target.type && it.name.equals(clean, ignoreCase = true) }) return false
        categoryDao.rename(id, clean, System.currentTimeMillis())
        return true
    }

    /** Deletes a category; anything using it is moved to Other of the same type. */
    suspend fun deleteCategory(id: String) {
        val all = categoryDao.getAll()
        val target = all.firstOrNull { it.id == id } ?: return
        val type = TxnType.fromKey(target.type)
        val otherId = Categories.otherFor(type)
        if (id == otherId) return
        val now = System.currentTimeMillis()
        db.withTransaction {
            if (all.none { it.id == otherId }) {
                categoryDao.upsert(CategoryEntity(otherId, "Other", type.key, true, 99, now, now, null))
            }
            categoryDao.reassignTransactions(id, otherId, now)
            categoryDao.reassignAutopays(id, otherId, now)
            categoryDao.deleteRulesFor(id)
            categoryDao.softDelete(id, now)
        }
    }

    // ------------------------------------------------------------------ merchant rules

    suspend fun setRule(merchantKey: String, display: String, categoryId: String) {
        ruleDao.upsert(MerchantRuleEntity(merchantKey, display.trim(), categoryId, System.currentTimeMillis()))
    }

    suspend fun deleteRule(merchantKey: String) {
        ruleDao.delete(merchantKey)
    }

    // ------------------------------------------------------------------ sample / prototype helpers

    /** Replaces the ledger with the approved boards' December figures, anchored to today's month. */
    suspend fun loadSample(today: LocalDate, zone: ZoneId = ZoneId.systemDefault()) {
        val seed = SampleData.build(today, zone)
        val now = System.currentTimeMillis()
        db.withTransaction {
            txnDao.deleteAll()
            autopayDao.deleteAll()
            ruleDao.deleteAll()
            categoryDao.upsertAll(Categories.seeds().map { it.toEntity(now) })
            txnDao.upsertAll(seed.transactions.map { it.toEntity(now) })
            autopayDao.upsertAll(seed.autopays.map { it.toEntity(now) })
            ruleDao.upsertAll(seed.rules.map { it.toEntity(now) })
        }
    }

    /**
     * Replaces the whole ledger with a verified backup (from Settings → Data → Restore backup).
     * The backup's categories are kept; the two "Other" fallbacks are ensured so nothing can be
     * orphaned. Everything is one transaction: either the whole backup lands or nothing changes.
     */
    suspend fun restoreBackup(backup: LedgerSnapshot) {
        val now = System.currentTimeMillis()
        val cats = backup.categories.toMutableList()
        for (type in TxnType.entries) {
            val other = Categories.otherFor(type)
            if (cats.none { it.id == other }) cats.add(Category(other, "Other", type, true, 99))
        }
        val catIds = cats.map { it.id }.toSet()
        val fixedTxns = backup.transactions.map { t ->
            if (t.categoryId in catIds) t else t.copy(categoryId = Categories.otherFor(t.type))
        }
        val todayEpoch = Dates.today().toEpochDay()
        val fixedPlans = backup.autopays.map { a ->
            val cat = if (a.categoryId in catIds) a.categoryId else Categories.otherFor(a.type)
            // An active plan from an old backup whose renewal has passed is rolled forward (by
            // its own interval) so its reminders fire again instead of sitting in the past.
            val due = if (!a.paused && a.completedAt == null && a.nextDueEpochDay < todayEpoch) {
                Dates.firstDueFrom(LocalDate.ofEpochDay(a.nextDueEpochDay), a.billingDay, LocalDate.ofEpochDay(todayEpoch), a.intervalMonths).toEpochDay()
            } else a.nextDueEpochDay
            a.copy(categoryId = cat, nextDueEpochDay = due)
        }
        val fixedRules = backup.rules.filter { it.merchantKey.isNotBlank() && it.categoryId in catIds }
        db.withTransaction {
            txnDao.deleteAll()
            autopayDao.deleteAll()
            ruleDao.deleteAll()
            categoryDao.deleteAll()
            categoryDao.upsertAll(cats.map { it.toEntity(now) })
            txnDao.upsertAll(fixedTxns.map { it.toEntity(now) })
            autopayDao.upsertAll(fixedPlans.map { it.toEntity(now) })
            ruleDao.upsertAll(fixedRules.map { it.toEntity(now) })
        }
    }

    /** Wipes everything the user has entered and re-seeds the default categories. */
    suspend fun purgeDeletedTxns() {
        txnDao.purgeDeleted()
    }

    suspend fun purgeDeletedAutopays() {
        autopayDao.purgeDeleted()
    }

    suspend fun resetEverything() {
        val now = System.currentTimeMillis()
        db.withTransaction {
            txnDao.deleteAll()
            autopayDao.deleteAll()
            ruleDao.deleteAll()
            // Remove custom categories as well; defaults are re-seeded.
            categoryDao.getAll().forEach { if (!it.isSeed) categoryDao.softDelete(it.id, now) }
            categoryDao.upsertAll(Categories.seeds().map { it.toEntity(now) })
        }
    }
}

// ---------------------------------------------------------------------- mappers

private fun CategoryEntity.toModel() = Category(id, name, TxnType.fromKey(type), isSeed, sortOrder)

private fun Category.toEntity(now: Long) = CategoryEntity(id, name, type.key, isSeed, sortOrder, now, now, null)

internal fun TransactionEntity.toModel() = Txn(
    id = id,
    type = TxnType.fromKey(type),
    amountPaise = amountPaise,
    merchant = merchant,
    categoryId = categoryId,
    note = note,
    timestamp = timestamp,
    autopayId = autopayId,
    source = source,
)

private fun Txn.toEntity(now: Long) = TransactionEntity(
    id = id,
    type = type.key,
    amountPaise = amountPaise,
    merchant = merchant,
    categoryId = categoryId,
    note = note,
    timestamp = timestamp,
    autopayId = autopayId,
    source = source,
    externalRef = null,
    createdAt = now,
    updatedAt = now,
    deletedAt = null,
)

private fun AutopayEntity.toModel() = Autopay(
    id, name, amountPaise, categoryId, billingDay, nextDueEpochDay, paused, reminderEnabled, lastPaidAt,
    type = TxnType.fromKey(type),
    intervalMonths = intervalMonths.coerceIn(0, 60),
    completedAt = completedAt,
)

private fun Autopay.toEntity(now: Long) = AutopayEntity(
    id = id,
    name = name,
    amountPaise = amountPaise,
    categoryId = categoryId,
    billingDay = billingDay,
    nextDueEpochDay = nextDueEpochDay,
    paused = paused,
    reminderEnabled = reminderEnabled,
    lastPaidAt = lastPaidAt,
    createdAt = now,
    updatedAt = now,
    deletedAt = null,
    type = type.key,
    intervalMonths = intervalMonths.coerceIn(0, 60),
    completedAt = completedAt,
)

private fun MerchantRuleEntity.toModel() = MerchantRule(merchantKey, merchantDisplay, categoryId)

private fun MerchantRule.toEntity(now: Long) = MerchantRuleEntity(merchantKey, merchantDisplay, categoryId, now)

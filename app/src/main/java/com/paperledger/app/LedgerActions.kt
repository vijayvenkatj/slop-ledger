package com.paperledger.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.paperledger.core.data.BackupPlanSettings
import com.paperledger.core.data.CsvImportRow
import com.paperledger.core.data.LedgerRepository
import com.paperledger.core.data.SettingsRepository
import com.paperledger.core.date.Dates
import com.paperledger.core.design.SnackbarController
import com.paperledger.core.haptics.HapticsController
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.model.MerchantRule
import com.paperledger.core.model.TxnType
import com.paperledger.core.money.Money
import com.paperledger.core.reminders.Notifications
import com.paperledger.core.reminders.ReminderScheduler
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class LedgerActions(
    private val context: Context,
    private val repository: LedgerRepository,
    private val settings: SettingsRepository,
    private val store: LedgerStore,
    private val reminders: ReminderScheduler,
    private val backups: BackupWriter,
    private val haptics: HapticsController,
    private val snackbar: SnackbarController,
    private val clock: TodayClock,
    private val scope: CoroutineScope,
) {
    private val zone: ZoneId get() = clock.zone

    private fun reschedule() {
        scope.launch { runCatching { reminders.scheduleAll() } }
    }

    private suspend fun rescheduleNow() {
        runCatching { reminders.scheduleAll() }
    }

    fun savePayment(
        editId: String?,
        type: TxnType,
        amountPaise: Long,
        merchant: String,
        categoryId: String,
        note: String,
        timestamp: Long,
        onSaved: () -> Unit,
    ) {
        scope.launch {
            val previous = if (editId != null) repository.getActiveTxn(editId) else null
            val result = repository.saveTransaction(
                id = editId,
                type = type,
                amountPaise = amountPaise,
                merchant = merchant,
                categoryId = categoryId,
                note = note,
                timestamp = timestamp,
            )
            onSaved()
            snackbar.show(
                message = if (editId == null) "Payment saved" else "Payment updated",
                actionLabel = "Undo",
                onAction = {
                    scope.launch {
                        if (previous != null) {
                            repository.overwriteTxn(previous)
                        } else {
                            repository.softDeleteTxn(result.id)
                        }
                        repository.restoreRule(result.ruleBefore)
                        if (previous == null) {
                            Notifications.cancelConfirmation(context)
                        }
                    }
                },
            )
            if (store.settings.value.paymentConfirmationEnabled) {
                postConfirmation(result.id)
            }
        }
    }

    private suspend fun postConfirmation(txnId: String) {
        val txn = repository.getActiveTxn(txnId) ?: return
        val snap = repository.snapshot.first()
        val cat = snap.categories.firstOrNull { it.id == txn.categoryId }?.name ?: "Other"
        val amount = Money.formatRupees(txn.amountPaise)
        val who = txn.merchant.trim()
        val title = when {
            txn.type == TxnType.INCOME && who.isNotEmpty() -> "$amount from $who, under $cat"
            txn.type == TxnType.INCOME -> "$amount income, under $cat"
            who.isNotEmpty() -> "$amount at $who, under $cat"
            else -> "$amount under $cat"
        }
        val today = Dates.today(zone)
        val day = Dates.dateOfMillis(txn.timestamp, zone)
        val dayTxns = snap.transactions.filter {
            Dates.dateOfMillis(it.timestamp, zone) == day && it.type == txn.type
        }
        val dayTotal = Money.formatRupees(dayTxns.sumOf { it.amountPaise })
        val body = when {
            txn.type == TxnType.INCOME && day == today -> "Saved. Today's income is now $dayTotal."
            txn.type == TxnType.INCOME -> "Saved. ${Dates.formatShortDate(txn.timestamp, today, zone)} income is now $dayTotal."
            day == today -> "Saved. Today's total is now $dayTotal."
            else -> "Saved. ${Dates.formatShortDate(txn.timestamp, today, zone)} total is now $dayTotal."
        }
        Notifications.postPaymentConfirmation(context, title, body)
    }

    fun recategorize(txnId: String, categoryId: String) {
        scope.launch {
            val undo = repository.recategorize(txnId, categoryId) ?: return@launch
            val name = store.snapshot.value?.categories?.firstOrNull { it.id == categoryId }?.name ?: "Other"
            snackbar.show(
                message = "Moved to $name",
                actionLabel = "Undo",
                onAction = { scope.launch { repository.undoRecategorize(undo) } },
            )
        }
    }

    fun updateNote(txnId: String, note: String) {
        scope.launch {
            val previous = repository.getActiveTxn(txnId) ?: return@launch
            val clean = note.trim().take(200)
            if (previous.note == clean) return@launch
            repository.overwriteTxn(previous.copy(note = clean))
            snackbar.show(
                message = if (clean.isEmpty()) "Note removed" else "Note saved",
                actionLabel = "Undo",
                onAction = { scope.launch { repository.overwriteTxn(previous) } },
            )
        }
    }

    fun duplicateTxn(txnId: String, onCreated: (String) -> Unit) {
        scope.launch {
            val newId = repository.duplicateTxn(txnId) ?: return@launch
            onCreated(newId)
            snackbar.show(
                message = "Payment duplicated",
                actionLabel = "Undo",
                onAction = { scope.launch { repository.softDeleteTxn(newId) } },
            )
        }
    }

    fun deleteTxn(txnId: String, onDeleted: () -> Unit) {
        scope.launch {
            repository.softDeleteTxn(txnId)
            onDeleted()
            snackbar.show(
                message = "Payment deleted",
                actionLabel = "Undo",
                onAction = { scope.launch { repository.restoreTxn(txnId) } },
            )
        }
    }

    fun markPaid(
        autopayId: String,
        categoryId: String,
        note: String,
        payTimestamp: Long,
        amountPaise: Long? = null,
        onDone: () -> Unit,
    ) {
        scope.launch {
            val result = repository.markPaid(
                autopayId, categoryId, note, payTimestamp, amountPaise, today = Dates.today(zone),
            ) ?: return@launch
            val plan = store.snapshot.value?.autopays?.firstOrNull { it.id == autopayId }
            val name = plan?.name ?: "Autopay"
            val income = plan?.type == TxnType.INCOME
            val oneTime = plan?.isOneTime == true
            Notifications.cancelAutopay(context, autopayId)
            onDone()
            reschedule()
            snackbar.show(
                message = when {
                    oneTime -> "$name completed"
                    income -> "$name marked received"
                    else -> "$name marked paid"
                },
                actionLabel = "Undo",
                onAction = {
                    scope.launch {
                        repository.undoMarkPaid(result)
                        rescheduleNow()
                    }
                },
            )
        }
    }

    fun setAutopayPaused(autopayId: String, paused: Boolean, onDone: (() -> Unit)? = null) {
        scope.launch {
            val previous = repository.setPaused(autopayId, paused, Dates.today(zone)) ?: return@launch
            if (paused) Notifications.cancelAutopay(context, autopayId)
            rescheduleNow()
            onDone?.invoke()
            snackbar.show(
                message = if (paused) "${previous.name} paused" else "${previous.name} resumed",
                actionLabel = "Undo",
                onAction = {
                    scope.launch {
                        repository.restoreAutopay(previous)
                        if (!previous.paused) Notifications.cancelAutopay(context, previous.id)
                        rescheduleNow()
                    }
                },
            )
        }
    }

    fun skipAutopay(autopayId: String) {
        scope.launch {
            val today = Dates.today(zone)
            val previous = repository.skipAutopay(autopayId, today) ?: return@launch
            Notifications.cancelAutopay(context, autopayId)
            reschedule()
            val message = if (previous.isOneTime) "${previous.name} skipped · marked done" else {
                val next = Dates.nextDueAfterHandled(
                    LocalDate.ofEpochDay(previous.nextDueEpochDay), previous.billingDay, today, previous.intervalMonths,
                )
                "${previous.name} skipped · next on ${Dates.formatDayMonth(next)}"
            }
            snackbar.show(
                message = message,
                actionLabel = "Undo",
                onAction = {
                    scope.launch {
                        repository.restoreAutopay(previous)
                        rescheduleNow()
                    }
                },
            )
        }
    }

    fun saveAutopay(
        editId: String?,
        name: String,
        amountPaise: Long,
        categoryId: String,
        billingDay: Int,
        reminderEnabled: Boolean,
        type: TxnType = TxnType.EXPENSE,
        intervalMonths: Int = 1,
        nextDue: LocalDate? = null,
        onSaved: () -> Unit,
    ) {
        scope.launch {
            val today = Dates.today(zone)
            repository.saveAutopay(
                editId, name, amountPaise, categoryId, billingDay, reminderEnabled, today, type, intervalMonths, nextDue,
            )
            rescheduleNow()
            onSaved()
            val noun = if (type == TxnType.INCOME) "Income" else "Autopay"
            snackbar.show(if (editId == null) "$noun added" else "$noun saved")
        }
    }

    fun deleteAutopay(autopayId: String, onDeleted: () -> Unit) {
        scope.launch {
            val undo = repository.deleteAutopay(autopayId) ?: return@launch
            Notifications.cancelAutopay(context, autopayId)
            rescheduleNow()
            onDeleted()
            snackbar.show(
                message = "${undo.autopay.name} deleted",
                actionLabel = "Undo",
                onAction = {
                    scope.launch {
                        repository.undoDeleteAutopay(undo)
                        rescheduleNow()
                    }
                },
            )
        }
    }

    fun setMonthlyBudget(paise: Long) {
        scope.launch { settings.setMonthlyBudget(paise) }
    }

    fun setCategoryBudget(categoryId: String, paise: Long) {
        scope.launch { settings.setCategoryBudget(categoryId, paise) }
    }

    fun setSavingsTarget(paise: Long) {
        scope.launch { settings.setSavingsTarget(paise) }
    }

    fun setAppLock(enabled: Boolean) {
        scope.launch { settings.setAppLock(enabled) }
    }

    fun setBackupFolder(uri: Uri?) {
        scope.launch {
            if (uri == null) {
                settings.setBackupFolder(null)
                return@launch
            }
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            settings.setBackupFolder(uri.toString())
            val snap = store.snapshot.value
            if (snap != null && backups.write(uri.toString(), snap)) {
                snackbar.show("Automatic backup on")
            } else {
                settings.setBackupFolder(null)
                snackbar.show("Couldn't use that folder")
            }
        }
    }

    fun importCsv(rows: List<CsvImportRow>, onResult: (Boolean) -> Unit) {
        scope.launch {
            val count = runCatching { repository.importTransactions(rows) }.getOrNull()
            if (count == null) {
                onResult(false)
                return@launch
            }
            onResult(true)
            snackbar.show("$count ${if (count == 1) "payment" else "payments"} imported")
        }
    }

    fun backupNow() {
        scope.launch {
            val folder = runCatching { settings.settings.first().backupFolderUri }.getOrNull()
            val snap = store.snapshot.value
            if (folder == null || snap == null) return@launch
            val ok = backups.write(folder, snap)
            snackbar.show(if (ok) "Backup saved" else "Couldn't save the backup")
        }
    }

    fun setHaptics(enabled: Boolean) {
        haptics.userEnabled = enabled
        scope.launch { settings.setHaptics(enabled) }
    }

    fun setAutopayReminders(enabled: Boolean) {
        scope.launch {
            settings.setAutopayReminders(enabled)
            rescheduleNow()
        }
    }

    fun setDailyReminder(enabled: Boolean, minutes: Int) {
        scope.launch {
            settings.setDailyMinutes(minutes)
            settings.setDailyEnabled(enabled)
            rescheduleNow()
        }
    }

    fun setPaymentConfirmation(enabled: Boolean) {
        scope.launch { settings.setPaymentConfirmation(enabled) }
    }

    fun addCategory(name: String, type: TxnType, onResult: (Boolean) -> Unit) {
        scope.launch {
            val id = repository.addCategory(name, type)
            onResult(id != null)
            if (id != null) snackbar.show("${name.trim()} added")
        }
    }

    fun renameCategory(id: String, newName: String, onResult: (Boolean) -> Unit) {
        scope.launch {
            val ok = repository.renameCategory(id, newName)
            onResult(ok)
            if (ok) snackbar.show("Renamed to ${newName.trim()}")
        }
    }

    fun deleteCategory(id: String) {
        scope.launch {
            val name = store.snapshot.value?.categories?.firstOrNull { it.id == id }?.name ?: "Label"
            repository.deleteCategory(id)
            snackbar.show("$name removed")
        }
    }

    fun setRule(merchantKey: String, display: String, categoryId: String, previous: MerchantRule?) {
        scope.launch {
            repository.setRule(merchantKey, display, categoryId)
            val name = store.snapshot.value?.categories?.firstOrNull { it.id == categoryId }?.name ?: "Other"
            snackbar.show(
                message = "Next time, $display goes under $name.",
                actionLabel = "Undo",
                onAction = {
                    scope.launch {
                        if (previous != null) repository.setRule(previous.merchantKey, previous.merchantDisplay, previous.categoryId)
                        else repository.deleteRule(merchantKey)
                    }
                },
            )
        }
    }

    fun deleteRule(rule: MerchantRule) {
        scope.launch {
            repository.deleteRule(rule.merchantKey)
            snackbar.show(
                message = "Forgot ${rule.merchantDisplay}",
                actionLabel = "Undo",
                onAction = {
                    scope.launch { repository.setRule(rule.merchantKey, rule.merchantDisplay, rule.categoryId) }
                },
            )
        }
    }

    fun restoreDeletedTxn(id: String) {
        scope.launch {
            repository.restoreTxn(id)
            val txn = repository.getActiveTxn(id)
            val name = txn?.merchant?.trim()?.takeIf { it.isNotEmpty() }
                ?: store.snapshot.value?.categories?.firstOrNull { it.id == txn?.categoryId }?.name
                ?: "Payment"
            snackbar.show("$name restored")
        }
    }

    fun restoreDeletedAutopay(id: String) {
        scope.launch {
            val name = store.deletedAutopays.value.firstOrNull { it.id == id }?.name ?: "Autopay"
            repository.restoreDeletedAutopay(id)
            rescheduleNow()
            snackbar.show("$name restored")
        }
    }

    fun purgeDeletedTxns() {
        scope.launch {
            repository.purgeDeletedTxns()
            snackbar.show("Deleted payments cleared")
        }
    }

    fun purgeDeletedAutopays() {
        scope.launch {
            repository.purgeDeletedAutopays()
            snackbar.show("Deleted plans cleared")
        }
    }

    fun restoreBackup(backup: LedgerSnapshot, plan: BackupPlanSettings?, onResult: (Boolean) -> Unit) {
        scope.launch {
            val oldPlanIds = store.snapshot.value?.autopays?.map { it.id }.orEmpty()
            val ok = runCatching {
                repository.restoreBackup(backup)
                val current = settings.settings.first()
                val labelIds = backup.categories.map { it.id }.toSet()
                val monthly = plan?.monthlyBudgetPaise ?: current.monthlyBudgetPaise
                val cats = (plan?.categoryBudgets ?: current.categoryBudgets).filterKeys { it in labelIds }
                settings.setBudgets(monthly, cats)
                settings.setSavingsTarget(plan?.monthlySavingsTargetPaise ?: current.monthlySavingsTargetPaise)
            }.isSuccess
            if (!ok) {
                onResult(false)
                return@launch
            }
            oldPlanIds.forEach { Notifications.cancelAutopay(context, it) }
            rescheduleNow()
            onResult(true)
            snackbar.show("Backup restored")
        }
    }

    fun loadSample() {
        scope.launch {
            repository.loadSample(Dates.today(zone), zone)
            settings.setBudgets(0L, emptyMap())
            settings.setSavingsTarget(0L)
            rescheduleNow()
            snackbar.show("Sample ledger loaded")
        }
    }

    fun resetEverything() {
        scope.launch {
            repository.resetEverything()
            settings.setBudgets(0L, emptyMap())
            settings.setSavingsTarget(0L)
            rescheduleNow()
            snackbar.show("Ledger cleared")
        }
    }
}

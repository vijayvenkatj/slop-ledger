package com.paperledger.ui

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.paperledger.PaperLedgerApp
import com.paperledger.core.data.LedgerSettings
import com.paperledger.core.data.LedgerRepository
import com.paperledger.core.date.Dates
import com.paperledger.core.design.SnackbarController
import com.paperledger.core.model.Autopay
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.model.MerchantRule
import com.paperledger.core.model.Txn
import com.paperledger.core.model.TxnType
import com.paperledger.core.money.Money
import com.paperledger.core.reminders.Notifications
import com.paperledger.di.AppContainer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import android.content.Intent
import android.net.Uri
import com.paperledger.core.data.AutoBackup
import com.paperledger.core.data.Exporter
import com.paperledger.widget.LedgerWidgetBase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.withContext
import com.paperledger.core.data.BackupPlanSettings
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import com.paperledger.core.domain.WidgetMath
import com.paperledger.core.data.CsvImportRow

/**
 * One view model for the whole single-activity app. Holds the reactive snapshot and settings,
 * and owns every mutation so the snackbar's Undo always closes over the exact previous state.
 */
class MainViewModel(
    private val app: Application,
    private val container: AppContainer,
) : ViewModel() {

    val repository: LedgerRepository = container.repository
    val haptics = container.haptics
    val snackbar = SnackbarController()

    /**
     * Null until Room's first emission lands. The UI shows the paper background for those
     * few milliseconds instead of flashing the "first run" zero state on every cold start.
     */
    val snapshot: StateFlow<LedgerSnapshot?> = repository.snapshot
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val settings: StateFlow<LedgerSettings> = container.settings.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, LedgerSettings())

    /** The "Recently deleted" bin: soft-deleted payments and plans, newest deletion first. */
    val deletedTxns: StateFlow<List<Txn>> = repository.deletedTxns
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val deletedAutopays: StateFlow<List<Autopay>> = repository.deletedAutopays
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val zone: ZoneId get() = ZoneId.systemDefault()

    init {
        // Restore the in-app haptic preference once (after this, setHaptics is the only writer,
        // so a rapid off→on toggle can never be rolled back by a stale DataStore emission).
        viewModelScope.launch {
            val stored = runCatching { container.settings.settings.first().hapticsEnabled }.getOrNull()
            if (stored != null) haptics.userEnabled = stored
        }
        // Re-assert alarms once per process (a force-stop clears them). Runs off the main
        // thread; every mutation reschedules its own changes.
        reschedule()
        // Home-screen widgets follow the ledger. The figures are computed here (pure, cheap) and
        // pushed to the widget, so a redraw never reopens the database while the app is alive;
        // distinctUntilChanged keeps unrelated settings changes from waking the widget.
        viewModelScope.launch {
            combine(snapshot.filterNotNull(), container.settings.settings) { snap, prefs ->
                val today = Dates.today(zone)
                WidgetMath.figures(snap.transactions, today, prefs.monthlyBudgetPaise, zone) to today
            }
                .distinctUntilChanged()
                .collect { (figures, today) -> LedgerWidgetBase.updateAll(app, figures, today) }
        }
        // Automatic backup: after any ledger change, wait for the burst to settle, then quietly
        // refresh the JSON copy in the folder the user chose.
        viewModelScope.launch {
            snapshot.filterNotNull().collectLatest { snap ->
                val folder = runCatching { container.settings.settings.first().backupFolderUri }.getOrNull()
                if (folder == null) return@collectLatest
                delay(900)
                writeBackup(folder, snap)
            }
        }
    }

    /** Writes the current ledger to the chosen backup folder; returns true when the file landed. */
    private suspend fun writeBackup(folder: String, snap: LedgerSnapshot): Boolean {
        val uri = runCatching { Uri.parse(folder) }.getOrNull() ?: return false
        val prefs = runCatching { container.settings.settings.first() }.getOrDefault(LedgerSettings())
        // Serialising a large ledger and writing it both belong off the main thread.
        val ok = withContext(Dispatchers.IO) {
            val content = Exporter.json(
                snapshot = snap,
                plan = BackupPlanSettings(prefs.monthlyBudgetPaise, prefs.categoryBudgets, prefs.monthlySavingsTargetPaise),
                zone = zone,
            )
            AutoBackup.write(app, uri, content)
        }
        runCatching {
            if (ok) container.settings.setBackupLastAt(System.currentTimeMillis())
            else if (!prefs.backupFailed) container.settings.setBackupFailed()
        }
        return ok
    }

    private fun reschedule() {
        viewModelScope.launch {
            runCatching { container.reminders.scheduleAll() }
        }
    }

    private suspend fun rescheduleNow() {
        runCatching { container.reminders.scheduleAll() }
    }

    // ------------------------------------------------------------------ payments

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
        viewModelScope.launch {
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
                    viewModelScope.launch {
                        if (previous != null) {
                            repository.overwriteTxn(previous)
                        } else {
                            repository.softDeleteTxn(result.id)
                        }
                        repository.restoreRule(result.ruleBefore)
                        if (previous == null) {
                            Notifications.cancelConfirmation(app)
                        }
                    }
                },
            )
            if (settings.value.paymentConfirmationEnabled) {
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
        Notifications.postPaymentConfirmation(app, title, body)
    }

    fun recategorize(txnId: String, categoryId: String) {
        viewModelScope.launch {
            val undo = repository.recategorize(txnId, categoryId) ?: return@launch
            val name = snapshot.value?.categories?.firstOrNull { it.id == categoryId }?.name ?: "Other"
            snackbar.show(
                message = "Moved to $name",
                actionLabel = "Undo",
                onAction = { viewModelScope.launch { repository.undoRecategorize(undo) } },
            )
        }
    }

    fun updateNote(txnId: String, note: String) {
        viewModelScope.launch {
            val previous = repository.getActiveTxn(txnId) ?: return@launch
            val clean = note.trim().take(200)
            if (previous.note == clean) return@launch
            repository.overwriteTxn(previous.copy(note = clean))
            snackbar.show(
                message = if (clean.isEmpty()) "Note removed" else "Note saved",
                actionLabel = "Undo",
                onAction = { viewModelScope.launch { repository.overwriteTxn(previous) } },
            )
        }
    }

    fun duplicateTxn(txnId: String, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            val newId = repository.duplicateTxn(txnId) ?: return@launch
            onCreated(newId)
            snackbar.show(
                message = "Payment duplicated",
                actionLabel = "Undo",
                onAction = { viewModelScope.launch { repository.softDeleteTxn(newId) } },
            )
        }
    }

    fun deleteTxn(txnId: String, onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.softDeleteTxn(txnId)
            onDeleted()
            snackbar.show(
                message = "Payment deleted",
                actionLabel = "Undo",
                onAction = { viewModelScope.launch { repository.restoreTxn(txnId) } },
            )
        }
    }

    // ------------------------------------------------------------------ autopay

    fun markPaid(
        autopayId: String,
        categoryId: String,
        note: String,
        payTimestamp: Long,
        amountPaise: Long? = null,
        onDone: () -> Unit,
    ) {
        viewModelScope.launch {
            val result = repository.markPaid(
                autopayId, categoryId, note, payTimestamp, amountPaise, today = Dates.today(zone),
            ) ?: return@launch
            val plan = snapshot.value?.autopays?.firstOrNull { it.id == autopayId }
            val name = plan?.name ?: "Autopay"
            val income = plan?.type == TxnType.INCOME
            val oneTime = plan?.isOneTime == true
            Notifications.cancelAutopay(app, autopayId)
            // Close the sheet first; rescheduling the remaining alarms happens off the main thread.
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
                    viewModelScope.launch {
                        repository.undoMarkPaid(result)
                        rescheduleNow()
                    }
                },
            )
        }
    }

    fun setAutopayPaused(autopayId: String, paused: Boolean, onDone: (() -> Unit)? = null) {
        viewModelScope.launch {
            val previous = repository.setPaused(autopayId, paused, Dates.today(zone)) ?: return@launch
            if (paused) Notifications.cancelAutopay(app, autopayId)
            rescheduleNow()
            onDone?.invoke()
            snackbar.show(
                message = if (paused) "${previous.name} paused" else "${previous.name} resumed",
                actionLabel = "Undo",
                onAction = {
                    viewModelScope.launch {
                        repository.restoreAutopay(previous)
                        if (!previous.paused) Notifications.cancelAutopay(app, previous.id)
                        rescheduleNow()
                    }
                },
            )
        }
    }

    /** Skips one renewal without logging a payment; the due date moves to the next month. */
    fun skipAutopay(autopayId: String) {
        viewModelScope.launch {
            val today = Dates.today(zone)
            val previous = repository.skipAutopay(autopayId, today) ?: return@launch
            Notifications.cancelAutopay(app, autopayId)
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
                    viewModelScope.launch {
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
        viewModelScope.launch {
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
        viewModelScope.launch {
            val undo = repository.deleteAutopay(autopayId) ?: return@launch
            Notifications.cancelAutopay(app, autopayId)
            rescheduleNow()
            onDeleted()
            snackbar.show(
                message = "${undo.autopay.name} deleted",
                actionLabel = "Undo",
                onAction = {
                    viewModelScope.launch {
                        repository.undoDeleteAutopay(undo)
                        rescheduleNow()
                    }
                },
            )
        }
    }

    // ------------------------------------------------------------------ settings

    // ------------------------------------------------------------------ budgets & automatic backup

    fun setMonthlyBudget(paise: Long) {
        viewModelScope.launch { container.settings.setMonthlyBudget(paise) }
    }

    fun setCategoryBudget(categoryId: String, paise: Long) {
        viewModelScope.launch { container.settings.setCategoryBudget(categoryId, paise) }
    }

    /** Optional monthly savings goal (0 removes it). */
    fun setSavingsTarget(paise: Long) {
        viewModelScope.launch { container.settings.setSavingsTarget(paise) }
    }

    /** Turns the device-screen-lock gate on or off (caller authenticates first). */
    fun setAppLock(enabled: Boolean) {
        viewModelScope.launch { container.settings.setAppLock(enabled) }
    }

    /** Turns automatic backup on (keeper the folder permission) or off. */
    fun setBackupFolder(uri: Uri?) {
        viewModelScope.launch {
            if (uri == null) {
                container.settings.setBackupFolder(null)
                return@launch
            }
            runCatching {
                app.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            container.settings.setBackupFolder(uri.toString())
            // First copy right away so the folder isn't empty until the next edit.
            val snap = snapshot.value
            if (snap != null && writeBackup(uri.toString(), snap)) {
                snackbar.show("Automatic backup on")
            } else {
                container.settings.setBackupFolder(null)
                snackbar.show("Couldn't use that folder")
            }
        }
    }

    /**
     * Adds rows read from a Paper Ledger CSV export. Reports true once they landed (the sheet
     * closes itself), false if the database refused — nothing is changed in that case.
     */
    fun importCsv(rows: List<CsvImportRow>, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val count = runCatching { repository.importTransactions(rows) }.getOrNull()
            if (count == null) {
                onResult(false)
                return@launch
            }
            onResult(true)
            snackbar.show("$count ${if (count == 1) "payment" else "payments"} imported")
        }
    }

    /** Writes the automatic backup right now (the BACK UP action in Settings). */
    fun backupNow() {
        viewModelScope.launch {
            val folder = runCatching { container.settings.settings.first().backupFolderUri }.getOrNull()
            val snap = snapshot.value
            if (folder == null || snap == null) return@launch
            val ok = writeBackup(folder, snap)
            snackbar.show(if (ok) "Backup saved" else "Couldn't save the backup")
        }
    }

    fun setHaptics(enabled: Boolean) {
        // Applied synchronously so the very next tap (and the toggle that just moved) honours it.
        haptics.userEnabled = enabled
        viewModelScope.launch { container.settings.setHaptics(enabled) }
    }

    fun setAutopayReminders(enabled: Boolean) {
        viewModelScope.launch {
            container.settings.setAutopayReminders(enabled)
            rescheduleNow()
        }
    }

    fun setDailyReminder(enabled: Boolean, minutes: Int) {
        viewModelScope.launch {
            container.settings.setDailyMinutes(minutes)
            container.settings.setDailyEnabled(enabled)
            rescheduleNow()
        }
    }

    fun setPaymentConfirmation(enabled: Boolean) {
        viewModelScope.launch { container.settings.setPaymentConfirmation(enabled) }
    }

    // ------------------------------------------------------------------ labels

    fun addCategory(name: String, type: TxnType, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val id = repository.addCategory(name, type)
            onResult(id != null)
            if (id != null) snackbar.show("${name.trim()} added")
        }
    }

    fun renameCategory(id: String, newName: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = repository.renameCategory(id, newName)
            onResult(ok)
            if (ok) snackbar.show("Renamed to ${newName.trim()}")
        }
    }

    fun deleteCategory(id: String) {
        viewModelScope.launch {
            val name = snapshot.value?.categories?.firstOrNull { it.id == id }?.name ?: "Label"
            repository.deleteCategory(id)
            snackbar.show("$name removed")
        }
    }

    fun setRule(merchantKey: String, display: String, categoryId: String, previous: MerchantRule?) {
        viewModelScope.launch {
            repository.setRule(merchantKey, display, categoryId)
            val name = snapshot.value?.categories?.firstOrNull { it.id == categoryId }?.name ?: "Other"
            snackbar.show(
                message = "Next time, $display goes under $name.",
                actionLabel = "Undo",
                onAction = {
                    viewModelScope.launch {
                        if (previous != null) repository.setRule(previous.merchantKey, previous.merchantDisplay, previous.categoryId)
                        else repository.deleteRule(merchantKey)
                    }
                },
            )
        }
    }

    fun deleteRule(rule: MerchantRule) {
        viewModelScope.launch {
            repository.deleteRule(rule.merchantKey)
            snackbar.show(
                message = "Forgot ${rule.merchantDisplay}",
                actionLabel = "Undo",
                onAction = {
                    viewModelScope.launch { repository.setRule(rule.merchantKey, rule.merchantDisplay, rule.categoryId) }
                },
            )
        }
    }

    // ------------------------------------------------------------------ recently deleted & backup

    fun restoreDeletedTxn(id: String) {
        viewModelScope.launch {
            repository.restoreTxn(id)
            val txn = repository.getActiveTxn(id)
            val name = txn?.merchant?.trim()?.takeIf { it.isNotEmpty() }
                ?: snapshot.value?.categories?.firstOrNull { it.id == txn?.categoryId }?.name
                ?: "Payment"
            snackbar.show("$name restored")
        }
    }

    fun restoreDeletedAutopay(id: String) {
        viewModelScope.launch {
            val name = deletedAutopays.value.firstOrNull { it.id == id }?.name ?: "Autopay"
            repository.restoreDeletedAutopay(id)
            rescheduleNow()
            snackbar.show("$name restored")
        }
    }

    /** Empties the trash for good (after the confirm dialog). */
    fun purgeDeletedTxns() {
        viewModelScope.launch {
            repository.purgeDeletedTxns()
            snackbar.show("Deleted payments cleared")
        }
    }

    fun purgeDeletedAutopays() {
        viewModelScope.launch {
            repository.purgeDeletedAutopays()
            snackbar.show("Deleted plans cleared")
        }
    }

    /**
     * Replaces the whole ledger with a verified backup. Reports true once it landed (the sheet
     * closes itself), false if the database refused — in which case nothing changed.
     */
    fun restoreBackup(backup: LedgerSnapshot, plan: BackupPlanSettings?, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val oldPlanIds = snapshot.value?.autopays?.map { it.id }.orEmpty()
            val ok = runCatching {
                repository.restoreBackup(backup)
                // Budgets come back with the backup when it carries them. Backups made before
                // budgets travelled in the file keep the current overall ceiling, minus any
                // label budgets whose label no longer exists.
                val current = container.settings.settings.first()
                val labelIds = backup.categories.map { it.id }.toSet()
                val monthly = plan?.monthlyBudgetPaise ?: current.monthlyBudgetPaise
                val cats = (plan?.categoryBudgets ?: current.categoryBudgets).filterKeys { it in labelIds }
                container.settings.setBudgets(monthly, cats)
                container.settings.setSavingsTarget(plan?.monthlySavingsTargetPaise ?: current.monthlySavingsTargetPaise)
            }.isSuccess
            if (!ok) {
                onResult(false)
                return@launch
            }
            // Posted reminders from the replaced ledger must not outlive it.
            oldPlanIds.forEach { Notifications.cancelAutopay(app, it) }
            rescheduleNow()
            onResult(true)
            snackbar.show("Backup restored")
        }
    }

    // ------------------------------------------------------------------ prototype helpers

    fun loadSample() {
        viewModelScope.launch {
            repository.loadSample(Dates.today(zone), zone)
            // The sample starts without ceilings or a savings goal, like a fresh install.
            container.settings.setBudgets(0L, emptyMap())
            container.settings.setSavingsTarget(0L)
            rescheduleNow()
            snackbar.show("Sample ledger loaded")
        }
    }

    fun resetEverything() {
        viewModelScope.launch {
            repository.resetEverything()
            // A clean slate includes budgets and the savings goal; the automatic-backup folder stays as chosen.
            container.settings.setBudgets(0L, emptyMap())
            container.settings.setSavingsTarget(0L)
            rescheduleNow()
            snackbar.show("Ledger cleared")
        }
    }

    class Factory(private val app: PaperLedgerApp) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = MainViewModel(app, app.container) as T
    }
}

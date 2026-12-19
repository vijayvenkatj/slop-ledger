package com.paperledger.ui

import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.paperledger.core.model.TxnType

/** Every overlay sheet in the app is hosted once, at the root, so any screen can open one. */
sealed interface Sheet {
    /** Add a payment; [repeatFrom] pre-fills amount, merchant and label from an earlier payment. */
    data class AddPayment(val editId: String? = null, val repeatFrom: String? = null) : Sheet
    data class AddAutopay(val editId: String? = null, val initialType: TxnType = TxnType.EXPENSE) : Sheet
    data class MarkPaid(val autopayId: String) : Sheet
    data class EditNote(val txnId: String) : Sheet
    data class CategoryEditor(val categoryId: String? = null, val type: TxnType = TxnType.EXPENSE) : Sheet
    data class RuleEditor(val merchantKey: String?) : Sheet
    data class DailyReminder(val unused: Int = 0) : Sheet
    data class Export(val unused: Int = 0) : Sheet
    data class Restore(val unused: Int = 0) : Sheet
    /** Monthly budget editor; [categoryId] null = the overall ceiling. */
    data class Budget(val categoryId: String? = null) : Sheet
    /** Optional monthly savings goal editor. */
    data class SavingsTarget(val unused: Int = 0) : Sheet
    /** Import CSV from a Paper Ledger CSV export. */
    data class ImportCsv(val unused: Int = 0) : Sheet
}

class SheetController {
    var current by mutableStateOf<Sheet?>(null)
        private set

    /** Bumped to ask the hosting LedgerSheet to play its exit motion and dismiss itself. */
    var closeSignal by mutableStateOf(0)
        private set

    /** Incremented for every [open] so a late dismissal from an older sheet can be ignored. */
    var openCount by mutableStateOf(0)
        private set

    private val handler = Handler(Looper.getMainLooper())
    private val fallbackClear = Runnable { current = null }

    /** Opens [sheet], cancelling any pending dismissal from the previous one. */
    fun open(sheet: Sheet) {
        handler.removeCallbacks(fallbackClear)
        closeSignal = 0
        openCount += 1
        current = sheet
    }

    /**
     * Called by the sheet itself once its exit motion has finished (scrim tap, back, close button,
     * or a programmatic close that was signalled). Clearing here means the screen underneath is
     * tappable the moment the sheet is gone, and a dismissal can never wedge the dialog open.
     */
    fun onSheetDismissed(sheet: Sheet, token: Int) {
        if (current == sheet && openCount == token) {
            handler.removeCallbacks(fallbackClear)
            current = null
        }
    }

    /** Programmatic close: ask the sheet to slide away; clear it anyway if no sheet answers. */
    fun closeAnimated() {
        closeSignal += 1
        handler.removeCallbacks(fallbackClear)
        handler.postDelayed(fallbackClear, 700)
    }

    fun openAddPayment() = open(Sheet.AddPayment())
    fun openRepeatPayment(txnId: String) = open(Sheet.AddPayment(repeatFrom = txnId))
    fun openEditPayment(id: String) = open(Sheet.AddPayment(id))
    fun openAddAutopay(type: TxnType = TxnType.EXPENSE) = open(Sheet.AddAutopay(initialType = type))
    fun openBudget(categoryId: String?) = open(Sheet.Budget(categoryId))
    fun openEditAutopay(id: String) = open(Sheet.AddAutopay(id))
    fun openMarkPaid(autopayId: String) = open(Sheet.MarkPaid(autopayId))
}

val LocalSheets = staticCompositionLocalOf<SheetController> { error("SheetController not provided") }

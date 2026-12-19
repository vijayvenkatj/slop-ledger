package com.paperledger.ui

import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.paperledger.core.model.TxnType

sealed interface Sheet {
    data class AddPayment(
        val editId: String? = null,
        val repeatFrom: String? = null,
        val initialType: TxnType = TxnType.EXPENSE,
    ) : Sheet
    data class AddAutopay(val editId: String? = null, val initialType: TxnType = TxnType.EXPENSE) : Sheet
    data class MarkPaid(val autopayId: String) : Sheet
    data class EditNote(val txnId: String) : Sheet
    data class CategoryEditor(val categoryId: String? = null, val type: TxnType = TxnType.EXPENSE) : Sheet
    data class RuleEditor(val merchantKey: String?) : Sheet
    data object DailyReminder : Sheet
    data object Export : Sheet
    data object Restore : Sheet
    data class Budget(val categoryId: String? = null) : Sheet
    data object SavingsTarget : Sheet
    data object ImportCsv : Sheet
}

class SheetController {
    var current by mutableStateOf<Sheet?>(null)
        private set

    var closeSignal by mutableIntStateOf(0)
        private set

    var openCount by mutableIntStateOf(0)
        private set

    private val handler = Handler(Looper.getMainLooper())
    private val fallbackClear = Runnable { current = null }

    fun open(sheet: Sheet) {
        handler.removeCallbacks(fallbackClear)
        closeSignal = 0
        openCount += 1
        current = sheet
    }

    fun onSheetDismissed(sheet: Sheet, token: Int) {
        if (current == sheet && openCount == token) {
            handler.removeCallbacks(fallbackClear)
            current = null
        }
    }

    fun closeAnimated() {
        closeSignal += 1
        handler.removeCallbacks(fallbackClear)
        handler.postDelayed(fallbackClear, FALLBACK_CLEAR_MS)
    }

    fun openAddPayment(type: TxnType = TxnType.EXPENSE) = open(Sheet.AddPayment(initialType = type))
    fun openRepeatPayment(txnId: String) = open(Sheet.AddPayment(repeatFrom = txnId))
    fun openEditPayment(id: String) = open(Sheet.AddPayment(editId = id))
    fun openAddAutopay(type: TxnType = TxnType.EXPENSE) = open(Sheet.AddAutopay(initialType = type))
    fun openEditAutopay(id: String) = open(Sheet.AddAutopay(editId = id))
    fun openMarkPaid(autopayId: String) = open(Sheet.MarkPaid(autopayId))
    fun openBudget(categoryId: String?) = open(Sheet.Budget(categoryId))

    private companion object {
        const val FALLBACK_CLEAR_MS = 700L
    }
}

val LocalSheets = staticCompositionLocalOf<SheetController> { error("SheetController not provided") }

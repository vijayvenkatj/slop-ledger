package com.paperledger.ui.receipt

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paperledger.app.LedgerActions
import com.paperledger.app.LedgerStore
import com.paperledger.app.TodayClock
import com.paperledger.core.model.merchantKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

class ReceiptViewModel(
    private val store: LedgerStore,
    clock: TodayClock,
    private val actions: LedgerActions,
    private val txnId: String,
) : ViewModel() {

    val state: StateFlow<ReceiptUiState?> =
        combine(
            store.snapshot.filterNotNull(),
            clock.today,
        ) { snapshot, today ->
            receiptUiState(snapshot, txnId, today, clock.zone)
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun recategorize(categoryId: String) {
        actions.recategorize(txnId, categoryId)
    }

    fun teachRule(categoryId: String) {
        val snapshot = store.snapshot.value ?: return
        val txn = snapshot.transactions.firstOrNull { it.id == txnId } ?: return
        val who = txn.merchant.trim()
        if (who.isEmpty()) return
        val key = merchantKey(txn.merchant)
        val existingRule = snapshot.rules.firstOrNull { it.merchantKey == key }
        actions.setRule(key, who, categoryId, existingRule)
    }

    fun duplicateTxn(onCreated: (String) -> Unit) {
        actions.duplicateTxn(txnId, onCreated)
    }

    fun deleteTxn(onDeleted: () -> Unit) {
        actions.deleteTxn(txnId, onDeleted)
    }
}

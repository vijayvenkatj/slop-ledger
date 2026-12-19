package com.paperledger.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paperledger.app.LedgerActions
import com.paperledger.app.LedgerStore
import com.paperledger.app.TodayClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

class TrashViewModel(
    private val store: LedgerStore,
    clock: TodayClock,
    private val actions: LedgerActions,
) : ViewModel() {
    val state: StateFlow<TrashUiState?> = combine(
        store.snapshot.filterNotNull(),
        store.deletedTxns,
        store.deletedAutopays,
        clock.today,
    ) { snapshot, deletedTxns, deletedAutopays, today ->
        trashUiState(snapshot, deletedTxns, deletedAutopays, today, clock.zone)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun restoreTxn(id: String) = actions.restoreDeletedTxn(id)

    fun restoreAutopay(id: String) = actions.restoreDeletedAutopay(id)

    fun clearAll() {
        if (store.deletedTxns.value.isNotEmpty()) actions.purgeDeletedTxns()
        if (store.deletedAutopays.value.isNotEmpty()) actions.purgeDeletedAutopays()
    }
}

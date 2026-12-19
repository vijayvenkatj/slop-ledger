package com.paperledger.ui.autopay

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

class AutopayViewModel(
    store: LedgerStore,
    clock: TodayClock,
    private val actions: LedgerActions,
) : ViewModel() {

    val state: StateFlow<AutopayUiState?> =
        combine(
            store.snapshot.filterNotNull(),
            store.settings,
            clock.today,
        ) { snapshot, settings, today ->
            autopayUiState(snapshot, settings, today, clock.zone)
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun resumeAutopay(autopayId: String) {
        actions.setAutopayPaused(autopayId, false)
    }

    fun skipAutopay(autopayId: String) {
        actions.skipAutopay(autopayId)
    }

    fun pauseAutopay(autopayId: String) {
        actions.setAutopayPaused(autopayId, true)
    }
}

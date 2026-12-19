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

class SettingsViewModel(
    store: LedgerStore,
    clock: TodayClock,
    private val actions: LedgerActions,
) : ViewModel() {
    private val deletedCount = combine(store.deletedTxns, store.deletedAutopays) { txns, plans ->
        txns.size + plans.size
    }

    val state: StateFlow<SettingsUiState?> = combine(
        store.snapshot.filterNotNull(),
        store.settings,
        clock.today,
        deletedCount,
    ) { snapshot, settings, today, count ->
        settingsUiState(snapshot, settings, today, count)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setAutopayReminders(enabled: Boolean) = actions.setAutopayReminders(enabled)

    fun setPaymentConfirmation(enabled: Boolean) = actions.setPaymentConfirmation(enabled)

    fun setHaptics(enabled: Boolean) = actions.setHaptics(enabled)

    fun setAppLock(enabled: Boolean) = actions.setAppLock(enabled)

    fun loadSample() = actions.loadSample()

    fun resetEverything() = actions.resetEverything()
}

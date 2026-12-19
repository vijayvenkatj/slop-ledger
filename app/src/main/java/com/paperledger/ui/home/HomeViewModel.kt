package com.paperledger.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paperledger.app.LedgerStore
import com.paperledger.app.TodayClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

class HomeViewModel(
    store: LedgerStore,
    clock: TodayClock,
) : ViewModel() {

    val state: StateFlow<HomeUiState?> =
        combine(
            store.snapshot.filterNotNull(),
            store.settings,
            clock.today,
        ) { snapshot, settings, today ->
            homeUiState(snapshot, settings, today, clock.zone)
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

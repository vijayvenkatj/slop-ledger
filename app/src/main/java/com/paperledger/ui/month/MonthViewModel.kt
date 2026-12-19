package com.paperledger.ui.month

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

class MonthViewModel(
    store: LedgerStore,
    clock: TodayClock,
    private val year: Int,
    private val month: Int,
) : ViewModel() {

    val state: StateFlow<MonthUiState?> =
        combine(
            store.snapshot.filterNotNull(),
            store.settings,
            clock.today,
        ) { snapshot, settings, today ->
            monthUiState(snapshot, settings, today, clock.zone, year, month)
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

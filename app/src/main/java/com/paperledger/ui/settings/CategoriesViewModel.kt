package com.paperledger.ui.settings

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

class CategoriesViewModel(
    store: LedgerStore,
    clock: TodayClock,
) : ViewModel() {
    val state: StateFlow<CategoriesUiState?> = combine(
        store.snapshot.filterNotNull(),
        clock.today,
    ) { snapshot, today ->
        categoriesUiState(snapshot, today)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

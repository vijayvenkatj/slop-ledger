package com.paperledger.ui.activity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paperledger.app.LedgerStore
import com.paperledger.app.TodayClock
import com.paperledger.core.model.TxnFilter
import com.paperledger.ui.ActivityFocus
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

class ActivityViewModel(
    store: LedgerStore,
    private val clock: TodayClock,
) : ViewModel() {

    private val openedToday = clock.today.value
    private val controls = MutableStateFlow(
        ActivityControls(visibleMonthIndex = openedToday.year * 12 + openedToday.monthValue - 1),
    )

    val state: StateFlow<ActivityUiState?> =
        combine(
            store.snapshot.filterNotNull(),
            clock.today,
            controls,
        ) { snapshot, today, current ->
            activityUiState(snapshot, today, clock.zone, current)
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun startSearch() {
        controls.update { it.copy(searching = true, query = "") }
    }

    fun closeSearch() {
        controls.update { it.copy(searching = false, query = "") }
    }

    fun setQuery(value: String) {
        controls.update { it.copy(query = value.take(60)) }
    }

    fun clearQuery() {
        controls.update { it.copy(query = "") }
    }

    fun setFilter(filter: TxnFilter) {
        controls.update { it.copy(filter = filter) }
    }

    fun previousMonth() {
        controls.update { it.copy(visibleMonthIndex = it.visibleMonthIndex - 1) }
    }

    fun nextMonth() {
        val today = clock.today.value
        val maxIndex = today.year * 12 + today.monthValue - 1
        controls.update {
            if (it.visibleMonthIndex < maxIndex) {
                it.copy(visibleMonthIndex = it.visibleMonthIndex + 1)
            } else {
                it
            }
        }
    }

    fun selectMonth(year: Int, month: Int) {
        controls.update {
            it.copy(
                visibleMonthIndex = year * 12 + month - 1,
                dayFilterEpoch = null,
            )
        }
    }

    fun clearCategoryFilter() {
        controls.update { it.copy(categoryFilterId = null) }
    }

    fun clearDayFilter() {
        controls.update { it.copy(dayFilterEpoch = null) }
    }

    fun clearFilter() {
        controls.update {
            it.copy(
                filter = TxnFilter.ALL,
                categoryFilterId = null,
                dayFilterEpoch = null,
            )
        }
    }

    fun applyFocus(focus: ActivityFocus) {
        controls.update { current ->
            var visible = current.visibleMonthIndex
            var category = current.categoryFilterId
            var day = current.dayFilterEpoch
            if (focus.dayEpoch != null) {
                val date = LocalDate.ofEpochDay(focus.dayEpoch)
                day = focus.dayEpoch
                category = null
                visible = date.year * 12 + date.monthValue - 1
            } else if (focus.categoryId != null) {
                category = focus.categoryId
                day = null
                if (focus.monthIndex != null) visible = focus.monthIndex
            }
            ActivityControls(
                visibleMonthIndex = visible,
                filter = TxnFilter.ALL,
                searching = false,
                query = "",
                categoryFilterId = category,
                dayFilterEpoch = day,
            )
        }
    }
}

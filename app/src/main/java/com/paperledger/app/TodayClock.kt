package com.paperledger.app

import com.paperledger.core.date.Dates
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class TodayClock(scope: CoroutineScope) {

    private val state = MutableStateFlow(Dates.today())
    val today: StateFlow<LocalDate> = state.asStateFlow()

    val zone: ZoneId get() = ZoneId.systemDefault()

    init {
        scope.launch {
            while (true) {
                val nextMidnight = Dates.millisOf(state.value.plusDays(1), LocalTime.MIDNIGHT, zone)
                delay((nextMidnight - System.currentTimeMillis()).coerceAtLeast(1_000L) + 300L)
                refresh()
            }
        }
    }

    fun refresh() {
        state.value = Dates.today(zone)
    }
}

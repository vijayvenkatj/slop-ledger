package com.paperledger.ui

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

enum class Tab(val route: String, val label: String) {
    HOME("home", "Home"),
    ACTIVITY("activity", "Activity"),
    AUTOPAY("autopay", "Autopay"),
    SETTINGS("settings", "Settings"),
}

object Routes {
    const val HOME = "home"
    const val ACTIVITY = "activity"
    const val AUTOPAY = "autopay"
    const val SETTINGS = "settings"
    const val MONTH = "month/{year}/{month}"
    const val RECEIPT = "receipt/{id}"
    const val CATEGORIES = "categories"
    const val RULES = "rules"
    const val TRASH = "recently-deleted"
    const val BUDGETS = "budgets"
    const val YEAR = "year/{year}"

    val TAB_ROUTES = setOf(HOME, ACTIVITY, AUTOPAY, SETTINGS)

    fun month(year: Int, month: Int) = "month/$year/$month"
    fun receipt(id: String) = "receipt/$id"
    fun year(year: Int) = "year/$year"

    fun tabFor(route: String?): Tab? = Tab.entries.firstOrNull { it.route == route }
}

data class OpenRequest(val open: String, val autopayId: String? = null)

@Immutable
data class ActivityFocus(
    val categoryId: String? = null,
    val monthIndex: Int? = null,
    val dayEpoch: Long? = null,
)

interface LedgerNavigator {
    val pendingActivityFocus: ActivityFocus?
    fun consumeActivityFocus()
    fun openTab(tab: Tab)
    fun openActivity(focus: ActivityFocus)
    fun openMonth(year: Int, month: Int, replace: Boolean = false)
    fun openYear(year: Int, replace: Boolean = false)
    fun openReceipt(id: String, replace: Boolean = false)
    fun openBudgets()
    fun openCategories()
    fun openRules()
    fun openTrash()
    fun back()
}

val LocalNavigator = staticCompositionLocalOf<LedgerNavigator> { error("LedgerNavigator not provided") }

class TabReselect {
    private val _events = MutableSharedFlow<Tab>(extraBufferCapacity = 1)
    val events: SharedFlow<Tab> = _events
    fun fire(tab: Tab) {
        _events.tryEmit(tab)
    }
}

val LocalTabReselect = staticCompositionLocalOf<TabReselect> { error("TabReselect not provided") }

val LocalTabBarPadding = staticCompositionLocalOf<Dp> { 0.dp }

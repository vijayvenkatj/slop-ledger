package com.paperledger.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.MutableState
import androidx.navigation.NavHostController

class AppNavigator(
    private val navController: NavHostController,
    private val tabReselect: TabReselect,
    private val activeTabName: MutableState<String>,
    private val focus: MutableState<ActivityFocus?>,
) : LedgerNavigator {

    val activeTab: Tab get() = Tab.valueOf(activeTabName.value)

    override val pendingActivityFocus: ActivityFocus? get() = focus.value

    private val currentRoute: String? get() = navController.currentDestination?.route

    override fun consumeActivityFocus() {
        focus.value = null
    }

    fun syncActiveTab(route: String?) {
        Routes.tabFor(route)?.let { activeTabName.value = it.name }
    }

    override fun openTab(tab: Tab) {
        val route = currentRoute
        val onPushedPage = route != null && Routes.tabFor(route) == null
        when {
            route == tab.route -> tabReselect.fire(tab)
            onPushedPage && activeTab == tab -> navController.popBackStack(tab.route, inclusive = false)
            else -> {
                activeTabName.value = tab.name
                navController.navigate(tab.route) {
                    popUpTo(Routes.HOME) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
                if (navController.currentDestination?.route != tab.route) {
                    navController.popBackStack(tab.route, inclusive = false)
                }
            }
        }
    }

    override fun openActivity(focus: ActivityFocus) {
        this.focus.value = focus
        openTab(Tab.ACTIVITY)
    }

    override fun openMonth(year: Int, month: Int, replace: Boolean) =
        push(Routes.month(year, month), Routes.MONTH.takeIf { replace })

    override fun openYear(year: Int, replace: Boolean) =
        push(Routes.year(year), Routes.YEAR.takeIf { replace })

    override fun openReceipt(id: String, replace: Boolean) =
        push(Routes.receipt(id), Routes.RECEIPT.takeIf { replace })

    override fun openBudgets() = push(Routes.BUDGETS)
    override fun openCategories() = push(Routes.CATEGORIES)
    override fun openRules() = push(Routes.RULES)
    override fun openTrash() = push(Routes.TRASH)

    override fun back() {
        navController.popBackStack()
    }

    private fun push(route: String, replacing: String? = null) {
        navController.navigate(route) {
            if (replacing != null) popUpTo(replacing) { inclusive = true }
        }
    }
}

@Composable
fun rememberAppNavigator(navController: NavHostController, tabReselect: TabReselect): AppNavigator {
    val activeTabName = rememberSaveable { mutableStateOf(Tab.HOME.name) }
    val focus = remember { mutableStateOf<ActivityFocus?>(null) }
    return remember(navController, tabReselect) { AppNavigator(navController, tabReselect, activeTabName, focus) }
}

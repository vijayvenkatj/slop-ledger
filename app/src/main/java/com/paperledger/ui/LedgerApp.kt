package com.paperledger.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.LocalSnackbar
import com.paperledger.core.design.LocalToday
import com.paperledger.core.design.PaperMotion
import com.paperledger.core.designsystem.components.BottomBar
import com.paperledger.core.designsystem.components.BottomBarItem
import com.paperledger.core.designsystem.components.SnackbarHost
import com.paperledger.core.designsystem.icons.LedgerIcons
import com.paperledger.core.reminders.Notifications
import com.paperledger.di.AppContainer
import com.paperledger.ui.activity.ActivityScreen
import com.paperledger.ui.autopay.AutopayScreen
import com.paperledger.ui.home.HomeScreen
import com.paperledger.ui.month.MonthScreen
import com.paperledger.ui.receipt.ReceiptScreen
import com.paperledger.ui.settings.BudgetsScreen
import com.paperledger.ui.settings.CategoriesScreen
import com.paperledger.ui.settings.RulesScreen
import com.paperledger.ui.settings.SettingsScreen
import com.paperledger.ui.settings.TrashScreen
import com.paperledger.ui.sheets.AddPaymentSheet
import com.paperledger.ui.sheets.AutopaySheet
import com.paperledger.ui.sheets.BudgetSheet
import com.paperledger.ui.sheets.CategorySheet
import com.paperledger.ui.sheets.DailyReminderSheet
import com.paperledger.ui.sheets.ExportSheet
import com.paperledger.ui.sheets.ImportCsvSheet
import com.paperledger.ui.sheets.MarkPaidSheet
import com.paperledger.ui.sheets.NoteSheet
import com.paperledger.ui.sheets.RestoreSheet
import com.paperledger.ui.sheets.RuleSheet
import com.paperledger.ui.sheets.SavingsTargetSheet
import com.paperledger.ui.year.YearScreen
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

private val TabItems = listOf(
    BottomBarItem(Tab.HOME.label, LedgerIcons.Home),
    BottomBarItem(Tab.ACTIVITY.label, LedgerIcons.Activity),
    BottomBarItem(Tab.AUTOPAY.label, LedgerIcons.Repeat),
    BottomBarItem(Tab.SETTINGS.label, LedgerIcons.Settings),
)

private val TabBarHeight = 66.dp

private fun isTab(entry: NavBackStackEntry): Boolean = entry.destination.route in Routes.TAB_ROUTES

private val arriveSpec: FiniteAnimationSpec<IntOffset> get() = PaperMotion.pageArrive
private val seekSpec: FiniteAnimationSpec<IntOffset> get() = PaperMotion.pageSeek
private val arriveFade: FiniteAnimationSpec<Float> get() = PaperMotion.pageFadeArrive
private val seekFade: FiniteAnimationSpec<Float> get() = PaperMotion.pageFadeSeek
private val tabOutSpec: FiniteAnimationSpec<Float> get() = tween(PaperMotion.TAB_OUT_MS, easing = LinearEasing)
private val tabInSpec: FiniteAnimationSpec<Float> get() =
    tween(PaperMotion.TAB_IN_MS, delayMillis = PaperMotion.TAB_IN_DELAY_MS, easing = LinearEasing)

private fun AnimatedContentTransitionScope<NavBackStackEntry>.enterMotion(): EnterTransition =
    if (isTab(targetState)) fadeIn(tabInSpec) else slideInHorizontally(arriveSpec) { it }

private fun AnimatedContentTransitionScope<NavBackStackEntry>.exitMotion(): ExitTransition = when {
    isTab(targetState) -> fadeOut(tabOutSpec)
    isTab(initialState) -> underPageOut()
    else -> slideOutHorizontally(arriveSpec) { -it / 4 }
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.popEnterMotion(): EnterTransition = when {
    isTab(initialState) && isTab(targetState) -> fadeIn(tabInSpec)
    isTab(targetState) -> underPageIn()
    else -> slideInHorizontally(seekSpec) { -it / 4 }
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.popExitMotion(): ExitTransition = when {
    isTab(initialState) && isTab(targetState) -> fadeOut(tabOutSpec)
    else -> slideOutHorizontally(seekSpec) { it }
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.underPageOut(): ExitTransition =
    slideOutHorizontally(arriveSpec) { -(it * PaperMotion.UNDER_PARALLAX).roundToInt() } +
        fadeOut(arriveFade, targetAlpha = PaperMotion.UNDER_ALPHA)

private fun AnimatedContentTransitionScope<NavBackStackEntry>.underPageIn(): EnterTransition =
    slideInHorizontally(seekSpec) { -(it * PaperMotion.UNDER_PARALLAX).roundToInt() } +
        fadeIn(seekFade, initialAlpha = PaperMotion.UNDER_ALPHA)

@Composable
fun LedgerApp(
    container: AppContainer,
    pendingOpen: OpenRequest?,
    onOpenConsumed: () -> Unit,
) {
    val snapshot by container.store.snapshot.collectAsStateWithLifecycle()
    val today by container.clock.today.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val sheets = remember { SheetController() }
    val tabReselect = remember { TabReselect() }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val navigator = rememberAppNavigator(navController, tabReselect)
    LaunchedEffect(currentRoute) { navigator.syncActiveTab(currentRoute) }

    val ready = snapshot != null
    LaunchedEffect(pendingOpen, ready) {
        val request = pendingOpen ?: return@LaunchedEffect
        if (!ready) return@LaunchedEffect
        when (request.open) {
            Notifications.OPEN_ADD -> sheets.openAddPayment()
            Notifications.OPEN_MONTH -> if (currentRoute != Routes.MONTH) {
                navController.navigate(Routes.month(today.year, today.monthValue))
            }
            Notifications.OPEN_AUTOPAY -> {
                navigator.openTab(Tab.AUTOPAY)
                val id = request.autopayId
                if (id != null) {
                    val snap = withTimeoutOrNull(1500) {
                        container.store.snapshot.first { it != null && it.categories.isNotEmpty() }
                    }
                    val plan = snap?.autopays?.firstOrNull { it.id == id }
                    if (plan != null && !plan.paused) sheets.openMarkPaid(id)
                }
            }
        }
        onOpenConsumed()
    }

    val showBar = currentRoute == null || currentRoute in Routes.TAB_ROUTES
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val barPadding = TabBarHeight + navBottom
    val snackbarBottom by animateDpAsState(
        targetValue = if (showBar) barPadding + 12.dp else navBottom + 16.dp,
        animationSpec = tween(PaperMotion.SNACKBAR_MS),
        label = "snackbarBottom",
    )
    val haptics = rememberPlatformHaptics(container.haptics)

    CompositionLocalProvider(
        LocalToday provides today,
        LocalHaptics provides haptics,
        LocalSheets provides sheets,
        LocalSnackbar provides container.snackbar,
        LocalTabReselect provides tabReselect,
        LocalNavigator provides navigator,
        LocalTabBarPadding provides barPadding,
    ) {
        Box(Modifier.fillMaxSize().background(Ledger.Linen)) {
            if (!ready) return@Box
            NavHost(
                navController = navController,
                startDestination = Routes.HOME,
                modifier = Modifier.fillMaxSize(),
                enterTransition = { enterMotion() },
                exitTransition = { exitMotion() },
                popEnterTransition = { popEnterMotion() },
                popExitTransition = { popExitMotion() },
                predictivePopEnterTransition = { _ -> popEnterMotion() },
                predictivePopExitTransition = { _ -> popExitMotion() },
            ) {
                composable(Routes.HOME) { HomeScreen() }
                composable(Routes.ACTIVITY) { ActivityScreen() }
                composable(Routes.AUTOPAY) { AutopayScreen() }
                composable(Routes.SETTINGS) { SettingsScreen() }
                composable(
                    route = Routes.MONTH,
                    arguments = listOf(
                        navArgument("year") { type = NavType.IntType },
                        navArgument("month") { type = NavType.IntType },
                    ),
                ) { entry ->
                    val args = entry.arguments
                    MonthScreen(
                        year = args?.getInt("year") ?: today.year,
                        month = args?.getInt("month") ?: today.monthValue,
                    )
                }
                composable(
                    route = Routes.YEAR,
                    arguments = listOf(navArgument("year") { type = NavType.IntType }),
                ) { entry -> YearScreen(year = entry.arguments?.getInt("year") ?: today.year) }
                composable(
                    route = Routes.RECEIPT,
                    arguments = listOf(navArgument("id") { type = NavType.StringType }),
                ) { entry -> ReceiptScreen(txnId = entry.arguments?.getString("id").orEmpty()) }
                composable(Routes.BUDGETS) { BudgetsScreen() }
                composable(Routes.CATEGORIES) { CategoriesScreen() }
                composable(Routes.RULES) { RulesScreen() }
                composable(Routes.TRASH) { TrashScreen() }
            }

            AnimatedVisibility(
                visible = showBar,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(tween(PaperMotion.TAB_IN_MS)) { it } + fadeIn(tween(PaperMotion.TAB_IN_MS)),
                exit = slideOutVertically(tween(PaperMotion.TAB_IN_MS)) { it } + fadeOut(tween(PaperMotion.TAB_OUT_MS)),
            ) {
                BottomBar(
                    items = TabItems,
                    selectedIndex = navigator.activeTab.ordinal,
                    onSelect = { navigator.openTab(Tab.entries[it]) },
                    onAdd = { sheets.openAddPayment() },
                )
            }

            SnackbarHost(container.snackbar, Modifier.align(Alignment.BottomCenter), bottomPadding = snackbarBottom)

            SheetHost(sheets)
        }
    }
}

@Composable
private fun SheetHost(sheets: SheetController) {
    val sheet = sheets.current ?: return
    val token = sheets.openCount
    val close: () -> Unit = { sheets.closeAnimated() }
    val dismissed: () -> Unit = { sheets.onSheetDismissed(sheet, token) }
    val signal = sheets.closeSignal
    key(sheet, token) {
        when (sheet) {
            is Sheet.AddPayment -> AddPaymentSheet(sheet.editId, sheet.repeatFrom, sheet.initialType, close, signal, dismissed)
            is Sheet.AddAutopay -> AutopaySheet(sheet.editId, sheet.initialType, close, signal, dismissed)
            is Sheet.MarkPaid -> MarkPaidSheet(sheet.autopayId, close, signal, dismissed)
            is Sheet.EditNote -> NoteSheet(sheet.txnId, close, signal, dismissed)
            is Sheet.CategoryEditor -> CategorySheet(sheet.categoryId, sheet.type, close, signal, dismissed)
            is Sheet.RuleEditor -> RuleSheet(sheet.merchantKey, close, signal, dismissed)
            is Sheet.DailyReminder -> DailyReminderSheet(close, signal, dismissed)
            is Sheet.Export -> ExportSheet(close, signal, dismissed)
            is Sheet.Restore -> RestoreSheet(close, signal, dismissed)
            is Sheet.Budget -> BudgetSheet(sheet.categoryId, close, signal, dismissed)
            is Sheet.SavingsTarget -> SavingsTargetSheet(close, signal, dismissed)
            is Sheet.ImportCsv -> ImportCsvSheet(close, signal, dismissed)
        }
    }
}

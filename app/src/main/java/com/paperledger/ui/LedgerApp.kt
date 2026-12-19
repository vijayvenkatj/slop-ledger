package com.paperledger.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.paperledger.core.data.LedgerSettings
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.LocalSnackbar
import com.paperledger.core.design.PaperMotion
import com.paperledger.core.design.SnackbarHost
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.core.reminders.Notifications
import com.paperledger.ui.screens.ActivityScreen
import com.paperledger.ui.screens.AutopayScreen
import com.paperledger.ui.screens.CategoriesScreen
import com.paperledger.ui.screens.HomeScreen
import com.paperledger.ui.screens.MonthScreen
import com.paperledger.ui.screens.ReceiptScreen
import com.paperledger.ui.screens.RulesScreen
import com.paperledger.ui.screens.SettingsScreen
import com.paperledger.ui.sheets.AddPaymentSheet
import com.paperledger.ui.sheets.AutopaySheet
import com.paperledger.ui.sheets.CategorySheet
import com.paperledger.ui.sheets.DailyReminderSheet
import com.paperledger.ui.sheets.ExportSheet
import com.paperledger.ui.sheets.MarkPaidSheet
import com.paperledger.ui.sheets.NoteSheet
import com.paperledger.ui.sheets.RuleSheet
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt
import androidx.compose.runtime.mutableStateOf
import com.paperledger.ui.sheets.RestoreSheet
import com.paperledger.core.date.Dates
import com.paperledger.ui.screens.TrashScreen
import com.paperledger.ui.screens.BudgetsScreen
import com.paperledger.ui.screens.YearScreen
import com.paperledger.ui.sheets.BudgetSheet
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.paperledger.core.design.LocalToday
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.delay
import com.paperledger.ui.sheets.SavingsTargetSheet
import com.paperledger.ui.sheets.ImportCsvSheet

/** What a notification tap asked the app to open. */
data class OpenRequest(val open: String, val autopayId: String? = null)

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

    /** The four tab roots. Everything else is a "pushed" page. */
    val TAB_ROUTES = setOf(HOME, ACTIVITY, AUTOPAY, SETTINGS)

    fun month(year: Int, month: Int) = "month/$year/$month"
    fun receipt(id: String) = "receipt/$id"
    fun year(year: Int) = "year/$year"

    fun tabFor(route: String?): Tab? = when (route) {
        HOME -> Tab.HOME
        ACTIVITY -> Tab.ACTIVITY
        AUTOPAY -> Tab.AUTOPAY
        SETTINGS -> Tab.SETTINGS
        else -> null
    }
}

// ------------------------------------------------------------------ navigation motion
//
// One grammar for the whole app:
//  • Pushing a page slides the new page in across the full width while the page underneath
//    recedes 28% to the left and dims toward the paper. The bottom bar never moves.
//  • Popping is the exact reverse, and uses the same linear 320ms spec as predictive back so
//    releasing a back gesture simply continues the finger's motion.
//  • Tab switches are a fade-through: 90ms out, then 210ms in after a 90ms beat.

private fun isTab(entry: NavBackStackEntry): Boolean = entry.destination.route in Routes.TAB_ROUTES

private val arriveSpec: FiniteAnimationSpec<IntOffset> get() = PaperMotion.pageArrive
private val seekSpec: FiniteAnimationSpec<IntOffset> get() = PaperMotion.pageSeek
private val arriveFade: FiniteAnimationSpec<Float> get() = PaperMotion.pageFadeArrive
private val seekFade: FiniteAnimationSpec<Float> get() = PaperMotion.pageFadeSeek
private val tabOutSpec: FiniteAnimationSpec<Float> get() = tween(PaperMotion.TAB_OUT_MS, easing = LinearEasing)
private val tabInSpec: FiniteAnimationSpec<Float> get() =
    tween(PaperMotion.TAB_IN_MS, delayMillis = PaperMotion.TAB_IN_DELAY_MS, easing = LinearEasing)

private fun AnimatedContentTransitionScope<NavBackStackEntry>.enterMotion(): EnterTransition =
    if (isTab(targetState)) {
        // Tab switch, or jumping to a tab from a pushed page: fade through paper.
        fadeIn(tabInSpec)
    } else {
        slideInHorizontally(arriveSpec) { it }
    }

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

/** The page underneath a push: recedes 28% toward the left and dims into the paper. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.underPageOut(): ExitTransition =
    slideOutHorizontally(arriveSpec) { -(it * PaperMotion.UNDER_PARALLAX).roundToInt() } +
        fadeOut(arriveFade, targetAlpha = PaperMotion.UNDER_ALPHA)

/** Mirror of [underPageOut] for a pop: the page returns from the left and brightens to full. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.underPageIn(): EnterTransition =
    slideInHorizontally(seekSpec) { -(it * PaperMotion.UNDER_PARALLAX).roundToInt() } +
        fadeIn(seekFade, initialAlpha = PaperMotion.UNDER_ALPHA)

@Composable
fun LedgerApp(
    vm: MainViewModel,
    pendingOpen: OpenRequest?,
    onOpenConsumed: () -> Unit,
) {
    val snapshotState by vm.snapshot.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val deletedTxns by vm.deletedTxns.collectAsStateWithLifecycle()
    val deletedAutopays by vm.deletedAutopays.collectAsStateWithLifecycle()
    // One-shot drill-down requests handed from The Month to the Activity tab.
    var activityCategoryFocus by rememberSaveable { mutableStateOf<String?>(null) }
    var activityMonthFocus by rememberSaveable { mutableStateOf<Int?>(null) }
    var activityDayFocus by rememberSaveable { mutableStateOf<Long?>(null) }
    val navController = rememberNavController()
    val sheets = remember { SheetController() }
    val tabReselect = remember { TabReselect() }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    // Which tab stays lit while a pushed page is on top. Updated whenever a tab root becomes
    // current, so it always reflects the tab the pushed page came from.
    var activeTabName by rememberSaveable { mutableStateOf(Tab.HOME.name) }
    LaunchedEffect(currentRoute) {
        Routes.tabFor(currentRoute)?.let { activeTabName = it.name }
    }

    fun onTab(tab: Tab) {
        val onPushedPage = currentRoute != null && Routes.tabFor(currentRoute) == null
        when {
            // Re-tapping the lit tab: from a pushed page it returns to that tab's root,
            // from the root itself it asks the tab to glide back to the top.
            currentRoute == tab.route -> tabReselect.fire(tab)
            onPushedPage && activeTabName == tab.name ->
                navController.popBackStack(tab.route, inclusive = false)
            else -> {
                activeTabName = tab.name
                navController.navigate(tab.route) {
                    // Save every tab's state, including when coming back to Home, so a month
                    // filter or a search in Activity survives a detour through another tab.
                    popUpTo(Routes.HOME) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
                // A tab tap is a promise: it lands on that tab's root. If the restored stack
                // still had a pushed page on top (e.g. The Month saved on Home), step back to
                // the root so the tab never reopens on a detail page.
                if (navController.currentDestination?.route != tab.route) {
                    navController.popBackStack(tab.route, inclusive = false)
                }
            }
        }
    }

    val openAdd: () -> Unit = { sheets.openAddPayment() }

    // The bar is lit for the tab the pushed page came from; on tab roots it follows the route.
    val barActive = Routes.tabFor(currentRoute) ?: Tab.valueOf(activeTabName)

    // "Today" is state, not a constant: it refreshes whenever the app comes back to the
    // foreground and once just after midnight, so Home / The Month never show a stale day.
    var today by remember { mutableStateOf(Dates.today()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) today = Dates.today()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(today) {
        val nextMidnight = Dates.millisOf(today.plusDays(1), LocalTime.MIDNIGHT, ZoneId.systemDefault())
        delay((nextMidnight - System.currentTimeMillis()).coerceAtLeast(1_000L) + 300L)
        today = Dates.today()
    }

    // Notification taps: open Add payment or jump to Autopay (and the due plan's sheet).
    // Waits for the first snapshot: NavHost only exists once there is data to show, and
    // navigating before its graph is set would throw on a cold start from a notification.
    val ready = snapshotState != null
    LaunchedEffect(pendingOpen, ready) {
        val request = pendingOpen ?: return@LaunchedEffect
        if (!ready) return@LaunchedEffect
        when (request.open) {
            Notifications.OPEN_ADD -> sheets.openAddPayment()
            Notifications.OPEN_MONTH -> {
                // Launcher shortcut: this month's report.
                if (currentRoute != Routes.MONTH) {
                    navController.navigate(Routes.month(today.year, today.monthValue))
                }
            }
            Notifications.OPEN_AUTOPAY -> {
                if (currentRoute != Routes.AUTOPAY) {
                    navController.navigate(Routes.AUTOPAY) {
                        popUpTo(Routes.HOME) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
                val id = request.autopayId
                if (id != null) {
                    val snap = withTimeoutOrNull(1500) {
                        vm.snapshot.first { it != null && it.categories.isNotEmpty() }
                    }
                    val plan = snap?.autopays?.firstOrNull { it.id == id }
                    if (plan != null && !plan.paused) sheets.openMarkPaid(id)
                }
            }
        }
        onOpenConsumed()
    }

    val haptics = rememberPlatformHaptics(vm.haptics)
    CompositionLocalProvider(
        LocalToday provides today,
        LocalHaptics provides haptics,
        LocalSheets provides sheets,
        LocalSnackbar provides vm.snackbar,
        LocalTabReselect provides tabReselect,
    ) {
        Box(Modifier.fillMaxSize().background(Ledger.Bg)) {
            val snapshot = snapshotState
            if (snapshot != null) {
                NavHost(
                    navController = navController,
                    startDestination = Routes.HOME,
                    modifier = Modifier.fillMaxSize(),
                    enterTransition = { enterMotion() },
                    exitTransition = { exitMotion() },
                    popEnterTransition = { popEnterMotion() },
                    popExitTransition = { popExitMotion() },
                    // NavHost plays these during a predictive-back gesture instead of pop* above.
                    // They are deliberately identical to popEnter/popExit so releasing the finger
                    // continues the same motion with no jump.
                    predictivePopEnterTransition = { _ -> popEnterMotion() },
                    predictivePopExitTransition = { _ -> popExitMotion() },
                ) {
                    composable(Routes.HOME) {
                        HomeScreen(
                            snapshot = snapshot,
                            onTab = ::onTab,
                            onAdd = openAdd,
                            onOpenMonth = { y, m -> navController.navigate(Routes.month(y, m)) },
                            onOpenReceipt = { id -> navController.navigate(Routes.receipt(id)) },
                            onEditAutopay = { id -> sheets.openEditAutopay(id) },
                            onMarkPaid = { id -> sheets.openMarkPaid(id) },
                            onRepeat = { id -> sheets.openRepeatPayment(id) },
                            onOpenBudget = { id -> sheets.openBudget(id) },
                            settings = settings,
                        )
                    }
                    composable(Routes.ACTIVITY) {
                        ActivityScreen(
                            snapshot = snapshot,
                            onTab = ::onTab,
                            onAdd = openAdd,
                            onOpenReceipt = { id -> navController.navigate(Routes.receipt(id)) },
                            focusCategoryId = activityCategoryFocus,
                            focusMonthInt = activityMonthFocus,
                            focusDayEpoch = activityDayFocus,
                            onFocusConsumed = {
                                activityCategoryFocus = null
                                activityMonthFocus = null
                                activityDayFocus = null
                            },
                        )
                    }
                    composable(Routes.AUTOPAY) {
                        AutopayScreen(
                            vm = vm,
                            snapshot = snapshot,
                            remindersOn = settings.autopayRemindersEnabled,
                            onTab = ::onTab,
                            onAdd = openAdd,
                            onOpenPlan = { id -> sheets.openEditAutopay(id) },
                            onAddPlan = { type -> sheets.openAddAutopay(type) },
                            onMarkPaid = { id -> sheets.openMarkPaid(id) },
                            onSkip = { id -> vm.skipAutopay(id) },
                        )
                    }
                    composable(Routes.SETTINGS) {
                        SettingsScreen(
                            vm = vm,
                            snapshot = snapshot,
                            settings = settings,
                            onTab = ::onTab,
                            onAdd = openAdd,
                            onOpenCategories = { navController.navigate(Routes.CATEGORIES) },
                            onOpenRules = { navController.navigate(Routes.RULES) },
                            onOpenTrash = { navController.navigate(Routes.TRASH) },
                            onOpenBudgets = { navController.navigate(Routes.BUDGETS) },
                            deletedCount = deletedTxns.size + deletedAutopays.size,
                        )
                    }

                    composable(
                        route = Routes.MONTH,
                        arguments = listOf(
                            navArgument("year") { type = NavType.IntType },
                            navArgument("month") { type = NavType.IntType },
                        ),
                    ) { entry ->
                        val year = entry.arguments?.getInt("year") ?: 2026
                        val month = entry.arguments?.getInt("month") ?: 1
                        MonthScreen(
                            year = year,
                            month = month,
                            snapshot = snapshot,
                            settings = settings,
                            onBack = { navController.popBackStack() },
                            onAdd = openAdd,
                            onOpenYear = { navController.navigate(Routes.year(year)) },
                            onOpenBudget = { id -> sheets.openBudget(id) },
                            onOpenMonth = { y, m ->
                                navController.navigate(Routes.month(y, m)) {
                                    popUpTo(Routes.MONTH) { inclusive = true }
                                }
                            },
                            onOpenCategory = { id, y, m ->
                                activityCategoryFocus = id
                                activityMonthFocus = y * 12 + m - 1
                                activityDayFocus = null
                                onTab(Tab.ACTIVITY)
                            },
                            onOpenDay = { date ->
                                activityDayFocus = date.toEpochDay()
                                activityCategoryFocus = null
                                activityMonthFocus = null
                                onTab(Tab.ACTIVITY)
                            },
                        )
                    }
                    composable(
                        route = Routes.RECEIPT,
                        arguments = listOf(navArgument("id") { type = NavType.StringType }),
                    ) { entry ->
                        val id = entry.arguments?.getString("id").orEmpty()
                        ReceiptScreen(
                            vm = vm,
                            snapshot = snapshot,
                            txnId = id,
                            onBack = { navController.popBackStack() },
                            onDuplicated = { newId ->
                                navController.navigate(Routes.receipt(newId)) {
                                    popUpTo(Routes.RECEIPT) { inclusive = true }
                                }
                            },
                            onRepeat = { id -> sheets.openRepeatPayment(id) },
                        )
                    }
                    composable(route = Routes.CATEGORIES) {
                        CategoriesScreen(
                            snapshot = snapshot,
                            onBack = { navController.popBackStack() },
                        )
                    }
                    composable(route = Routes.RULES) {
                        RulesScreen(
                            snapshot = snapshot,
                            onBack = { navController.popBackStack() },
                        )
                    }
                    composable(route = Routes.BUDGETS) {
                        BudgetsScreen(
                            snapshot = snapshot,
                            settings = settings,
                            onBack = { navController.popBackStack() },
                            onOpenBudget = { id -> sheets.openBudget(id) },
                        )
                    }
                    composable(
                        route = Routes.YEAR,
                        arguments = listOf(navArgument("year") { type = NavType.IntType }),
                    ) { entry ->
                        val year = entry.arguments?.getInt("year") ?: 2026
                        YearScreen(
                            year = year,
                            snapshot = snapshot,
                            settings = settings,
                            onBack = { navController.popBackStack() },
                            onOpenMonth = { y, m -> navController.navigate(Routes.month(y, m)) },
                            onOpenYear = { y ->
                                navController.navigate(Routes.year(y)) {
                                    popUpTo(Routes.YEAR) { inclusive = true }
                                }
                            },
                        )
                    }
                    composable(route = Routes.TRASH) {
                        TrashScreen(
                            snapshot = snapshot,
                            deletedTxns = deletedTxns,
                            deletedAutopays = deletedAutopays,
                            onBack = { navController.popBackStack() },
                            onRestoreTxn = { id -> vm.restoreDeletedTxn(id) },
                            onRestoreAutopay = { id -> vm.restoreDeletedAutopay(id) },
                            onClearTxns = { vm.purgeDeletedTxns() },
                            onClearAutopays = { vm.purgeDeletedAutopays() },
                        )
                    }
                }

                // The tab bar is persistent: it stays anchored while pushed pages slide over the
                // content (the lit tab stays on the section the page came from).
                BottomBar(
                    active = barActive,
                    onTab = ::onTab,
                    onAdd = openAdd,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )

                // Snackbar floats above the tab bar, under any open sheet (dialogs live in their own window).
                SnackbarHost(vm.snackbar, Modifier.align(Alignment.BottomCenter), bottomPadding = 96.dp)

                SheetHost(
                    vm = vm,
                    snapshot = snapshot,
                    settings = settings,
                    sheets = sheets,
                )
            }
        }
    }
}

@Composable
private fun SheetHost(
    vm: MainViewModel,
    snapshot: LedgerSnapshot,
    settings: LedgerSettings,
    sheets: SheetController,
) {
    val sheet = sheets.current ?: return
    // Programmatic close (after Save, Done, Delete…) asks the sheet to slide away;
    // the sheet reports back once its exit motion has finished so it is cleared right then.
    val token = sheets.openCount
    val close: () -> Unit = { sheets.closeAnimated() }
    val dismissed: () -> Unit = { sheets.onSheetDismissed(sheet, token) }
    val signal = sheets.closeSignal
    // A new sheet is fresh state: close signals from the previous sheet must never leak into it.
    androidx.compose.runtime.key(sheet, token) {
        when (sheet) {
            is Sheet.AddPayment -> AddPaymentSheet(vm, snapshot, sheet.editId, sheet.repeatFrom, onClose = close, closeSignal = signal, onDismissed = dismissed)
            is Sheet.AddAutopay -> AutopaySheet(
                vm, snapshot, sheet.editId, sheet.initialType,
                onMarkPaid = { id -> sheets.openMarkPaid(id) },
                onClose = close, closeSignal = signal, onDismissed = dismissed,
            )
            is Sheet.MarkPaid -> MarkPaidSheet(vm, snapshot, sheet.autopayId, onClose = close, closeSignal = signal, onDismissed = dismissed)
            is Sheet.EditNote -> NoteSheet(vm, snapshot, sheet.txnId, onClose = close, closeSignal = signal, onDismissed = dismissed)
            is Sheet.CategoryEditor -> CategorySheet(vm, snapshot, sheet.categoryId, sheet.type, onClose = close, closeSignal = signal, onDismissed = dismissed)
            is Sheet.RuleEditor -> RuleSheet(vm, snapshot, sheet.merchantKey, onClose = close, closeSignal = signal, onDismissed = dismissed)
            is Sheet.DailyReminder -> DailyReminderSheet(vm, settings, onClose = close, closeSignal = signal, onDismissed = dismissed)
            is Sheet.Export -> ExportSheet(snapshot, settings, onClose = close, closeSignal = signal, onDismissed = dismissed)
            is Sheet.Restore -> RestoreSheet(vm, onClose = close, closeSignal = signal, onDismissed = dismissed)
            is Sheet.Budget -> BudgetSheet(vm, snapshot, settings, sheet.categoryId, onClose = close, closeSignal = signal, onDismissed = dismissed)
            is Sheet.SavingsTarget -> SavingsTargetSheet(vm, settings, onClose = close, closeSignal = signal, onDismissed = dismissed)
            is Sheet.ImportCsv -> ImportCsvSheet(vm, onClose = close, closeSignal = signal, onDismissed = dismissed)
        }
    }
}

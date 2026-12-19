package com.paperledger.ui.settings

import android.Manifest
import android.app.Activity
import android.app.KeyguardManager
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.Type
import com.paperledger.core.designsystem.components.Callout
import com.paperledger.core.designsystem.components.CalloutTone
import com.paperledger.core.designsystem.components.ConfirmDialog
import com.paperledger.core.designsystem.components.LedgerSheet
import com.paperledger.core.designsystem.components.LedgerToggle
import com.paperledger.core.designsystem.components.MonoTag
import com.paperledger.core.designsystem.components.PageHeader
import com.paperledger.core.designsystem.components.SettingRow
import com.paperledger.core.designsystem.components.SettingsGroup
import com.paperledger.core.reminders.Notifications
import com.paperledger.ui.LocalNavigator
import com.paperledger.ui.LocalSheets
import com.paperledger.ui.LocalTabBarPadding
import com.paperledger.ui.LocalTabReselect
import com.paperledger.ui.Sheet
import com.paperledger.ui.Tab
import com.paperledger.ui.ledgerViewModel
import com.paperledger.ui.sheets.NotificationsOffNotice
import kotlinx.coroutines.flow.filter

@Composable
fun SettingsScreen() {
    val viewModel = ledgerViewModel { SettingsViewModel(it.store, it.clock, it.actions) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val current = state ?: return
    SettingsContent(current, viewModel)
}

@Composable
private fun SettingsContent(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
) {
    val haptics = LocalHaptics.current
    val navigator = LocalNavigator.current
    val sheets = LocalSheets.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val keyguard = remember { context.getSystemService(KeyguardManager::class.java) }
    var deviceSecure by remember { mutableStateOf(keyguard?.isDeviceSecure == true) }
    var pendingLockChange by remember { mutableStateOf<Boolean?>(null) }
    val appLockLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val want = pendingLockChange
        pendingLockChange = null
        if (want != null && result.resultCode == Activity.RESULT_OK) viewModel.setAppLock(want)
    }
    fun requestAppLockChange(on: Boolean) {
        val manager = keyguard
        if (manager == null || !manager.isDeviceSecure) return
        val confirm = manager.createConfirmDeviceCredentialIntent(
            if (on) "Turn on app lock" else "Turn off app lock",
            "Confirm your screen lock",
        ) ?: return
        pendingLockChange = on
        appLockLauncher.launch(confirm)
    }
    var confirmLoadSample by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var showLicences by remember { mutableStateOf(false) }
    var remindersBlocked by remember { mutableStateOf(false) }
    var hapticsOn by remember { mutableStateOf(state.hapticsEnabled) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                deviceSecure = keyguard?.isDeviceSecure == true
                if (remindersBlocked && Notifications.areEnabled(context)) {
                    remindersBlocked = false
                    viewModel.setAutopayReminders(true)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted && Notifications.areEnabled(context)) {
            remindersBlocked = false
            viewModel.setAutopayReminders(true)
        } else {
            remindersBlocked = true
            viewModel.setAutopayReminders(false)
        }
    }

    fun setAutopayReminders(on: Boolean) {
        if (!on) {
            remindersBlocked = false
            viewModel.setAutopayReminders(false)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        if (!Notifications.areEnabled(context)) {
            remindersBlocked = true
            return
        }
        remindersBlocked = false
        viewModel.setAutopayReminders(true)
    }

    if (confirmLoadSample) {
        ConfirmDialog(
            kicker = "Prototype data",
            title = "Load the sample ledger?",
            body = "This replaces everything in the ledger with the December sample from the design boards — 24 payments, four autopays and twelve merchant rules, anchored to today's month.",
            confirmLabel = "Load sample ledger",
            onConfirm = {
                confirmLoadSample = false
                viewModel.loadSample()
            },
            onDismiss = { confirmLoadSample = false },
        )
    }
    if (confirmReset) {
        ConfirmDialog(
            kicker = "Start over",
            title = "Clear the whole ledger?",
            body = "Every payment, autopay, merchant rule and custom label is removed. Your reminders and preferences stay as they are.",
            confirmLabel = "Clear everything",
            onConfirm = {
                confirmReset = false
                viewModel.resetEverything()
            },
            onDismiss = { confirmReset = false },
        )
    }
    if (showLicences) {
        LicenceSheet(onDismiss = { showLicences = false })
    }

    val scrollState = rememberScrollState()
    val reselect = LocalTabReselect.current
    LaunchedEffect(reselect) {
        reselect.events.filter { it == Tab.SETTINGS }.collect { scrollState.animateScrollTo(0) }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Ledger.Linen),
    ) {
        PageHeader(
            title = "Settings",
            trailing = {
                MonoTag(
                    text = "LOCAL ONLY",
                    style = Type.mono.copy(letterSpacing = 0.06.em),
                    modifier = Modifier.padding(end = 4.dp),
                )
            },
        )
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp),
        ) {
            SettingsGroup(kicker = "Plan") {
                SettingRow(
                    title = "Budgets",
                    summary = state.budgetsSummary,
                    trailing = { SettingChevron() },
                    onClick = { navigator.openBudgets() },
                )
                SettingsRowDivider()
                SettingRow(
                    title = "Savings target",
                    summary = state.savingsTargetSummary,
                    trailing = { SettingChevron() },
                    onClick = { sheets.open(Sheet.SavingsTarget) },
                )
                SettingsRowDivider()
                SettingRow(
                    title = "Categories",
                    summary = "Food, transport, bills and more",
                    trailing = { SettingChevron() },
                    onClick = { navigator.openCategories() },
                )
                SettingsRowDivider()
                SettingRow(
                    title = "Merchant rules",
                    summary = state.rulesSummary,
                    trailing = { SettingChevron() },
                    onClick = { navigator.openRules() },
                )
            }

            SettingsGroup(kicker = "Experience") {
                SettingRow(
                    title = "Autopay reminders",
                    summary = "09:00 · day before and due day",
                    trailing = {
                        LedgerToggle(
                            checked = state.autopayRemindersEnabled,
                            onCheckedChange = { setAutopayReminders(it) },
                            contentDescription = "Autopay reminders",
                        )
                    },
                )
                SettingsRowDivider()
                SettingRow(
                    title = "Daily nudge",
                    summary = "A nudge to record your spends",
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = state.dailyNudgeTime,
                                style = Type.mono.copy(color = Ledger.Muted),
                            )
                            Spacer(Modifier.width(4.dp))
                            SettingChevron()
                        }
                    },
                    onClick = { sheets.open(Sheet.DailyReminder) },
                )
                SettingsRowDivider()
                SettingRow(
                    title = "Haptics",
                    summary = "A quiet tap on keys, chips and saves",
                    trailing = {
                        LedgerToggle(
                            checked = hapticsOn,
                            onCheckedChange = { on ->
                                hapticsOn = on
                                viewModel.setHaptics(on)
                                if (on) haptics.toggle(true)
                            },
                            contentDescription = "Haptics",
                        )
                    },
                )
                SettingsRowDivider()
                SettingRow(
                    title = "Payment confirmations",
                    summary = "A quiet note after each save",
                    trailing = {
                        LedgerToggle(
                            checked = state.paymentConfirmationEnabled,
                            onCheckedChange = { viewModel.setPaymentConfirmation(it) },
                            contentDescription = "Payment confirmations",
                        )
                    },
                )
                SettingsRowDivider()
                SettingRow(
                    title = "App lock",
                    summary = when {
                        !deviceSecure -> "Keep your ledger behind your device screen lock"
                        state.appLockEnabled -> "Your device screen lock protects this ledger"
                        else -> "Asks for your screen lock on open"
                    },
                    trailing = {
                        LedgerToggle(
                            checked = state.appLockEnabled && deviceSecure,
                            onCheckedChange = { on -> requestAppLockChange(on) },
                            enabled = deviceSecure,
                            contentDescription = "App lock",
                        )
                    },
                )
            }
            if (remindersBlocked) {
                NotificationsOffNotice(
                    text = "Paper Ledger can't send renewal reminders until notifications are allowed for it. Your plans still track renewals here.",
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            if (!deviceSecure) {
                Callout(
                    text = "Set a screen lock on this phone first.",
                    tone = CalloutTone.Attention,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }

            SettingsGroup(kicker = "Your data") {
                SettingRow(
                    title = "Export & backup",
                    summary = state.exportSummary,
                    trailing = { SettingChevron() },
                    onClick = { sheets.open(Sheet.Export) },
                )
                SettingsRowDivider()
                SettingRow(
                    title = "Import CSV",
                    summary = "Add payments from a Paper Ledger CSV",
                    trailing = { SettingChevron() },
                    onClick = { sheets.open(Sheet.ImportCsv) },
                )
                SettingsRowDivider()
                SettingRow(
                    title = "Restore a backup",
                    summary = "Bring a JSON backup back in",
                    trailing = { SettingChevron() },
                    onClick = { sheets.open(Sheet.Restore) },
                )
                SettingsRowDivider()
                SettingRow(
                    title = "Recently deleted",
                    summary = state.deletedSummary,
                    trailing = {
                        if (state.deletedCount > 0) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "${state.deletedCount}",
                                    style = Type.mono.copy(color = Ledger.Muted),
                                )
                                Spacer(Modifier.width(4.dp))
                                SettingChevron()
                            }
                        } else {
                            SettingChevron()
                        }
                    },
                    onClick = { navigator.openTrash() },
                )
                SettingsRowDivider()
                SettingRow(
                    title = "Automatic SMS capture",
                    summary = "Planned for a later release",
                    trailing = {
                        LedgerToggle(
                            checked = false,
                            onCheckedChange = {},
                            enabled = false,
                            contentDescription = "Automatic SMS capture",
                        )
                    },
                )
            }

            SettingsGroup(kicker = "Privacy") {
                SettingRow(
                    title = "Private by design",
                    summary = "No account, no cloud, no network. Your ledger stays on this phone.",
                )
            }

            SettingsGroup(kicker = "Prototype") {
                SettingRow(
                    title = "Load sample ledger",
                    summary = "December figures from the design boards",
                    trailing = {
                        Text(
                            text = "Load",
                            style = Type.link,
                            color = Ledger.Ink,
                        )
                    },
                    onClick = { confirmLoadSample = true },
                )
                SettingsRowDivider()
                SettingRow(
                    title = "Start over",
                    summary = "Clear every payment, plan and rule",
                    trailing = {
                        Text(
                            text = "Clear",
                            style = Type.link,
                            color = Ledger.ClayInk,
                        )
                    },
                    onClick = { confirmReset = true },
                )
            }

            SettingsGroup(kicker = "About") {
                SettingRow(
                    title = "Paper Ledger",
                    summary = "Version 0.1 · offline, private by default",
                )
                SettingsRowDivider()
                SettingRow(
                    title = "Licences",
                    summary = "IBM Plex · SIL Open Font License 1.1",
                    trailing = { SettingChevron() },
                    onClick = { showLicences = true },
                )
            }

            Spacer(Modifier.height(LocalTabBarPadding.current + 24.dp))
        }
    }
}

@Composable
private fun LicenceSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val licenceText = remember(context) {
        runCatching {
            context.assets.open("licenses/OFL-IBMPlex.txt").bufferedReader().use { it.readText() }
        }.getOrDefault("")
    }
    LedgerSheet(
        title = "Licences",
        onDismissRequest = onDismiss,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                text = licenceText,
                style = Type.meta,
                color = Ledger.Muted,
                modifier = Modifier.padding(bottom = 18.dp),
            )
        }
    }
}

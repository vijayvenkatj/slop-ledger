package com.paperledger.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperledger.core.data.LedgerSettings
import com.paperledger.core.date.Dates
import com.paperledger.core.design.ConfirmDialog
import com.paperledger.core.design.Dateline
import com.paperledger.core.design.Hairline
import com.paperledger.core.design.InkRule
import com.paperledger.core.design.Label
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LedgerToggle
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.Type
import com.paperledger.core.design.tap
import com.paperledger.core.model.LedgerSnapshot
import com.paperledger.app.LedgerActions
import com.paperledger.ui.Sheet
import com.paperledger.ui.Tab
import com.paperledger.ui.TabScaffold
import com.paperledger.ui.rememberNavBarBottom
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.paperledger.core.reminders.Notifications
import com.paperledger.ui.sheets.NotificationsOffNotice
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.flow.filter
import com.paperledger.ui.LocalTabReselect
import com.paperledger.core.money.Money
import com.paperledger.core.design.LocalToday
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.graphics.Color
import android.app.KeyguardManager

@Composable
fun SettingsScreen(
    vm: LedgerActions,
    snapshot: LedgerSnapshot,
    settings: LedgerSettings,
    onTab: (Tab) -> Unit,
    onAdd: () -> Unit,
    onOpenCategories: () -> Unit,
    onOpenRules: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenBudgets: () -> Unit,
    deletedCount: Int,
) {
    val haptics = LocalHaptics.current
    val today = LocalToday.current
    // Automatic backup: pick a folder once (SAF, persisted permission); every ledger change
    // then quietly refreshes paper-ledger-autobackup.json inside it.
    val backupFolderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) vm.setBackupFolder(uri)
    }
    val sheets = com.paperledger.ui.LocalSheets.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    // App lock needs a device screen lock: re-check on every resume (the user may set one in
    // system settings and come straight back) and authenticate before changing the toggle.
    val keyguard = remember { context.getSystemService(KeyguardManager::class.java) }
    var deviceSecure by remember { mutableStateOf(keyguard?.isDeviceSecure == true) }
    var pendingLockChange by remember { mutableStateOf<Boolean?>(null) }
    val appLockLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val want = pendingLockChange
        pendingLockChange = null
        if (want != null && result.resultCode == android.app.Activity.RESULT_OK) vm.setAppLock(want)
    }
    fun requestAppLockChange(on: Boolean) {
        val km = keyguard
        if (km == null || !km.isDeviceSecure) return
        val confirm = km.createConfirmDeviceCredentialIntent(
            if (on) "Turn on app lock" else "Turn off app lock",
            "Confirm your screen lock",
        ) ?: return
        pendingLockChange = on
        appLockLauncher.launch(confirm)
    }
    var confirmLoadSample by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var remindersBlocked by remember { mutableStateOf(false) }
    // Optimistic local value for the haptic toggle: the knob moves on the tap itself,
    // not one DataStore round-trip later.
    var hapticsOn by remember { mutableStateOf(settings.hapticsEnabled) }

    // Back from system notification settings with notifications allowed: honour the choice the
    // user already made by switching autopay reminders on.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                deviceSecure = keyguard?.isDeviceSecure == true
                if (remindersBlocked && Notifications.areEnabled(context)) {
                    remindersBlocked = false
                    vm.setAutopayReminders(true)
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
            vm.setAutopayReminders(true)
        } else {
            remindersBlocked = true
            vm.setAutopayReminders(false)
        }
    }

    // Same gate as the daily reminder sheet: Android 13+ asks for notification permission the
    // first time a reminder is switched on, never at launch.
    fun setAutopayReminders(on: Boolean) {
        if (!on) {
            remindersBlocked = false
            vm.setAutopayReminders(false)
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
        vm.setAutopayReminders(true)
    }

    if (confirmLoadSample) {
        ConfirmDialog(
            kicker = "Prototype data",
            title = "Load the sample ledger?",
            body = "This replaces everything in the ledger with the December sample from the design boards — 24 payments, four autopays and twelve merchant rules, anchored to today's month.",
            confirmLabel = "Load sample ledger",
            onConfirm = {
                confirmLoadSample = false
                vm.loadSample()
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
                vm.resetEverything()
            },
            onDismiss = { confirmReset = false },
        )
    }

    val scrollState = rememberScrollState()
    val reselect = LocalTabReselect.current
    LaunchedEffect(reselect) {
        reselect.events.filter { it == Tab.SETTINGS }.collect { scrollState.animateScrollTo(0) }
    }

    TabScaffold {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(scrollState)
                .padding(top = 6.dp),
        ) {
            Column(Modifier.padding(horizontal = 26.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Label("Preferences")
                    Dateline("Local only")
                }
                Text("Settings", style = Type.pageTitle, modifier = Modifier.padding(top = 4.dp))
                InkRule(Modifier.padding(top = 18.dp))

                // ---------------------------------------------------------- Reminders
                SettingsSection("Reminders")
                SettingsRow(
                    title = "Daily log reminder",
                    subtitle = "a nudge to record your spends",
                    onClick = { haptics.select(); sheets.open(Sheet.DailyReminder()) },
                ) {
                    Text(
                        text = if (settings.dailyReminderEnabled) Dates.formatMinutesOfDay(settings.dailyReminderMinutes) else "Off",
                        style = Type.value,
                        color = if (settings.dailyReminderEnabled) Ledger.Ink else Ledger.Muted,
                    )
                }
                SettingsRow(
                    title = "Autopay reminders",
                    subtitle = "the day before each renewal",
                ) {
                    LedgerToggle(checked = settings.autopayRemindersEnabled, onChange = { setAutopayReminders(it) })
                }
                if (remindersBlocked) {
                    NotificationsOffNotice(
                        text = "Paper Ledger can't send renewal reminders until notifications are allowed for it. Your plans still track renewals here.",
                        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                    )
                }
                SettingsRow(
                    title = "Payment confirmations",
                    subtitle = "a quiet note after each save",
                ) {
                    LedgerToggle(checked = settings.paymentConfirmationEnabled, onChange = { vm.setPaymentConfirmation(it) })
                }

                // ---------------------------------------------------------- Labels
                SettingsSection("Labels")
                SettingsRow(
                    title = "Categories",
                    subtitle = "food, transport, bills and more",
                    onClick = { haptics.select(); onOpenCategories() },
                ) {
                    Chevron()
                }
                SettingsRow(
                    title = "Merchant rules",
                    subtitle = "learned from your labels",
                    onClick = { haptics.select(); onOpenRules() },
                ) {
                    Text("${snapshot.rules.size}", style = Type.value)
                }

                // ---------------------------------------------------------- Plan
                SettingsSection("Plan")
                SettingsRow(
                    title = "Budgets",
                    subtitle = when {
                        settings.monthlyBudgetPaise > 0L ->
                            "${Money.formatRupees(settings.monthlyBudgetPaise)} a month" +
                                if (settings.categoryBudgets.isNotEmpty()) " · ${settings.categoryBudgets.size} label budgets" else ""
                        settings.categoryBudgets.isNotEmpty() -> "${settings.categoryBudgets.size} label budgets"
                        else -> "monthly limits, quietly kept"
                    },
                    onClick = { haptics.select(); onOpenBudgets() },
                ) {
                    Chevron()
                }
                SettingsRow(
                    title = "Savings target",
                    subtitle = if (settings.monthlySavingsTargetPaise > 0L) "${Money.formatRupees(settings.monthlySavingsTargetPaise)} a month to keep"
                    else "an optional amount to keep each month",
                    onClick = { haptics.select(); sheets.open(Sheet.SavingsTarget()) },
                ) {
                    Chevron()
                }

                // ---------------------------------------------------------- Data
                SettingsSection("Data")
                SettingsRow(
                    title = "Export",
                    subtitle = "CSV or JSON — your data, always yours",
                    onClick = { haptics.select(); sheets.open(Sheet.Export()) },
                ) {
                    Chevron()
                }
                SettingsRow(
                    title = "Import CSV",
                    subtitle = "add payments from a Paper Ledger CSV",
                    onClick = { haptics.select(); sheets.open(Sheet.ImportCsv()) },
                ) {
                    Chevron()
                }
                SettingsRow(
                    title = "Restore backup",
                    subtitle = "bring a JSON backup back in",
                    onClick = { haptics.select(); sheets.open(Sheet.Restore()) },
                ) {
                    Chevron()
                }
                val backupFailed = settings.backupFolderUri != null && settings.backupFailed
                SettingsRow(
                    title = "Automatic backup",
                    subtitle = when {
                        settings.backupFolderUri == null -> "a JSON copy to a folder you pick"
                        backupFailed && settings.backupLastAt > 0L ->
                            "couldn't save · last saved ${Dates.formatContext(settings.backupLastAt, today).lowercase()}"
                        backupFailed -> "couldn't save · no copy written yet"
                        settings.backupLastAt > 0L -> "on · saved ${Dates.formatContext(settings.backupLastAt, today).lowercase()}"
                        else -> "on · saving on every change"
                    },
                    subtitleColor = if (backupFailed) Ledger.Error else Ledger.Muted,
                    subtitleMaxLines = if (backupFailed) 2 else 1,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        when {
                            settings.backupFolderUri == null -> Unit
                            backupFailed -> Text(
                                "CHOOSE FOLDER",
                                style = Type.micro.copy(color = Ledger.Accent),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .tap {
                                        haptics.select()
                                        backupFolderLauncher.launch(null)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 11.dp),
                            )
                            else -> Text(
                                "BACK UP",
                                style = Type.micro.copy(color = Ledger.Accent),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .tap {
                                        haptics.select()
                                        vm.backupNow()
                                    }
                                    .padding(horizontal = 8.dp, vertical = 11.dp),
                            )
                        }
                        LedgerToggle(
                            checked = settings.backupFolderUri != null,
                            onChange = { on ->
                                if (on) backupFolderLauncher.launch(null) else vm.setBackupFolder(null)
                            },
                        )
                    }
                }
                SettingsRow(
                    title = "Recently deleted",
                    subtitle = if (deletedCount == 0) "nothing removed yet" else "payments and plans you removed",
                    onClick = { haptics.select(); onOpenTrash() },
                ) {
                    if (deletedCount > 0) {
                        Text("$deletedCount", style = Type.value)
                    } else {
                        Chevron()
                    }
                }
                SettingsRow(
                    title = "Automatic SMS capture",
                    subtitle = "planned for a later release",
                ) {
                    LedgerToggle(checked = false, enabled = false, onChange = {})
                }

                // ---------------------------------------------------------- Privacy
                SettingsSection("Privacy")
                SettingsRow(
                    title = "App lock",
                    subtitle = when {
                        !deviceSecure -> "set a screen lock on this phone first"
                        settings.appLockEnabled -> "your device screen lock protects this ledger"
                        else -> "keep your ledger behind your device screen lock"
                    },
                    subtitleColor = if (!deviceSecure) Ledger.Error else Ledger.Muted,
                    subtitleMaxLines = if (!deviceSecure) 2 else 1,
                ) {
                    LedgerToggle(
                        checked = settings.appLockEnabled && deviceSecure,
                        enabled = deviceSecure,
                        onChange = { on -> requestAppLockChange(on) },
                    )
                }

                // ---------------------------------------------------------- Feel
                SettingsSection("Feel")
                SettingsRow(
                    title = "Haptic feedback",
                    subtitle = "a quiet tap on keys, chips and saves",
                ) {
                    LedgerToggle(
                        checked = hapticsOn,
                        onChange = {
                            hapticsOn = it
                            vm.setHaptics(it)
                            // Switching haptics back on confirms itself with one quiet heavy click.
                            if (it) haptics.toggle(true)
                        },
                    )
                }

                // ---------------------------------------------------------- Prototype
                SettingsSection("Prototype")
                SettingsRow(
                    title = "Load sample ledger",
                    subtitle = "December figures from the design boards",
                    onClick = { haptics.select(); confirmLoadSample = true },
                ) {
                    Text("Load", style = Type.kvLink)
                }
                SettingsRow(
                    title = "Start over",
                    subtitle = "clear every payment, plan and rule",
                    onClick = { haptics.select(); confirmReset = true },
                ) {
                    Text("Clear", style = Type.kvLink)
                }

                // ---------------------------------------------------------- About
                SettingsSection("About")
                Row(
                    Modifier.fillMaxWidth().height(56.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Paper Ledger", style = Type.rowName)
                        Spacer(Modifier.height(2.dp))
                        Text("version 0.1 · offline, private by default", style = Type.caption)
                    }
                }
                Hairline()
            }
            Spacer(Modifier.height(66.dp + 28.dp + rememberNavBarBottom()))
        }
    }
}

@Composable
private fun SettingsSection(title: String) {
    Column(Modifier.fillMaxWidth().padding(top = 20.dp)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 7.dp)) {
            Label(title)
        }
        Hairline()
    }
}

@Composable
fun SettingsRow(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    subtitleColor: Color = Ledger.Muted,
    subtitleMaxLines: Int = 1,
    trailing: @Composable () -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        Row(
            modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .then(if (onClick != null) Modifier.tap(onClick = onClick) else Modifier)
                .padding(vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = Type.rowName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = Type.caption, color = subtitleColor, maxLines = subtitleMaxLines, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(12.dp))
            trailing()
        }
        Hairline()
    }
}

@Composable
fun Chevron(modifier: Modifier = Modifier) {
    Text(
        text = "›",
        style = Type.caption.copy(
            fontFamily = com.paperledger.core.design.SansFamily,
            fontStyle = androidx.compose.ui.text.font.FontStyle.Normal,
            fontWeight = FontWeight.Normal,
            fontSize = 18.sp,
            lineHeight = 20.sp,
        ),
        color = Ledger.Muted,
        textAlign = TextAlign.Center,
        modifier = modifier,
    )
}

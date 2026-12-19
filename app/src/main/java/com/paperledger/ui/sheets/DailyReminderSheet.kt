package com.paperledger.ui.sheets

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.paperledger.app.LedgerActions
import com.paperledger.app.LedgerStore
import com.paperledger.core.date.Dates
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.Type
import com.paperledger.core.designsystem.components.Callout
import com.paperledger.core.designsystem.components.CalloutTone
import com.paperledger.core.designsystem.components.LedgerSheet
import com.paperledger.core.designsystem.components.LedgerToggle
import com.paperledger.core.designsystem.components.ListDivider
import com.paperledger.core.designsystem.components.PrimaryButton
import com.paperledger.core.designsystem.components.StepArrows
import com.paperledger.core.reminders.Notifications
import com.paperledger.ui.ledgerViewModel
import java.time.LocalDateTime
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@Immutable
private data class DailyReminderUiState(
    val enabled: Boolean,
    val minutes: Int,
)

private class DailyReminderViewModel(
    store: LedgerStore,
    private val actions: LedgerActions,
) : ViewModel() {
    val state: StateFlow<DailyReminderUiState?> = store.settings
        .map { DailyReminderUiState(enabled = it.dailyReminderEnabled, minutes = it.dailyReminderMinutes) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setDailyReminder(enabled: Boolean, minutes: Int) = actions.setDailyReminder(enabled, minutes)
}

@Composable
fun DailyReminderSheet(
    onClose: () -> Unit,
    closeSignal: Int = 0,
    onDismissed: () -> Unit = onClose,
) {
    val viewModel = ledgerViewModel { DailyReminderViewModel(it.store, it.actions) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val current = state ?: return
    DailyReminderContent(
        state = current,
        viewModel = viewModel,
        onClose = onClose,
        closeSignal = closeSignal,
        onDismissed = onDismissed,
    )
}

@Composable
private fun DailyReminderContent(
    state: DailyReminderUiState,
    viewModel: DailyReminderViewModel,
    onClose: () -> Unit,
    closeSignal: Int,
    onDismissed: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var enabled by remember { mutableStateOf(state.enabled) }
    var minutes by remember { mutableStateOf(state.minutes) }
    var denied by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (Notifications.areEnabled(context)) denied = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            denied = false
            enabled = true
            viewModel.setDailyReminder(true, minutes)
        } else {
            denied = true
            enabled = false
            viewModel.setDailyReminder(false, minutes)
        }
    }

    fun enable() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        if (!Notifications.areEnabled(context)) {
            denied = true
            return
        }
        denied = false
        enabled = true
        viewModel.setDailyReminder(true, minutes)
    }

    fun disable() {
        denied = false
        enabled = false
        viewModel.setDailyReminder(false, minutes)
    }

    fun setTime(newMinutes: Int) {
        minutes = newMinutes
        viewModel.setDailyReminder(enabled, newMinutes)
    }

    LedgerSheet(
        title = "Daily nudge",
        onDismissRequest = onDismissed,
        closeSignal = closeSignal,
        dragWholePanel = true,
        footer = {
            PrimaryButton(
                text = "Save",
                onClick = onClose,
            )
        },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Remind me daily",
                        style = Type.bodyStrong,
                        color = Ledger.Ink,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "\"Any spends today?\" — takes two taps.",
                        style = Type.meta,
                        color = Ledger.Muted,
                    )
                }
                Spacer(Modifier.width(12.dp))
                LedgerToggle(
                    checked = enabled,
                    onCheckedChange = { on -> if (on) enable() else disable() },
                    contentDescription = "Remind me daily",
                )
            }
            Spacer(Modifier.height(12.dp))
            ListDivider(inset = 0.dp, endInset = 0.dp)
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Time",
                        style = Type.bodyStrong,
                        color = Ledger.Ink,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (enabled) "Next: ${nextNudgeLabel(minutes)}" else "When the daily nudge should arrive",
                        style = Type.meta,
                        color = Ledger.Muted,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = Dates.formatMinutesOfDay(minutes),
                    style = Type.mono.copy(color = if (enabled) Ledger.Ink else Ledger.Muted),
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (enabled) "You'll get a gentle nudge at this time, every day." else "Off — no daily nudge will be sent.",
                style = Type.meta,
                color = Ledger.Muted,
            )
            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TimeStepper(
                    label = "Hour",
                    value = hourLabel(minutes),
                    onPrevious = { setTime((minutes + 23 * 60) % (24 * 60)) },
                    onNext = { setTime((minutes + 60) % (24 * 60)) },
                )
                TimeStepper(
                    label = "Minute",
                    value = (minutes % 60).toString().padStart(2, '0'),
                    onPrevious = { setTime((minutes + 24 * 60 - 5) % (24 * 60)) },
                    onNext = { setTime((minutes + 5) % (24 * 60)) },
                )
            }
            if (denied) {
                Spacer(Modifier.height(14.dp))
                NotificationsOffNotice(
                    text = "Paper Ledger can't show a reminder until notifications are allowed for it. Nothing else changes — your ledger works either way.",
                )
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

private fun hourLabel(minutes: Int): String {
    val hour24 = (minutes / 60).coerceIn(0, 23)
    val hour = if (hour24 == 0) 12 else if (hour24 > 12) hour24 - 12 else hour24
    return "$hour ${if (hour24 < 12) "AM" else "PM"}".uppercase(Locale.ROOT)
}

private fun nextNudgeLabel(minutes: Int): String {
    val now = LocalDateTime.now()
    val next = Dates.nextOccurrenceOfTime(now, minutes)
    val today = now.toLocalDate()
    return when (next.toLocalDate()) {
        today -> "today"
        today.plusDays(1) -> "tomorrow"
        else -> "on ${Dates.formatDayMonth(next.toLocalDate())}"
    }
}

@Composable
fun NotificationsOffNotice(text: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Callout(
        text = text,
        modifier = modifier,
        tone = CalloutTone.Attention,
        actionLabel = "Open settings",
        onAction = { openNotificationSettings(context) },
    )
}

private fun openNotificationSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
    }
    runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

@Composable
private fun TimeStepper(
    label: String,
    value: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label.uppercase(Locale.ROOT),
            style = Type.labelSmall,
            color = Ledger.Muted,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = Type.rowTitle,
            color = Ledger.Ink,
            maxLines = 1,
        )
        StepArrows(
            onPrevious = onPrevious,
            onNext = onNext,
            previousLabel = "$label earlier",
            nextLabel = "$label later",
        )
    }
}

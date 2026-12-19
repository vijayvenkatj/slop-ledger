package com.paperledger.ui.sheets

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.paperledger.core.data.LedgerSettings
import com.paperledger.core.date.Dates
import com.paperledger.core.design.Dot
import com.paperledger.core.design.Hairline
import com.paperledger.core.design.InkButton
import com.paperledger.core.design.Label
import com.paperledger.core.design.Ledger
import com.paperledger.core.design.LedgerSheet
import com.paperledger.core.design.LedgerToggle
import com.paperledger.core.design.LocalHaptics
import com.paperledger.core.design.QuietLink
import com.paperledger.core.design.Type
import com.paperledger.core.reminders.Notifications
import com.paperledger.app.LedgerActions
import java.util.Locale
import com.paperledger.core.design.StepKey

/**
 * Daily log reminder settings: on/off, time stepper and the notification-permission flow.
 * On Android 13+ enabling asks for POST_NOTIFICATIONS; if denied, an inline explanation
 * with an "Open settings" link is shown instead of silently failing.
 */
@Composable
fun DailyReminderSheet(
    vm: LedgerActions,
    settings: LedgerSettings,
    onClose: () -> Unit,
    closeSignal: Int = 0,
    onDismissed: () -> Unit = onClose,
) {
    val context = LocalContext.current
    val haptics = LocalHaptics.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var enabled by remember { mutableStateOf(settings.dailyReminderEnabled) }
    var minutes by remember { mutableStateOf(settings.dailyReminderMinutes) }
    var allowed by remember { mutableStateOf(Notifications.areEnabled(context)) }
    var denied by remember { mutableStateOf(false) }

    // Re-check when coming back from system settings.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                allowed = Notifications.areEnabled(context)
                if (allowed) denied = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        allowed = Notifications.areEnabled(context)
        if (granted) {
            denied = false
            enabled = true
            vm.setDailyReminder(true, minutes)
        } else {
            denied = true
            enabled = false
            vm.setDailyReminder(false, minutes)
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
        vm.setDailyReminder(true, minutes)
    }

    fun disable() {
        denied = false
        enabled = false
        vm.setDailyReminder(false, minutes)
    }

    fun setTime(newMinutes: Int) {
        minutes = newMinutes
        if (enabled) vm.setDailyReminder(true, newMinutes) else vm.setDailyReminder(false, newMinutes)
    }

    LedgerSheet(onDismissRequest = onDismissed, closeSignal = closeSignal, dragWholePanel = true) {
        Label("Daily reminder", Modifier.align(Alignment.CenterHorizontally).padding(top = 2.dp))
        Spacer(Modifier.height(6.dp))
        Text(
            text = Dates.formatMinutesOfDay(minutes),
            style = Type.total.copy(
                fontSize = 46.sp,
                letterSpacing = (-1.4).sp,
                color = if (enabled) Ledger.Ink else Ledger.AmountZero,
            ),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        )
        Text(
            text = if (enabled) "You'll get a gentle nudge at this time, every day."
            else "Off — no daily nudge will be sent.",
            style = Type.caption.copy(fontSize = 13.5.sp, lineHeight = 19.sp),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        )

        Spacer(Modifier.height(18.dp))
        Row(
            Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Remind me daily", style = Type.body)
                Spacer(Modifier.height(2.dp))
                Text("\"Any spends today?\" — takes two taps.", style = Type.caption)
            }
            Spacer(Modifier.width(12.dp))
            LedgerToggle(
                checked = enabled,
                onChange = { on -> if (on) enable() else disable() },
            )
        }
        Hairline()

        // ---- time stepper
        Row(
            Modifier.fillMaxWidth().padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Time", style = Type.body)
                Spacer(Modifier.height(2.dp))
                Text(
                    if (enabled) "Next: ${nextNudgeLabel(minutes)}" else "When the daily nudge should arrive",
                    style = Type.caption,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TimeStepper(
                    label = "Hour",
                    value = hourLabel(minutes),
                    onMinus = { haptics.step(); setTime((minutes + 23 * 60) % (24 * 60)) },
                    onPlus = { haptics.step(); setTime((minutes + 60) % (24 * 60)) },
                )
                Spacer(Modifier.width(6.dp))
                TimeStepper(
                    label = "Min",
                    value = (minutes % 60).toString().padStart(2, '0'),
                    onMinus = { haptics.step(); setTime((minutes + 24 * 60 - 5) % (24 * 60)) },
                    onPlus = { haptics.step(); setTime((minutes + 5) % (24 * 60)) },
                )
            }
        }

        if (denied) {
            NotificationsOffNotice(
                text = "Paper Ledger can't show a reminder until notifications are allowed for it. Nothing else changes — your ledger works either way.",
            )
            Spacer(Modifier.height(12.dp))
        }

        InkButton(
            text = "Done",
            height = 52.dp,
            modifier = Modifier.padding(top = 4.dp),
            onClick = onClose,
        )
    }
}

private fun hourLabel(minutes: Int): String {
    val h = (minutes / 60).coerceIn(0, 23)
    val hour = if (h == 0) 12 else if (h > 12) h - 12 else h
    return "$hour ${if (h < 12) "AM" else "PM"}".uppercase(Locale.ROOT)
}

private fun nextNudgeLabel(minutes: Int): String {
    val now = java.time.LocalDateTime.now()
    val next = Dates.nextOccurrenceOfTime(now, minutes)
    val today = now.toLocalDate()
    return when (next.toLocalDate()) {
        today -> "today"
        today.plusDays(1) -> "tomorrow"
        else -> "on ${Dates.formatDayMonth(next.toLocalDate())}"
    }
}

/** Inline explanation shown when notifications are blocked for the app, with a way to fix it. */
@Composable
fun NotificationsOffNotice(text: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Ledger.AccentSoft)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Dot(Ledger.Accent, 5.dp)
            Spacer(Modifier.width(7.dp))
            Text(
                "NOTIFICATIONS ARE OFF",
                style = Type.micro.copy(color = Ledger.Accent),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = text,
            style = Type.bodyRegular.copy(fontSize = 12.5.sp, lineHeight = 18.sp, color = Ledger.Ink),
        )
        Spacer(Modifier.height(8.dp))
        QuietLink(
            text = "Open settings",
            fontSize = 14,
            onClick = { openNotificationSettings(context) },
        )
    }
}

private fun openNotificationSettings(context: android.content.Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
    }
    runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

@Composable
private fun TimeStepper(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            label.uppercase(Locale.ROOT),
            style = Type.micro.copy(letterSpacing = 1.1.sp),
            modifier = Modifier.padding(bottom = 4.dp),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            StepKey("−", onMinus, touchSize = 38.dp, circleSize = 30.dp)
            Text(
                value,
                style = Type.statValue.copy(fontSize = 15.sp, letterSpacing = (-0.1).sp),
                textAlign = TextAlign.Center,
                modifier = Modifier.width(42.dp),
                maxLines = 1,
                softWrap = false,
            )
            StepKey("+", onPlus, touchSize = 38.dp, circleSize = 30.dp)
        }
    }
}


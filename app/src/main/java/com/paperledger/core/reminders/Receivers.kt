package com.paperledger.core.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.paperledger.PaperLedgerApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import android.app.AlarmManager
import android.app.PendingIntent
import android.net.Uri
import android.os.Build
import com.paperledger.core.date.Dates

private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

private fun Context.container() = (applicationContext as PaperLedgerApp).container

/** Fires at 09:00 the day before a renewal and on the due date. */
class AutopayReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val autopayId = intent.getStringExtra(Notifications.EXTRA_AUTOPAY_ID) ?: run { pending.finish(); return }
        val slot = intent.getStringExtra(ReminderScheduler.EXTRA_SLOT) ?: ReminderScheduler.SLOT_BEFORE
        val appContext = context.applicationContext
        receiverScope.launch {
            try {
                val container = appContext.container()
                if (!container.settings.current().autopayRemindersEnabled) return@launch
                val plan = container.repository.snapshot.first().autopays.firstOrNull { it.id == autopayId } ?: return@launch
                if (plan.paused || plan.completedAt != null || !plan.reminderEnabled) return@launch
                Notifications.postAutopayReminder(
                    context = appContext,
                    autopayId = plan.id,
                    name = plan.name,
                    body = "",
                    dueToday = slot == ReminderScheduler.SLOT_DUE,
                    amountText = ReminderScheduler.amountText(plan.amountPaise),
                    oneTime = plan.isOneTime,
                )
            } finally {
                pending.finish()
            }
        }
    }
}

/** Fires at the user's chosen time each day, posts the nudge and schedules tomorrow's. */
class DailyNudgeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val appContext = context.applicationContext
        receiverScope.launch {
            try {
                val container = appContext.container()
                if (!container.settings.current().dailyReminderEnabled) return@launch
                Notifications.postDailyNudge(appContext)
            } finally {
                // Rebuild alarms so the next day's nudge is queued (idempotent, no duplicates).
                try {
                    appContext.container().reminders.scheduleAll()
                } catch (_: Exception) {
                }
                pending.finish()
            }
        }
    }
}

/** Handles the notification actions: Mark paid, Skip, and the daily nudge's Remind tomorrow. */
class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Notifications.ACTION_MARK_PAID &&
            action != Notifications.ACTION_SKIP_AUTOPAY &&
            action != Notifications.ACTION_SNOOZE_DAILY
        ) return
        val pending = goAsync()
        val appContext = context.applicationContext
        receiverScope.launch {
            try {
                when (action) {
                    Notifications.ACTION_SNOOZE_DAILY -> scheduleDailySnooze(appContext)
                    else -> {
                        val autopayId = intent.getStringExtra(Notifications.EXTRA_AUTOPAY_ID) ?: return@launch
                        val container = appContext.container()
                        val plan = container.repository.snapshot.first().autopays.firstOrNull { it.id == autopayId } ?: return@launch
                        if (action == Notifications.ACTION_MARK_PAID) {
                            container.repository.markPaid(
                                autopayId = plan.id,
                                categoryId = plan.categoryId,
                                note = "",
                                payTimestamp = System.currentTimeMillis(),
                            )
                        } else {
                            container.repository.skipAutopay(plan.id, Dates.today())
                        }
                        Notifications.cancelAutopay(appContext, autopayId)
                        container.reminders.scheduleAll()
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }
}

/**
 * "Remind tomorrow" on the daily nudge: fires [DailyNudgeReceiver] once, 24 hours from now. The
 * snooze uses its own alarm slot that the regular rebuild never cancels, so it survives edits
 * to the reminder time and simply fades out after it fires.
 */
private fun scheduleDailySnooze(context: Context) {
    val am = context.getSystemService(AlarmManager::class.java) ?: return
    val triggerAt = System.currentTimeMillis() + 24L * 60L * 60L * 1000L
    val uri = Uri.parse("paperledger://daily/snooze")
    val pi = PendingIntent.getBroadcast(
        context,
        9002,
        Intent(context, DailyNudgeReceiver::class.java).setData(uri),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    try {
        val exactAllowed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) am.canScheduleExactAlarms() else true
        if (exactAllowed) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
    } catch (_: SecurityException) {
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
    }
}

/** Rebuilds alarms after reboot, time/timezone changes, app update or exact-alarm permission grant. */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val appContext = context.applicationContext
        receiverScope.launch {
            try {
                appContext.container().reminders.scheduleAll()
            } catch (_: Exception) {
            } finally {
                pending.finish()
            }
        }
    }
}

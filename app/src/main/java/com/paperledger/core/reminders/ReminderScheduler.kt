package com.paperledger.core.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.paperledger.core.data.LedgerRepository
import com.paperledger.core.date.Dates
import com.paperledger.core.money.Money
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Schedules autopay reminders (day before + due date, 09:00 local) and the daily nudge.
 * AlarmManager is used because the times are fixed; WorkManager alone is too inexact.
 * Alarms are rebuilt from the database whenever anything changes, so there are no duplicates.
 */
class ReminderScheduler(context: Context, private val appContext: Context = context.applicationContext) {

    private val alarmManager: AlarmManager? = appContext.getSystemService(AlarmManager::class.java)
    private val prefs = appContext.getSharedPreferences("reminder_alarms", Context.MODE_PRIVATE)

    // One scheduler per process: serialise rebuilds so a receiver, a save and the undo of a
    // save can never cancel each other's alarms mid-flight.
    private val mutex = Mutex()

    private val repository: LedgerRepository
        get() = (appContext as com.paperledger.PaperLedgerApp).container.repository
    private val settingsRepository
        get() = (appContext as com.paperledger.PaperLedgerApp).container.settings

    /**
     * Cancels every alarm this app scheduled and schedules them fresh from current data.
     * Runs on the IO dispatcher: it touches DataStore, the snapshot and AlarmManager, and
     * callers (save, mark paid, undo, toggles) must never wait on it from the main thread.
     */
    suspend fun scheduleAll(now: LocalDateTime = LocalDateTime.now()) = withContext(Dispatchers.IO + NonCancellable) {
        // NonCancellable: once the old alarms are cancelled the new set must be written, even
        // if the calling ViewModel goes away mid-reschedule.
        mutex.withLock {
        val tracked = mutableSetOf<String>()
        cancelTracked()

        val settings = settingsRepository.current()
        val zone = ZoneId.systemDefault()

        if (settings.dailyReminderEnabled) {
            val next = Dates.nextOccurrenceOfTime(now, settings.dailyReminderMinutes)
            val millis = next.atZone(zone).toInstant().toEpochMilli()
            val pi = pendingIntent(
                requestCode = 9001,
                data = "paperledger://daily",
                intent = Intent(appContext, DailyNudgeReceiver::class.java).setData(Uri.parse("paperledger://daily")),
            )
            setAlarm(millis, pi)
            tracked.add("daily")
        }

        if (settings.autopayRemindersEnabled) {
            val snapshot = repository.snapshot.first()
            val nowMillis = now.atZone(zone).toInstant().toEpochMilli()
            for (plan in snapshot.autopays) {
                if (plan.paused || plan.completedAt != null || !plan.reminderEnabled) continue
                val due = LocalDate.ofEpochDay(plan.nextDueEpochDay)
                for (slot in listOf(SLOT_BEFORE, SLOT_DUE)) {
                    val date = if (slot == SLOT_BEFORE) due.minusDays(1) else due
                    val trigger = date.atTime(LocalTime.of(9, 0)).atZone(zone).toInstant().toEpochMilli()
                    if (trigger <= nowMillis) continue
                    val key = "autopay/${plan.id}/$slot"
                    val uri = Uri.parse("paperledger://$key")
                    val intent = Intent(appContext, AutopayReminderReceiver::class.java).apply {
                        data = uri
                        putExtra(Notifications.EXTRA_AUTOPAY_ID, plan.id)
                        putExtra(EXTRA_SLOT, slot)
                    }
                    setAlarm(trigger, pendingIntent(key.hashCode(), "paperledger://$key", intent))
                    tracked.add(key)
                }
            }
        }
        // One commit for the whole reschedule.
        prefs.edit().putStringSet(KEY_SET, tracked).apply()
        }
    }

    private fun cancelTracked() {
        val keys = prefs.getStringSet(KEY_SET, emptySet()).orEmpty().toList()
        for (key in keys) {
            val pi = when {
                key == "daily" -> pendingIntent(
                    9001,
                    "paperledger://daily",
                    Intent(appContext, DailyNudgeReceiver::class.java).setData(Uri.parse("paperledger://daily")),
                )
                key.startsWith("autopay/") -> {
                    val parts = key.split("/")
                    val id = parts.getOrNull(1).orEmpty()
                    val slot = parts.getOrNull(2).orEmpty()
                    pendingIntent(
                        key.hashCode(),
                        "paperledger://$key",
                        Intent(appContext, AutopayReminderReceiver::class.java).apply {
                            data = Uri.parse("paperledger://$key")
                            putExtra(Notifications.EXTRA_AUTOPAY_ID, id)
                            putExtra(EXTRA_SLOT, slot)
                        },
                    )
                }
                else -> null
            }
            if (pi != null) alarmManager?.cancel(pi)
        }
    }

    private fun pendingIntent(requestCode: Int, data: String, intent: Intent): PendingIntent =
        PendingIntent.getBroadcast(
            appContext,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun setAlarm(triggerAtMillis: Long, pi: PendingIntent) {
        val am = alarmManager ?: return
        val exactAllowed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) am.canScheduleExactAlarms() else true
        try {
            if (exactAllowed) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            }
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        }
    }

    companion object {
        const val EXTRA_SLOT = "slot"
        const val SLOT_BEFORE = "before"
        const val SLOT_DUE = "due"
        private const val KEY_SET = "scheduled_keys"

        fun amountText(paise: Long): String = Money.formatRupees(paise)
    }
}

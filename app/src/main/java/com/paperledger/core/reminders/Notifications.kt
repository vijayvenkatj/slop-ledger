package com.paperledger.core.reminders

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.paperledger.MainActivity
import com.paperledger.R

/**
 * Quiet, lock-screen friendly notifications. Three channels, no marketing, no emoji.
 */
object Notifications {

    const val CHANNEL_AUTOPAY = "autopay_reminders"
    const val CHANNEL_DAILY = "daily_nudge"
    const val CHANNEL_CONFIRM = "payment_confirmation"

    const val ID_DAILY = 1002
    const val ID_CONFIRM = 1003

    const val EXTRA_OPEN = "com.paperledger.extra.OPEN"
    const val EXTRA_AUTOPAY_ID = "com.paperledger.extra.AUTOPAY_ID"
    const val OPEN_ADD = "add"
    const val OPEN_AUTOPAY = "autopay"
    const val OPEN_MONTH = "month"

    const val ACTION_MARK_PAID = "com.paperledger.action.MARK_PAID"
    const val ACTION_SKIP_AUTOPAY = "com.paperledger.action.SKIP_AUTOPAY"
    const val ACTION_SNOOZE_DAILY = "com.paperledger.action.SNOOZE_DAILY"

    fun autopayNotificationId(autopayId: String): Int = 2000 + (autopayId.hashCode() and 0x0FFFFFFF) % 100000

    fun ensureChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val autopay = NotificationChannel(
            CHANNEL_AUTOPAY,
            "Autopay reminders",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "The day before each renewal, and on the day itself, at 9:00 AM."
        }
        val daily = NotificationChannel(
            CHANNEL_DAILY,
            "Daily log reminder",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "A gentle nudge at the time you choose."
        }
        val confirm = NotificationChannel(
            CHANNEL_CONFIRM,
            "Payment confirmations",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "A quiet note after a payment is saved."
            setSound(null, null)
            enableVibration(false)
        }
        nm.createNotificationChannels(listOf(autopay, daily, confirm))
    }

    /** True when notifications are allowed for the app (system toggle + runtime permission). */
    fun areEnabled(context: Context): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled()

    private fun canPost(context: Context): Boolean = areEnabled(context)

    private fun openIntent(context: Context, open: String? = null, autopayId: String? = null): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (open != null) putExtra(EXTRA_OPEN, open)
            if (autopayId != null) putExtra(EXTRA_AUTOPAY_ID, autopayId)
        }
        return PendingIntent.getActivity(
            context,
            (open.hashCode() * 31 + (autopayId?.hashCode() ?: 0)),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun cancelAutopay(context: Context, autopayId: String) {
        NotificationManagerCompat.from(context).cancel(autopayNotificationId(autopayId))
    }

    fun cancelConfirmation(context: Context) {
        NotificationManagerCompat.from(context).cancel(ID_CONFIRM)
    }

    /**
     * "Netflix renews tomorrow" / "Netflix renews today" with Skip + Mark paid + Open Autopay.
     * One-time plans say "is due" instead of "renews".
     */
    fun postAutopayReminder(
        context: Context,
        autopayId: String,
        name: String,
        body: String,
        dueToday: Boolean,
        amountText: String,
        oneTime: Boolean = false,
    ) {
        if (!canPost(context)) return
        val title = when {
            oneTime && dueToday -> "$name is due today"
            oneTime -> "$name is due tomorrow"
            dueToday -> "$name renews today"
            else -> "$name renews tomorrow"
        }
        val text = "$amountText · Tap to mark it paid, or open Autopay."

        val markPaidIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = ACTION_MARK_PAID
            putExtra(EXTRA_AUTOPAY_ID, autopayId)
        }
        val markPaid = PendingIntent.getBroadcast(
            context,
            autopayId.hashCode(),
            markPaidIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val skipIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = ACTION_SKIP_AUTOPAY
            putExtra(EXTRA_AUTOPAY_ID, autopayId)
        }
        val skip = PendingIntent.getBroadcast(
            context,
            autopayId.hashCode() * 7 + 3,
            skipIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val openAutopay = openIntent(context, OPEN_AUTOPAY, autopayId)

        val notification = NotificationCompat.Builder(context, CHANNEL_AUTOPAY)
            .setSmallIcon(R.drawable.ic_stat_ledger)
            .setColor(0xFF1C1D1A.toInt())
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openAutopay)
            .setAutoCancel(true)
            .addAction(0, "Skip", skip)
            .addAction(0, "Mark paid", markPaid)
            .addAction(0, "Open Autopay", openAutopay)
            .build()
        NotificationManagerCompat.from(context).notify(autopayNotificationId(autopayId), notification)
    }

    /** "Any spends today? / Takes two taps. Just the amount and where." Tapping opens Add payment. */
    fun postDailyNudge(context: Context) {
        if (!canPost(context)) return
        val snoozeIntent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = ACTION_SNOOZE_DAILY
        }
        val snooze = PendingIntent.getBroadcast(
            context,
            9003,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_DAILY)
            .setSmallIcon(R.drawable.ic_stat_ledger)
            .setColor(0xFF1C1D1A.toInt())
            .setContentTitle("Any spends today?")
            .setContentText("Takes two taps. Just the amount and where.")
            .setStyle(NotificationCompat.BigTextStyle().bigText("Takes two taps. Just the amount and where."))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openIntent(context, OPEN_ADD))
            .setAutoCancel(true)
            .addAction(0, "Remind tomorrow", snooze)
            .build()
        NotificationManagerCompat.from(context).notify(ID_DAILY, notification)
    }

    /** "₹320 at Swiggy, under Food / Saved. Today's total is now ₹1,799." */
    fun postPaymentConfirmation(context: Context, title: String, body: String) {
        if (!canPost(context)) return
        val notification = NotificationCompat.Builder(context, CHANNEL_CONFIRM)
            .setSmallIcon(R.drawable.ic_stat_ledger)
            .setColor(0xFF1C1D1A.toInt())
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent(context))
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(ID_CONFIRM, notification)
    }
}

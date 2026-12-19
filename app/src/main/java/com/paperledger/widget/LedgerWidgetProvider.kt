package com.paperledger.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import com.paperledger.MainActivity
import com.paperledger.R
import com.paperledger.core.data.LedgerSettings
import com.paperledger.core.data.SettingsRepository
import com.paperledger.core.data.db.LedgerDatabase
import com.paperledger.core.data.toModel
import com.paperledger.core.date.Dates
import com.paperledger.core.domain.WidgetFigures
import com.paperledger.core.domain.WidgetMath
import com.paperledger.core.money.Money
import com.paperledger.core.reminders.Notifications
import kotlinx.coroutines.runBlocking
import java.time.LocalDate
import java.util.Locale

/**
 * Shared plumbing for Paper Ledger's home-screen widgets (the 4×2 "Today" card and the compact
 * 2×2 square). Both render the same [WidgetFigures] from the pure [WidgetMath]:
 *
 * - RemoteViews only, no extra dependencies; the numbers use the system serif with tabular
 *   figures, the closest match to Newsreader a launcher widget can use.
 * - While the app is alive, MainViewModel pushes freshly computed figures into an in-process
 *   cache before asking the provider to redraw, so logging a payment never makes the widget
 *   reopen the database. Only when the system wakes a provider cold (first placement, periodic
 *   30-minute tick, after a force-stop) does it read Room once on a background thread.
 */
abstract class LedgerWidgetBase : AppWidgetProvider() {

    /** On Android 12+ the launcher may apply this class's rounded-corner treatment. */
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        val appContext = context.applicationContext
        Thread {
            runCatching {
                val today = Dates.today()
                val figures = loadFigures(appContext, today)
                val views = bind(appContext, figures, today)
                appWidgetIds.forEach { id -> appWidgetManager.updateAppWidget(id, views) }
            }
            pending.finish()
        }.start()
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(context, javaClass))
            if (ids.isNotEmpty()) onUpdate(context, manager, ids)
        }
    }

    /** Builds the RemoteViews for this widget's layout. Runs on a background thread. */
    protected abstract fun bind(context: Context, figures: WidgetFigures, today: LocalDate): RemoteViews

    companion object {
        const val ACTION_REFRESH = "com.paperledger.widget.REFRESH"

        /** How long pushed figures are trusted before a provider re-reads the database. */
        private const val CACHE_TTL_MS = 10_000L

        @Volatile private var cachedFigures: WidgetFigures? = null
        @Volatile private var cachedToday: LocalDate? = null
        @Volatile private var cachedAt: Long = 0L

        /** The widgets this app hosts, in placement-picker order. */
        internal fun providerClasses(): List<Class<out LedgerWidgetBase>> =
            listOf(LedgerWidgetProvider::class.java, LedgerCompactWidgetProvider::class.java)

        /**
         * Called by the app whenever the ledger or the budget changes. Cheap no-op when no
         * widget of any size is placed; otherwise caches [figures] and asks each placed
         * provider to redraw.
         */
        fun updateAll(context: Context, figures: WidgetFigures, today: LocalDate) {
            val manager = AppWidgetManager.getInstance(context) ?: return
            val placed = providerClasses().filter {
                manager.getAppWidgetIds(ComponentName(context, it)).isNotEmpty()
            }
            if (placed.isEmpty()) return
            cachedFigures = figures
            cachedToday = today
            cachedAt = SystemClock.elapsedRealtime()
            for (cls in placed) {
                context.sendBroadcast(Intent(context, cls).setAction(ACTION_REFRESH))
            }
        }

        private fun freshCachedFigures(today: LocalDate): WidgetFigures? {
            val at = cachedAt
            if (at == 0L) return null
            val age = SystemClock.elapsedRealtime() - at
            return if (age in 0..CACHE_TTL_MS && cachedToday == today) cachedFigures else null
        }

        private fun loadFigures(context: Context, today: LocalDate): WidgetFigures {
            freshCachedFigures(today)?.let { return it }
            // Cold path: read the ledger and settings once, off the main thread.
            return runCatching {
                runBlocking {
                    val prefs = runCatching { SettingsRepository(context).current() }.getOrDefault(LedgerSettings())
                    val db = LedgerDatabase.build(context)
                    try {
                        WidgetMath.figures(
                            transactions = db.transactionDao().getAllActive().map { it.toModel() },
                            today = today,
                            monthlyBudgetPaise = prefs.monthlyBudgetPaise,
                        )
                    } finally {
                        db.close()
                    }
                }
            }.getOrNull() ?: WidgetFigures(0L, 0L, 0L, 0L)
        }

        internal fun openPendingIntent(context: Context, open: String?, requestCode: Int): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                if (open != null) putExtra(Notifications.EXTRA_OPEN, open)
            }
            return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}

/**
 * The 4×2 "Today" card: wordmark, month spend, one quiet line with today's figure and the
 * budget remainder, and a "+ Add" pill that opens the Add payment sheet directly.
 */
class LedgerWidgetProvider : LedgerWidgetBase() {

    override fun bind(context: Context, figures: WidgetFigures, today: LocalDate): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_ledger)
        views.setTextViewText(
            R.id.widget_caption,
            "Spent in ${Dates.monthName(today.monthValue)}".uppercase(Locale.ROOT),
        )
        views.setTextViewText(R.id.widget_spent, Money.formatRupees(figures.monthSpentPaise))

        // One quiet sub line: today's figure, plus what remains of the budget when one is set.
        // On a day with both money out and money in, the two figures take the line and the
        // budget rests until the next day.
        var subColor = SUB_COLOR
        val bothToday = figures.todayIncomePaise > 0 && figures.todaySpentPaise > 0
        val todayText = when {
            bothToday -> "Today ${Money.formatRupees(figures.todaySpentPaise)} out · ${Money.formatRupees(figures.todayIncomePaise)} in"
            figures.todayIncomePaise > 0 -> "Today ${Money.formatRupees(figures.todayIncomePaise)} in"
            else -> "Today ${Money.formatRupees(figures.todaySpentPaise)}"
        }
        val sub = if (figures.hasBudget && !bothToday) {
            val left = figures.budgetLeftPaise
            if (left >= 0L) {
                "$todayText · ${Money.formatRupees(left)} budget left"
            } else {
                subColor = OVER_COLOR
                "$todayText · ${Money.formatRupees(-left)} over budget"
            }
        } else todayText
        views.setTextViewText(R.id.widget_today, sub)
        views.setTextColor(R.id.widget_today, subColor)
        views.setViewVisibility(R.id.widget_today, View.VISIBLE)

        views.setOnClickPendingIntent(
            R.id.widget_root,
            openPendingIntent(context, open = null, requestCode = 5101),
        )
        views.setOnClickPendingIntent(
            R.id.widget_add,
            openPendingIntent(context, open = Notifications.OPEN_ADD, requestCode = 5102),
        )
        return views
    }

    private companion object {
        val SUB_COLOR = Color.parseColor("#6B6A61")
        val OVER_COLOR = Color.parseColor("#A84C2E")
    }
}

/**
 * The compact 2×2 square: month name, spend, today's figure and the same one-tap "+ Add" pill.
 * No budget line here on purpose — the square stays calm; the 4×2 card carries the budget.
 */
class LedgerCompactWidgetProvider : LedgerWidgetBase() {

    override fun bind(context: Context, figures: WidgetFigures, today: LocalDate): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_ledger_compact)
        views.setTextViewText(
            R.id.widget_caption,
            Dates.monthName(today.monthValue).uppercase(Locale.ROOT),
        )
        views.setTextViewText(R.id.widget_spent, Money.formatRupees(figures.monthSpentPaise))
        val sub = when {
            figures.todaySpentPaise > 0 -> "Today ${Money.formatRupees(figures.todaySpentPaise)}"
            figures.todayIncomePaise > 0 -> "Today ${Money.formatRupees(figures.todayIncomePaise)} in"
            else -> "No spend today"
        }
        views.setTextViewText(R.id.widget_today, sub)
        views.setOnClickPendingIntent(
            R.id.widget_root,
            openPendingIntent(context, open = null, requestCode = 5201),
        )
        views.setOnClickPendingIntent(
            R.id.widget_add,
            openPendingIntent(context, open = Notifications.OPEN_ADD, requestCode = 5202),
        )
        return views
    }
}

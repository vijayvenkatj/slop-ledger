package com.paperledger.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Build
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import com.paperledger.MainActivity
import com.paperledger.R
import com.paperledger.core.data.LedgerSettings
import com.paperledger.core.data.SettingsRepository
import com.paperledger.PaperLedgerApp
import com.paperledger.core.date.Dates
import com.paperledger.core.domain.WidgetFigures
import com.paperledger.core.domain.WidgetMath
import com.paperledger.core.money.Money
import com.paperledger.core.reminders.Notifications
import kotlinx.coroutines.runBlocking
import java.time.LocalDate
import java.util.Locale

abstract class LedgerWidgetBase : AppWidgetProvider() {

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

    protected abstract fun bind(context: Context, figures: WidgetFigures, today: LocalDate): RemoteViews

    companion object {
        const val ACTION_REFRESH = "com.paperledger.widget.REFRESH"

        private const val CACHE_TTL_MS = 10_000L

        @Volatile private var cachedFigures: WidgetFigures? = null
        @Volatile private var cachedToday: LocalDate? = null
        @Volatile private var cachedAt: Long = 0L

        internal fun providerClasses(): List<Class<out LedgerWidgetBase>> =
            listOf(LedgerWidgetProvider::class.java, LedgerCompactWidgetProvider::class.java)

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
            return runCatching {
                runBlocking {
                    val prefs = runCatching { SettingsRepository(context).current() }.getOrDefault(LedgerSettings())
                    WidgetMath.figures(
                        transactions = (context.applicationContext as PaperLedgerApp).container.repository.activeTransactions(),
                        today = today,
                        monthlyBudgetPaise = prefs.monthlyBudgetPaise,
                    )
                }
            }.getOrNull() ?: WidgetFigures(0L, 0L, 0L, 0L)
        }

        internal fun bindBudgetBar(views: RemoteViews, figures: WidgetFigures) {
            if (!figures.hasBudget) {
                views.setViewVisibility(R.id.widget_budget_bar, View.GONE)
                return
            }
            val over = figures.budgetLeftPaise < 0L
            val progress = (figures.monthSpentPaise * 1000L / figures.monthlyBudgetPaise).coerceIn(0L, 1000L).toInt()
            views.setViewVisibility(R.id.widget_budget_bar, View.VISIBLE)
            views.setProgressBar(R.id.widget_budget_bar, 1000, progress, false)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                views.setColorStateList(
                    R.id.widget_budget_bar,
                    "setProgressTintList",
                    ColorStateList.valueOf(if (over) BAR_OVER else BAR_FILL),
                )
            }
        }

        private val BAR_FILL = Color.parseColor("#0C0C0D")
        private val BAR_OVER = Color.parseColor("#B14E2C")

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

class LedgerWidgetProvider : LedgerWidgetBase() {

    override fun bind(context: Context, figures: WidgetFigures, today: LocalDate): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_ledger)
        views.setTextViewText(
            R.id.widget_caption,
            Dates.monthShort(today.monthValue).uppercase(Locale.ROOT),
        )
        views.setTextViewText(R.id.widget_spent, Money.formatRupees(figures.monthSpentPaise))

        var subColor = SUB_COLOR
        val bothToday = figures.todayIncomePaise > 0 && figures.todaySpentPaise > 0
        val todayText = when {
            bothToday -> "Today · ${Money.formatRupees(figures.todaySpentPaise)} out · ${Money.formatRupees(figures.todayIncomePaise)} in"
            figures.todayIncomePaise > 0 -> "Today · ${Money.formatRupees(figures.todayIncomePaise)} in"
            else -> "Today · ${Money.formatRupees(figures.todaySpentPaise)}"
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
        bindBudgetBar(views, figures)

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
        val SUB_COLOR = Color.parseColor("#6A645C")
        val OVER_COLOR = Color.parseColor("#963D20")
    }
}

class LedgerCompactWidgetProvider : LedgerWidgetBase() {

    override fun bind(context: Context, figures: WidgetFigures, today: LocalDate): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_ledger_compact)
        views.setTextViewText(
            R.id.widget_caption,
            Dates.monthShort(today.monthValue).uppercase(Locale.ROOT),
        )
        views.setTextViewText(R.id.widget_spent, Money.formatRupees(figures.monthSpentPaise))
        val left = figures.budgetLeftPaise
        val sub = when {
            figures.hasBudget && left >= 0L -> "${Money.formatRupees(left)} left"
            figures.hasBudget -> "${Money.formatRupees(-left)} over"
            figures.todaySpentPaise > 0 -> "Today · ${Money.formatRupees(figures.todaySpentPaise)}"
            figures.todayIncomePaise > 0 -> "Today · ${Money.formatRupees(figures.todayIncomePaise)} in"
            else -> "No spending today"
        }
        views.setTextViewText(R.id.widget_today, sub)
        views.setTextColor(R.id.widget_today, if (figures.hasBudget && left < 0L) OVER_TEXT else SUB_TEXT)
        bindBudgetBar(views, figures)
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

    private companion object {
        val SUB_TEXT = Color.parseColor("#6A645C")
        val OVER_TEXT = Color.parseColor("#963D20")
    }
}

class LedgerQuickAddWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val views = RemoteViews(context.packageName, R.layout.widget_quick_add)
        views.setOnClickPendingIntent(
            R.id.widget_root,
            LedgerWidgetBase.openPendingIntent(context, open = Notifications.OPEN_ADD, requestCode = 5301),
        )
        appWidgetManager.updateAppWidget(appWidgetIds, views)
    }
}

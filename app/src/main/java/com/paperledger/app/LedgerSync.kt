package com.paperledger.app

import android.content.Context
import com.paperledger.core.data.SettingsRepository
import com.paperledger.core.domain.WidgetMath
import com.paperledger.core.haptics.HapticsController
import com.paperledger.core.reminders.ReminderScheduler
import com.paperledger.widget.LedgerWidgetBase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class LedgerSync(
    private val context: Context,
    private val store: LedgerStore,
    private val settings: SettingsRepository,
    private val reminders: ReminderScheduler,
    private val backups: BackupWriter,
    private val haptics: HapticsController,
    private val clock: TodayClock,
    private val scope: CoroutineScope,
) {
    fun start() {
        scope.launch {
            runCatching { settings.settings.first().hapticsEnabled }.getOrNull()?.let { haptics.userEnabled = it }
        }
        scope.launch { runCatching { reminders.scheduleAll() } }
        scope.launch {
            combine(store.snapshot.filterNotNull(), store.settings, clock.today) { snap, prefs, today ->
                WidgetMath.figures(snap.transactions, today, prefs.monthlyBudgetPaise, clock.zone) to today
            }
                .flowOn(Dispatchers.Default)
                .distinctUntilChanged()
                .collect { (figures, today) -> LedgerWidgetBase.updateAll(context, figures, today) }
        }
        scope.launch {
            store.snapshot.filterNotNull().collectLatest { snap ->
                val folder = store.settings.map { it.backupFolderUri }.first() ?: return@collectLatest
                delay(BACKUP_SETTLE_MS)
                backups.write(folder, snap)
            }
        }
    }

    private companion object {
        const val BACKUP_SETTLE_MS = 900L
    }
}

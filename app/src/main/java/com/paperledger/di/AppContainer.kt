package com.paperledger.di

import android.content.Context
import com.paperledger.core.data.LedgerRepository
import com.paperledger.core.data.SettingsRepository
import com.paperledger.core.data.db.LedgerDatabase
import com.paperledger.core.haptics.HapticsController
import com.paperledger.core.reminders.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Manual dependency wiring for the MVP (no Hilt). One container per process,
 * owned by PaperLedgerApp, reachable from receivers through the application context.
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val database: LedgerDatabase by lazy { LedgerDatabase.build(appContext) }
    val repository: LedgerRepository by lazy { LedgerRepository(database) }
    val settings: SettingsRepository by lazy { SettingsRepository(appContext) }
    val haptics: HapticsController = HapticsController()
    val reminders: ReminderScheduler by lazy { ReminderScheduler(appContext) }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    init {
        // Only the one-time seed runs at process start; reminders are re-asserted by the
        // ViewModel on its IO dispatcher so cold start isn't competing with AlarmManager work.
        appScope.launch { repository.ensureSeeded() }
    }
}

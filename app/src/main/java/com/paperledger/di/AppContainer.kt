package com.paperledger.di

import android.content.Context
import com.paperledger.app.BackupWriter
import com.paperledger.app.LedgerActions
import com.paperledger.app.LedgerStore
import com.paperledger.app.LedgerSync
import com.paperledger.app.TodayClock
import com.paperledger.core.data.LedgerRepository
import com.paperledger.core.data.SettingsRepository
import com.paperledger.core.data.db.LedgerDatabase
import com.paperledger.core.design.SnackbarController
import com.paperledger.core.haptics.HapticsController
import com.paperledger.core.reminders.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val database: LedgerDatabase by lazy { LedgerDatabase.build(appContext) }
    val repository: LedgerRepository by lazy { LedgerRepository(database) }
    val settings: SettingsRepository by lazy { SettingsRepository(appContext) }
    val reminders: ReminderScheduler by lazy { ReminderScheduler(appContext) }
    val haptics = HapticsController()
    val snackbar = SnackbarController()
    val clock = TodayClock(scope)
    val store: LedgerStore by lazy { LedgerStore(repository, settings, scope) }
    val backups: BackupWriter by lazy { BackupWriter(appContext, settings) }
    val actions: LedgerActions by lazy {
        LedgerActions(appContext, repository, settings, store, reminders, backups, haptics, snackbar, clock, scope)
    }
    private val sync: LedgerSync by lazy { LedgerSync(appContext, store, settings, reminders, backups, haptics, clock, scope) }

    fun start() {
        scope.launch { repository.ensureSeeded() }
        sync.start()
    }
}

package com.paperledger

import android.app.Application
import com.paperledger.core.reminders.Notifications
import com.paperledger.di.AppContainer

class PaperLedgerApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.start()
        Notifications.ensureChannels(this)
    }
}

package com.autoledgermy.app

import android.app.Application
import com.autoledgermy.app.data.AppSettings
import com.autoledgermy.app.data.LedgerDatabase
import com.autoledgermy.app.service.NotificationHelper
import com.autoledgermy.app.worker.ReportScheduler

class AutoLedgerApp : Application() {
    lateinit var database: LedgerDatabase
        private set
    lateinit var settings: AppSettings
        private set

    override fun onCreate() {
        super.onCreate()
        database = LedgerDatabase(this)
        settings = AppSettings(this)
        NotificationHelper.ensureChannels(this)
        ReportScheduler.schedule(this)
    }
}

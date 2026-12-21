package com.moneyding.app

import android.app.Application
import com.moneyding.app.data.AppSettings
import com.moneyding.app.data.LedgerDatabase
import com.moneyding.app.service.NotificationHelper
import com.moneyding.app.worker.ReportScheduler

class MoneyDingApp : Application() {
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

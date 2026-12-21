package com.autoledgermy.app.service

import android.app.Notification
import android.content.ComponentName
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.autoledgermy.app.AutoLedgerApp
import com.autoledgermy.app.data.MonitoredSources
import com.autoledgermy.app.data.Transaction
import com.autoledgermy.app.parser.BankNotificationParser
import com.autoledgermy.app.parser.ParseResult

class BankNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        val app = applicationContext as? AutoLedgerApp ?: return
        app.database.logNotification(
            applicationContext.packageName,
            "Listener",
            "NotificationListenerService connected",
            "Online"
        )
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        runCatching {
            requestRebind(ComponentName(this, BankNotificationListenerService::class.java))
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        val pkg = sbn.packageName ?: return
        if (pkg == applicationContext.packageName) return

        // 跳过 Android 通知组的汇总壳通知，避免一条消费记两次
        val flags = sbn.notification.flags
        if ((flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val app = applicationContext as? AutoLedgerApp ?: return
        val enabledPackages = app.settings.enabledPackageNames()
        if (!enabledPackages.contains(pkg)) return

        val extras = sbn.notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val regularText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val body = if (bigText.length >= regularText.length) bigText else regularText
        if (title.isEmpty() && body.isEmpty()) return

        val sourceName = MonitoredSources.sourceNameForPackage(pkg)
        val userRules = app.database.getMerchantRules()

        when (val res = BankNotificationParser.parse(pkg, sourceName, title, body, userRules)) {
            is ParseResult.Ignored -> {
                app.database.logNotification(pkg, title, body, "已忽略：${res.reason}")
            }
            is ParseResult.Success -> {
                val parsed = res.tx
                val now = System.currentTimeMillis()
                if (app.database.isRecentDuplicate(parsed.dedupKey, now)) {
                    app.database.logNotification(pkg, title, body, "已去重（3分钟内重复通知）")
                    return
                }

                val tx = Transaction(
                    timestamp = now,
                    amountCents = parsed.amountCents,
                    type = parsed.type,
                    merchant = parsed.merchant,
                    categoryId = parsed.categoryId,
                    sourceApp = sourceName,
                    rawText = "$title | $body"
                )
                val insertedId = app.database.insertTransaction(tx, parsed.dedupKey)
                app.database.logNotification(
                    pkg,
                    title,
                    body,
                    "已入账：${tx.category.name} ${com.autoledgermy.app.data.formatRM(tx.amountCents)}"
                )

                if (app.settings.notifyOnAutoCapture) {
                    NotificationHelper.showCaptureNotification(
                        applicationContext,
                        tx.copy(id = insertedId)
                    )
                }
                if (tx.type == com.autoledgermy.app.data.TransactionType.EXPENSE) {
                    BudgetAlertChecker.checkAfterExpense(applicationContext, app.database, tx.categoryId)
                }
                com.autoledgermy.app.widget.LedgerWidgetProvider.refreshAll(applicationContext)
            }
        }
    }
}

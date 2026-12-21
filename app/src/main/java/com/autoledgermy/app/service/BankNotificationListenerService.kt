package com.autoledgermy.app.service

import android.app.Notification
import android.content.ComponentName
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.autoledgermy.app.AutoLedgerApp
import com.autoledgermy.app.data.MonitoredSources
import com.autoledgermy.app.data.Transaction
import com.autoledgermy.app.data.TransactionType
import com.autoledgermy.app.data.formatRM
import com.autoledgermy.app.parser.BankNotificationParser
import com.autoledgermy.app.parser.ParseResult
import com.autoledgermy.app.widget.LedgerWidgetProvider

class BankNotificationListenerService : NotificationListenerService() {

    companion object {
        private const val TAG = "MoneyDingNLS"
        private val allKnownPackages: Set<String> by lazy {
            MonitoredSources.all.flatMap { it.packageNames }.toSet()
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        val app = applicationContext as? AutoLedgerApp ?: return
        Log.d(TAG, "onListenerConnected")
        app.database.logNotification(
            applicationContext.packageName,
            "Listener",
            "NotificationListenerService connected",
            "Online"
        )
        runCatching {
            val active = activeNotifications.orEmpty()
            Log.d(TAG, "Scanning ${active.size} active notifications on connect")
            for (sbn in active) {
                if (sbn != null) {
                    processNotification(sbn, isBackfill = true)
                }
            }
        }.onFailure { e ->
            Log.e(TAG, "Backfill scan failed", e)
            app.database.logNotification(
                applicationContext.packageName,
                "Listener Error",
                e.message ?: e.javaClass.simpleName,
                "Error"
            )
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        Log.w(TAG, "onListenerDisconnected — requesting rebind")
        runCatching {
            requestRebind(ComponentName(this, BankNotificationListenerService::class.java))
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        runCatching {
            processNotification(sbn, isBackfill = false)
        }.onFailure { e ->
            Log.e(TAG, "onNotificationPosted failed for ${sbn.packageName}", e)
            (applicationContext as? AutoLedgerApp)?.database?.logNotification(
                sbn.packageName.orEmpty(),
                "Parse Error",
                e.message ?: e.javaClass.simpleName,
                "Error"
            )
        }
    }

    private fun processNotification(sbn: StatusBarNotification, isBackfill: Boolean) {
        val pkg = sbn.packageName ?: return
        if (pkg == applicationContext.packageName) return
        if (!allKnownPackages.contains(pkg)) return

        val app = applicationContext as? AutoLedgerApp ?: return

        // Skip Android group summary shell notifications
        val flags = sbn.notification.flags
        if ((flags and Notification.FLAG_GROUP_SUMMARY) != 0) {
            Log.d(TAG, "Skip group summary: $pkg")
            return
        }

        val enabledPackages = app.settings.enabledPackageNames()
        if (!enabledPackages.contains(pkg)) {
            Log.d(TAG, "Skip disabled source: $pkg")
            if (!isBackfill) {
                app.database.logNotification(pkg, "Source Disabled", "Enable in Settings -> Sources", "Skipped")
            }
            return
        }

        val extras = sbn.notification.extras ?: run {
            Log.w(TAG, "Null extras for $pkg")
            if (!isBackfill) {
                app.database.logNotification(pkg, "Empty", "No notification extras", "Skipped")
            }
            return
        }

        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim().orEmpty()
        val regularText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val textLines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.joinToString(" ") { it?.toString()?.trim().orEmpty() }
            ?.trim()
            .orEmpty()
        val body = listOf(bigText, regularText, textLines).maxByOrNull { it.length }.orEmpty()
        if (title.isEmpty() && body.isEmpty()) {
            Log.d(TAG, "Skip empty title+body: $pkg")
            return
        }

        val sourceName = MonitoredSources.sourceNameForPackage(pkg)
        val userRules = app.database.getMerchantRules()

        when (val res = BankNotificationParser.parse(pkg, sourceName, title, body, userRules)) {
            is ParseResult.Ignored -> {
                Log.d(TAG, "Ignored ($sourceName): ${res.reason} | $title")
                app.database.logNotification(pkg, title, body, "Ignored: ${res.reason}")
            }
            is ParseResult.Success -> {
                val parsed = res.tx
                val eventTime = sbn.postTime.takeIf { it > 0L } ?: System.currentTimeMillis()
                val now = System.currentTimeMillis()

                if (app.database.existsExactTransaction(eventTime, parsed.amountCents, parsed.merchant) ||
                    app.database.isRecentDuplicate(parsed.dedupKey, eventTime)
                ) {
                    Log.d(TAG, "Duplicate ($sourceName): ${formatRM(parsed.amountCents)} ${parsed.merchant} (backfill=$isBackfill)")
                    if (!isBackfill) {
                        app.database.logNotification(pkg, title, body, "Duplicate (3m window)")
                    }
                    return
                }

                // TNG auto-sweeps incoming fund transfers into GO+ within ~1s; avoid logging a second row
                if (parsed.note == "GO+" && app.database.hasRecentSameAmountTransferOrIncome(eventTime, parsed.amountCents)) {
                    Log.d(TAG, "Skip GO+ auto-sweep duplicate ($sourceName): ${formatRM(parsed.amountCents)}")
                    if (!isBackfill) {
                        app.database.logNotification(pkg, title, body, "Skipped GO+ auto-sweep")
                    }
                    return
                }

                val tx = Transaction(
                    timestamp = eventTime,
                    amountCents = parsed.amountCents,
                    type = parsed.type,
                    merchant = parsed.merchant,
                    categoryId = parsed.categoryId,
                    sourceApp = sourceName,
                    note = parsed.note,
                    rawText = "$title | $body"
                )
                val insertedId = app.database.insertTransaction(tx, parsed.dedupKey)
                val tagLabel = if (isBackfill) "Logged (sync)" else "Logged"
                Log.d(TAG, "$tagLabel ($sourceName): ${tx.type} ${formatRM(tx.amountCents)} ${tx.merchant}")
                app.database.logNotification(
                    pkg,
                    title,
                    body,
                    "$tagLabel: ${tx.type.name} ${formatRM(tx.amountCents)}"
                )

                val isFresh = kotlin.math.abs(now - eventTime) < 300_000L
                if (app.settings.notifyOnAutoCapture && (!isBackfill || isFresh)) {
                    NotificationHelper.showCaptureNotification(
                        applicationContext,
                        tx.copy(id = insertedId)
                    )
                }
                if (tx.type == TransactionType.EXPENSE && isFresh) {
                    BudgetAlertChecker.checkAfterExpense(applicationContext, app.database, tx.categoryId)
                }
                LedgerWidgetProvider.refreshAll(applicationContext)
            }
        }
    }
}

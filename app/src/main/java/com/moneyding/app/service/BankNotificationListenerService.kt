package com.moneyding.app.service

import android.app.Notification
import android.content.ComponentName
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.moneyding.app.MoneyDingApp
import com.moneyding.app.data.Categories
import com.moneyding.app.data.L10n
import com.moneyding.app.data.MonitoredSources
import com.moneyding.app.data.Transaction
import com.moneyding.app.data.TransactionType
import com.moneyding.app.data.formatRM
import com.moneyding.app.parser.BankNotificationParser
import com.moneyding.app.parser.ParseResult
import com.moneyding.app.parser.TransferPairingHelper
import com.moneyding.app.widget.LedgerWidgetProvider

class BankNotificationListenerService : NotificationListenerService() {

    companion object {
        private const val TAG = "MoneyDingNLS"
        @Volatile
        var isBound: Boolean = false
            private set
        private val allKnownPackages: Set<String> by lazy {
            MonitoredSources.all.flatMap { it.packageNames }.toSet()
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        isBound = true
        val app = applicationContext as? MoneyDingApp ?: return
        Log.d(TAG, "onListenerConnected")
        app.database.logNotification(
            applicationContext.packageName,
            "Listener",
            "NotificationListenerService connected",
            "Online"
        )
        runCatching {
            val active = activeNotifications.orEmpty()
                .filterNotNull()
                .sortedBy { it.postTime }
            Log.d(TAG, "Scanning ${active.size} active notifications on connect")
            for (sbn in active) {
                processNotification(sbn, isBackfill = true)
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
        isBound = false
        Log.w(TAG, "onListenerDisconnected — requesting rebind")
        runCatching {
            requestRebind(ComponentName(this, BankNotificationListenerService::class.java))
        }
    }

    override fun onDestroy() {
        isBound = false
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        runCatching {
            processNotification(sbn, isBackfill = false)
        }.onFailure { e ->
            Log.e(TAG, "onNotificationPosted failed for ${sbn.packageName}", e)
            (applicationContext as? MoneyDingApp)?.database?.logNotification(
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

        val app = applicationContext as? MoneyDingApp ?: return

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
        val ownerName = app.settings.ownerFullName
        val eventTime = sbn.postTime.takeIf { it > 0L } ?: System.currentTimeMillis()
        val now = System.currentTimeMillis()

        when (val res = BankNotificationParser.parse(pkg, sourceName, title, body, userRules, ownerName)) {
            is ParseResult.Ignored -> {
                Log.d(TAG, "Ignored ($sourceName): ${res.reason} | $title")
                app.database.logNotification(pkg, title, body, "Ignored: ${res.reason}")
            }
            is ParseResult.NeedsReview -> {
                val item = res.item.copy(timestamp = eventTime)
                if (app.database.hasRecentPendingReview(pkg, item.title, item.body, eventTime)) {
                    Log.d(TAG, "Duplicate review ($sourceName): ${item.reason} | $title")
                    return
                }
                app.database.insertPendingReview(item)
                Log.d(TAG, "Review queued ($sourceName): ${item.reason} | $title")
                app.database.logNotification(pkg, title, body, "To review: ${item.reason}")
                val isFresh = kotlin.math.abs(now - eventTime) < 300_000L
                if (app.settings.notifyOnAutoCapture && (!isBackfill || isFresh)) {
                    NotificationHelper.showReviewNeededNotification(
                        applicationContext,
                        sourceName,
                        item.reason,
                        item.suggestedMerchant.ifBlank { title.ifBlank { body.take(40) } }
                    )
                }
            }
            is ParseResult.Success -> {
                val parsed = res.tx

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

                val rawText = "$title | $body"
                // 15-minute cross-app same-amount opposite-direction pairing -> internal transfer
                val pairCandidates = app.database.getTransactionsInWindow(
                    timestamp = eventTime,
                    windowMs = TransferPairingHelper.PAIR_WINDOW_MS,
                    amountCents = parsed.amountCents
                )
                val matchedPair = TransferPairingHelper.findMatch(
                    newTimestamp = eventTime,
                    newAmountCents = parsed.amountCents,
                    newType = parsed.type,
                    newSourceApp = sourceName,
                    newRawText = rawText,
                    newNote = parsed.note,
                    candidates = pairCandidates
                )

                val finalType = if (matchedPair != null) TransactionType.TRANSFER else parsed.type
                val finalCategoryId = if (matchedPair != null) Categories.TRANSFER.id else parsed.categoryId
                val finalNote = when {
                    matchedPair != null -> TransferPairingHelper.appendPairNote(parsed.note, matchedPair.sourceApp)
                    parsed.note.isBlank() && finalCategoryId == Categories.FOOD.id && finalType == TransactionType.EXPENSE ->
                        L10n.mealTagForTimestamp(eventTime)
                    else -> parsed.note
                }

                if (matchedPair != null && (matchedPair.type != TransactionType.TRANSFER || matchedPair.categoryId != Categories.TRANSFER.id)) {
                    app.database.updateTransaction(
                        matchedPair.copy(
                            type = TransactionType.TRANSFER,
                            categoryId = Categories.TRANSFER.id,
                            note = TransferPairingHelper.appendPairNote(matchedPair.note, sourceName)
                        )
                    )
                    Log.d(TAG, "Paired transfer: #${matchedPair.id} (${matchedPair.sourceApp}) <-> $sourceName ${formatRM(parsed.amountCents)}")
                }

                val tx = Transaction(
                    timestamp = eventTime,
                    amountCents = parsed.amountCents,
                    type = finalType,
                    merchant = parsed.merchant,
                    categoryId = finalCategoryId,
                    sourceApp = sourceName,
                    note = finalNote,
                    rawText = rawText
                )
                val insertedId = app.database.insertTransaction(tx, parsed.dedupKey)
                val tagLabel = if (isBackfill) "Logged (sync)" else "Logged"
                val pairSuffix = if (matchedPair != null) " [paired]" else ""
                Log.d(TAG, "$tagLabel ($sourceName): ${tx.type} ${formatRM(tx.amountCents)} ${tx.merchant}$pairSuffix")
                app.database.logNotification(
                    pkg,
                    title,
                    body,
                    "$tagLabel: ${tx.type.name} ${formatRM(tx.amountCents)}$pairSuffix"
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

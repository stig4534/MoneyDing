package com.moneyding.app.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.moneyding.app.MoneyDingApp
import com.moneyding.app.MainActivity
import com.moneyding.app.R
import com.moneyding.app.data.AppLanguage
import com.moneyding.app.data.Categories
import com.moneyding.app.data.L10n
import com.moneyding.app.data.PeriodSummary
import com.moneyding.app.data.Transaction
import com.moneyding.app.data.TransactionType
import com.moneyding.app.data.formatRM
import com.moneyding.app.data.trLang
import kotlin.math.abs

object NotificationHelper {
    const val CHANNEL_CAPTURE = "auto_capture_channel"
    const val CHANNEL_REPORTS = "spending_reports_channel"

    private fun currentLang(context: Context): AppLanguage {
        val app = context.applicationContext as? MoneyDingApp
        return AppLanguage.fromCode(app?.settings?.appLanguage)
    }

    fun ensureChannels(context: Context) {
        val lang = currentLang(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val captureChannel = NotificationChannel(
            CHANNEL_CAPTURE,
            trLang(lang, "Auto-Capture Alerts", "自动记账回执", "Notis Rekod Automatik"),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = trLang(
                lang,
                "Alerts when a TNG or Maybank payment is captured",
                "捕获到 TNG / Maybank 消费通知后实时提醒",
                "Pemberitahuan apabila bayaran TNG / Maybank direkod"
            )
        }

        val reportsChannel = NotificationChannel(
            CHANNEL_REPORTS,
            trLang(lang, "Reports & Reminders", "报告与账单提醒", "Laporan & Peringatan"),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = trLang(
                lang,
                "Weekly/monthly summaries, bill reminders, and budget alerts",
                "定期汇报每周、上月消费、账单到期与预算预警",
                "Ringkasan mingguan/bulanan, bil & had bajet"
            )
        }

        nm.createNotificationChannel(captureChannel)
        nm.createNotificationChannel(reportsChannel)
    }

    private fun canPostNotifications(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun mainPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun showCaptureNotification(context: Context, tx: Transaction) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val lang = currentLang(context)
        val cat = Categories.byId(tx.categoryId)
        val catName = L10n.categoryName(tx.categoryId, lang)
        val prefix = when (tx.type) {
            TransactionType.EXPENSE -> trLang(lang, "Logged", "已记账", "Direkod")
            TransactionType.INCOME -> trLang(lang, "Received", "已入账", "Diterima")
            TransactionType.TRANSFER -> trLang(lang, "Transfer", "转账/充值", "Pindahan")
        }
        val title = "${cat.emoji} $prefix · ${formatRM(tx.amountCents)}"
        val body = "${tx.merchant} · $catName (${tx.sourceApp})"

        val notif = NotificationCompat.Builder(context, CHANNEL_CAPTURE)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(mainPendingIntent(context, 1001))
            .build()

        NotificationManagerCompat.from(context)
            .notify((System.currentTimeMillis() % 100000).toInt() + 2000, notif)
    }

    fun showReviewNeededNotification(context: Context, sourceApp: String, reason: String, preview: String) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val lang = currentLang(context)
        val title = trLang(
            lang,
            "Needs review · $sourceApp",
            "待确认 · $sourceApp",
            "Perlu semakan · $sourceApp"
        )
        val body = "$reason · $preview"

        val notif = NotificationCompat.Builder(context, CHANNEL_CAPTURE)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(mainPendingIntent(context, 1004))
            .build()

        NotificationManagerCompat.from(context)
            .notify((System.currentTimeMillis() % 100000).toInt() + 3000, notif)
    }

    fun showWeeklyReportNotification(
        context: Context,
        thisWeek: PeriodSummary,
        lastWeek: PeriodSummary
    ) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val lang = currentLang(context)

        val diff = thisWeek.expenseCents - lastWeek.expenseCents
        val diffText = when {
            lastWeek.expenseCents == 0L -> trLang(lang, "No last week data", "上周无记录", "Tiada data minggu lepas")
            diff > 0 -> trLang(lang, "+${formatRM(diff)} vs last week", "比上周多 ${formatRM(diff)}", "+${formatRM(diff)} berbanding minggu lepas")
            diff < 0 -> trLang(lang, "-${formatRM(abs(diff))} vs last week", "比上周省 ${formatRM(abs(diff))}", "-${formatRM(abs(diff))} berbanding minggu lepas")
            else -> trLang(lang, "Same as last week", "与上周持平", "Sama seperti minggu lepas")
        }

        val sep = trLang(lang, ", ", "、", ", ")
        val topCats = thisWeek.breakdowns.take(3).joinToString(sep) {
            "${it.category.emoji}${L10n.categoryName(it.category.id, lang)} ${formatRM(it.totalCents)}"
        }.ifEmpty { trLang(lang, "No expenses", "暂无支出", "Tiada perbelanjaan") }

        val title = trLang(
            lang,
            "Weekly Spend: ${formatRM(thisWeek.expenseCents)}",
            "本周消费：${formatRM(thisWeek.expenseCents)}",
            "Belanja Mingguan: ${formatRM(thisWeek.expenseCents)}"
        )
        val detail = trLang(
            lang,
            "${thisWeek.count} tx ($diffText)\nTop: $topCats",
            "共 ${thisWeek.count} 笔（$diffText）\n主要：$topCats",
            "${thisWeek.count} rekod ($diffText)\nUtama: $topCats"
        )

        val notif = NotificationCompat.Builder(context, CHANNEL_REPORTS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText("${thisWeek.count} · $diffText")
            .setStyle(NotificationCompat.BigTextStyle().bigText(detail))
            .setAutoCancel(true)
            .setContentIntent(mainPendingIntent(context, 1002))
            .build()

        NotificationManagerCompat.from(context).notify(9001, notif)
    }

    fun showMonthlyReportNotification(
        context: Context,
        monthLabel: String,
        targetMonth: PeriodSummary,
        prevMonth: PeriodSummary
    ) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val lang = currentLang(context)

        val diff = targetMonth.expenseCents - prevMonth.expenseCents
        val diffText = when {
            prevMonth.expenseCents == 0L -> trLang(lang, "No prior month data", "前月无对比", "Tiada data bulan lepas")
            diff > 0 -> trLang(lang, "+${formatRM(diff)} vs prior month", "较前月 +${formatRM(diff)}", "+${formatRM(diff)} berbanding bulan sebelum")
            diff < 0 -> trLang(lang, "-${formatRM(abs(diff))} vs prior month", "较前月省 ${formatRM(abs(diff))}", "-${formatRM(abs(diff))} berbanding bulan sebelum")
            else -> trLang(lang, "Flat vs prior month", "与前月持平", "Sama seperti bulan sebelum")
        }

        val topCats = targetMonth.breakdowns.take(3).joinToString("\n") {
            "• ${it.category.emoji} ${L10n.categoryName(it.category.id, lang)}: ${formatRM(it.totalCents)} (${(it.ratio * 100).toInt()}%)"
        }.ifEmpty { trLang(lang, "• No expenses", "• 暂无消费", "• Tiada perbelanjaan") }

        val maxLine = targetMonth.topTransaction?.let {
            trLang(
                lang,
                "\nLargest: ${it.merchant} ${formatRM(it.amountCents)}",
                "\n最大单笔：${it.merchant} ${formatRM(it.amountCents)}",
                "\nTerbesar: ${it.merchant} ${formatRM(it.amountCents)}"
            )
        } ?: ""

        val title = trLang(
            lang,
            "$monthLabel Summary: ${formatRM(targetMonth.expenseCents)}",
            "${monthLabel}总结：${formatRM(targetMonth.expenseCents)}",
            "Ringkasan $monthLabel: ${formatRM(targetMonth.expenseCents)}"
        )
        val detail = "${targetMonth.count} tx ($diffText)\n$topCats$maxLine"

        val notif = NotificationCompat.Builder(context, CHANNEL_REPORTS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText("${targetMonth.count} · $diffText")
            .setStyle(NotificationCompat.BigTextStyle().bigText(detail))
            .setAutoCancel(true)
            .setContentIntent(mainPendingIntent(context, 1003))
            .build()

        NotificationManagerCompat.from(context).notify(9002, notif)
    }

    fun showBillReminderNotification(
        context: Context,
        billId: Long,
        billName: String,
        amountCents: Long,
        cycleLabel: String,
        daysUntilDue: Long,
        dueDateText: String
    ) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val lang = currentLang(context)

        val urgency = when {
            daysUntilDue < 0 -> trLang(lang, "overdue ${abs(daysUntilDue)}d", "逾期 ${abs(daysUntilDue)} 天", "lewat ${abs(daysUntilDue)}h")
            daysUntilDue == 0L -> trLang(lang, "due today", "今天到期", "tamat hari ini")
            else -> trLang(lang, "in ${daysUntilDue}d", "${daysUntilDue} 天后到期", "dalam ${daysUntilDue}h")
        }
        val title = trLang(lang, "Bill: $billName ($urgency)", "账单：$billName（$urgency）", "Bil: $billName ($urgency)")
        val body = "$cycleLabel · ${formatRM(amountCents)} · $dueDateText"

        val notif = NotificationCompat.Builder(context, CHANNEL_REPORTS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(mainPendingIntent(context, 1100 + (billId % 500).toInt()))
            .build()

        NotificationManagerCompat.from(context).notify(9100 + (billId % 500).toInt(), notif)
    }

    fun showBudgetAlertNotification(
        context: Context,
        label: String,
        spentCents: Long,
        limitCents: Long,
        isExceeded: Boolean
    ) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val lang = currentLang(context)

        val pct = if (limitCents > 0) ((spentCents * 100) / limitCents).toInt() else 100
        val title = if (isExceeded) {
            trLang(lang, "Budget exceeded: $label ($pct%)", "预算超支：$label（$pct%）", "Bajet terlebih: $label ($pct%)")
        } else {
            trLang(lang, "Budget alert: $label ($pct%)", "预算预警：$label（$pct%）", "Amaran bajet: $label ($pct%)")
        }
        val body = "${formatRM(spentCents)} / ${formatRM(limitCents)}"

        val notif = NotificationCompat.Builder(context, CHANNEL_REPORTS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setContentIntent(mainPendingIntent(context, 1200))
            .build()

        NotificationManagerCompat.from(context)
            .notify(9200 + abs(label.hashCode() % 200), notif)
    }
}

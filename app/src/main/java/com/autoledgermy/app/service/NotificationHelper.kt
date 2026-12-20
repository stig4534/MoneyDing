package com.autoledgermy.app.service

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
import com.autoledgermy.app.MainActivity
import com.autoledgermy.app.R
import com.autoledgermy.app.data.Categories
import com.autoledgermy.app.data.PeriodSummary
import com.autoledgermy.app.data.Transaction
import com.autoledgermy.app.data.TransactionType
import com.autoledgermy.app.data.formatRM
import kotlin.math.abs

object NotificationHelper {
    const val CHANNEL_CAPTURE = "auto_capture_channel"
    const val CHANNEL_REPORTS = "spending_reports_channel"

    fun ensureChannels(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val captureChannel = NotificationChannel(
            CHANNEL_CAPTURE,
            "自动记账回执",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "捕获到 TNG / Maybank 消费通知后实时提醒"
        }

        val reportsChannel = NotificationChannel(
            CHANNEL_REPORTS,
            "每周与每月消费报告",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "定期汇报本周、上月消费总额与分类占比"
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
        val cat = Categories.byId(tx.categoryId)
        val prefix = when (tx.type) {
            TransactionType.EXPENSE -> "已自动记账"
            TransactionType.INCOME -> "已记录入账"
            TransactionType.TRANSFER -> "已记录转账/充值(不计入消费)"
        }
        val title = "${cat.emoji} $prefix · ${formatRM(tx.amountCents)}"
        val body = "${tx.merchant} ｜ ${cat.name}（来自 ${tx.sourceApp}），点击可修改分类"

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

    fun showWeeklyReportNotification(
        context: Context,
        thisWeek: PeriodSummary,
        lastWeek: PeriodSummary
    ) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)

        val diff = thisWeek.expenseCents - lastWeek.expenseCents
        val diffText = when {
            lastWeek.expenseCents == 0L -> "上周暂无支出记录"
            diff > 0 -> "比上周多花了 ${formatRM(diff)}"
            diff < 0 -> "比上周少花了 ${formatRM(abs(diff))}"
            else -> "与上周持平"
        }

        val topCats = thisWeek.breakdowns.take(3).joinToString("、") {
            "${it.category.emoji}${it.category.name} ${formatRM(it.totalCents)}"
        }.ifEmpty { "本周暂无消费记录" }

        val title = "📊 本周消费报告：共 ${formatRM(thisWeek.expenseCents)}"
        val detail = "本周共 ${thisWeek.count} 笔消费（$diffText）\n主要开销：$topCats"

        val notif = NotificationCompat.Builder(context, CHANNEL_REPORTS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText("共 ${thisWeek.count} 笔 · $diffText")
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

        val diff = targetMonth.expenseCents - prevMonth.expenseCents
        val diffText = when {
            prevMonth.expenseCents == 0L -> "前月暂无对比数据"
            diff > 0 -> "较前月增加 ${formatRM(diff)}"
            diff < 0 -> "较前月节省 ${formatRM(abs(diff))}"
            else -> "与前月持平"
        }

        val topCats = targetMonth.breakdowns.take(3).joinToString("\n") {
            "• ${it.category.emoji} ${it.category.name}：${formatRM(it.totalCents)}（${(it.ratio * 100).toInt()}%）"
        }.ifEmpty { "• 当月暂无消费记录" }

        val maxLine = targetMonth.topTransaction?.let {
            "\n最大单笔：${it.merchant} ${formatRM(it.amountCents)}"
        } ?: ""

        val title = "📅 ${monthLabel}消费总结：共 ${formatRM(targetMonth.expenseCents)}"
        val detail = "共 ${targetMonth.count} 笔支出（$diffText）\n$topCats$maxLine"

        val notif = NotificationCompat.Builder(context, CHANNEL_REPORTS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText("共 ${targetMonth.count} 笔 · $diffText")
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

        val urgency = when {
            daysUntilDue < 0 -> "已逾期 ${abs(daysUntilDue)} 天"
            daysUntilDue == 0L -> "今天到期"
            else -> "还有 ${daysUntilDue} 天到期"
        }
        val title = "⏰ 固定账单提醒：$billName（$urgency）"
        val body = "${cycleLabel}固定费用 ${formatRM(amountCents)} · 到期日 $dueDateText，点开可一键标记已付并入账"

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

        val pct = if (limitCents > 0) ((spentCents * 100) / limitCents).toInt() else 100
        val title = if (isExceeded) {
            "🚨 预算已超支：$label（${pct}%）"
        } else {
            "⚠️ 预算预警：$label 已用 ${pct}%"
        }
        val body = "本月已花 ${formatRM(spentCents)} / 预算 ${formatRM(limitCents)}"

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

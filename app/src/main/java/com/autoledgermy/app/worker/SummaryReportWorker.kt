package com.autoledgermy.app.worker

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.autoledgermy.app.AutoLedgerApp
import com.autoledgermy.app.data.AppLanguage
import com.autoledgermy.app.data.BillScheduleHelper
import com.autoledgermy.app.data.L10n
import com.autoledgermy.app.data.TimeRanges
import com.autoledgermy.app.data.trLang
import com.autoledgermy.app.service.NotificationHelper
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.WeekFields
import java.util.concurrent.TimeUnit

class SummaryReportWorker(
    appContext: Context,
    params: WorkerParameters
) : Worker(appContext, params) {

    override fun doWork(): Result {
        val app = applicationContext as? AutoLedgerApp ?: return Result.success()
        val settings = app.settings
        val db = app.database
        val now = LocalDateTime.now()
        val today = now.toLocalDate()

        // 1. 每周消费报告（默认每周日 20:00 后触发一次）
        if (settings.weeklyReportEnabled) {
            val targetDow = settings.weeklyReportDayOfWeek
            val targetHour = settings.weeklyReportHour
            val weekFields = WeekFields.ISO
            val weekKey = "${today.get(weekFields.weekBasedYear())}-W${today.get(weekFields.weekOfWeekBasedYear())}"
            if (today.dayOfWeek.value == targetDow &&
                now.hour >= targetHour &&
                settings.lastWeeklyReportKey != weekKey
            ) {
                val (thisStart, thisEnd) = TimeRanges.thisWeekRange(today)
                val (lastStart, lastEnd) = TimeRanges.lastWeekRange(today)
                val thisSummary = db.summarizeRange(thisStart, thisEnd)
                val lastSummary = db.summarizeRange(lastStart, lastEnd)
                NotificationHelper.showWeeklyReportNotification(applicationContext, thisSummary, lastSummary)
                settings.lastWeeklyReportKey = weekKey
            }
        }

        // 2. 每月/上月消费报告（每月 1 号 09:00 后触发一次）
        val lang = AppLanguage.fromCode(settings.appLanguage)
        if (settings.monthlyReportEnabled) {
            val prevMonth = today.minusMonths(1)
            val monthKey = "${prevMonth.year}-${prevMonth.monthValue}"
            if (today.dayOfMonth == 1 &&
                now.hour >= 9 &&
                settings.lastMonthlyReportKey != monthKey
            ) {
                val (lastMStart, lastMEnd) = TimeRanges.lastMonthRange(today)
                val (prev2Start, prev2End) = TimeRanges.twoMonthsAgoRange(today)
                val lastMonthSummary = db.summarizeRange(lastMStart, lastMEnd)
                val prev2Summary = db.summarizeRange(prev2Start, prev2End)
                val label = trLang(
                    lang,
                    "${prevMonth.year}-${"%02d".format(prevMonth.monthValue)}",
                    "${prevMonth.monthValue}月（上月）",
                    "Bulan ${prevMonth.monthValue}"
                )
                NotificationHelper.showMonthlyReportNotification(
                    applicationContext,
                    label,
                    lastMonthSummary,
                    prev2Summary
                )
                settings.lastMonthlyReportKey = monthKey
            }
        }

        // 3. 固定月费/年费账单到期提醒（每天 09:00 后检查，每周期提醒一次）
        if (now.hour >= 9) {
            val dateFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd")
            for (bill in db.getRecurringBills()) {
                val info = BillScheduleHelper.shouldRemindToday(bill, today) ?: continue
                NotificationHelper.showBillReminderNotification(
                    context = applicationContext,
                    billId = bill.id,
                    billName = bill.name,
                    amountCents = bill.amountCents,
                    cycleLabel = L10n.cycleLabel(bill.cycle, lang),
                    daysUntilDue = info.daysUntilDue,
                    dueDateText = info.nextDueDate.format(dateFmt)
                )
                db.upsertRecurringBill(bill.copy(lastRemindedPeriod = info.currentPeriodKey))
            }
        }

        // 4. 跨天/定时同步刷新桌面小组件
        com.autoledgermy.app.widget.LedgerWidgetProvider.refreshAll(applicationContext)

        return Result.success()
    }
}

object ReportScheduler {
    private const val WORK_NAME = "autoledger_periodic_report_check"

    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<SummaryReportWorker>(1, TimeUnit.HOURS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}

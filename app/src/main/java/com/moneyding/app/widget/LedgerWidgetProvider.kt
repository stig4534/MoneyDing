package com.moneyding.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.moneyding.app.MoneyDingApp
import com.moneyding.app.MainActivity
import com.moneyding.app.R
import com.moneyding.app.data.AppLanguage
import com.moneyding.app.data.BudgetLimit
import com.moneyding.app.data.DailyAllowanceCalculator
import com.moneyding.app.data.TimeRanges
import com.moneyding.app.data.formatRM
import com.moneyding.app.data.trLang
import java.time.LocalDate
import kotlin.math.abs

class LedgerWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (widgetId in appWidgetIds) {
            updateSingleWidget(context, appWidgetManager, widgetId)
        }
    }

    companion object {
        fun refreshAll(context: Context) {
            runCatching {
                val mgr = AppWidgetManager.getInstance(context)
                val ids = mgr.getAppWidgetIds(ComponentName(context, LedgerWidgetProvider::class.java))
                for (id in ids) {
                    updateSingleWidget(context, mgr, id)
                }
            }
        }

        private fun updateSingleWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_ledger_summary)

            runCatching {
                val app = context.applicationContext as? MoneyDingApp
                val db = app?.database ?: com.moneyding.app.data.LedgerDatabase(context.applicationContext)
                val settings = app?.settings ?: com.moneyding.app.data.AppSettings(context.applicationContext)
                val lang = AppLanguage.fromCode(settings.appLanguage)
                val today = LocalDate.now()

                val (weekStart, weekEnd) = TimeRanges.thisWeekRange(today)
                val (monthStart, monthEnd) = TimeRanges.thisMonthRange(today)
                val weekSummary = db.summarizeRange(weekStart, weekEnd)
                val monthTxs = db.getTransactions(startMs = monthStart, endMs = monthEnd, limit = 5000)
                val totalBudget = db.getBudgets().firstOrNull { it.categoryId == BudgetLimit.TOTAL_BUDGET_ID }
                val bills = db.getRecurringBills()

                val daily = DailyAllowanceCalculator.calculate(
                    monthlyBudgetCents = totalBudget?.limitCents,
                    monthTransactions = monthTxs,
                    recurringBills = bills,
                    reserveUnpaidMonthlyBills = settings.reserveBillsInDailyBudget,
                    today = today
                )

                views.setTextViewText(R.id.widget_add_btn, trLang(lang, "+ Add", "+ 记一笔", "+ Rekod"))

                if (daily.hasMonthlyBudget) {
                    if (daily.todayRemainingCents >= 0L) {
                        views.setTextViewText(R.id.widget_hero_title, trLang(lang, "Today Left", "今日可用", "Baki Hari Ini"))
                        views.setTextViewText(R.id.widget_hero_amount, formatRM(daily.todayRemainingCents))
                        views.setTextViewText(
                            R.id.widget_hero_sub,
                            trLang(
                                lang,
                                "Spent ${formatRM(daily.todaySpentCents)} · ${daily.remainingDaysIncludingToday}d left",
                                "已花 ${formatRM(daily.todaySpentCents)} · 剩 ${daily.remainingDaysIncludingToday} 天",
                                "Belanja ${formatRM(daily.todaySpentCents)} · baki ${daily.remainingDaysIncludingToday}h"
                            )
                        )
                    } else {
                        views.setTextViewText(R.id.widget_hero_title, trLang(lang, "Today Over", "今日超支", "Lebih Hari Ini"))
                        views.setTextViewText(R.id.widget_hero_amount, "-${formatRM(abs(daily.todayRemainingCents))}")
                        views.setTextViewText(
                            R.id.widget_hero_sub,
                            trLang(
                                lang,
                                "Spent ${formatRM(daily.todaySpentCents)} · Tmr ${formatRM(daily.tomorrowProjectedDailyCents.coerceAtLeast(0L))}",
                                "已花 ${formatRM(daily.todaySpentCents)} · 明日 ${formatRM(daily.tomorrowProjectedDailyCents.coerceAtLeast(0L))}",
                                "Belanja ${formatRM(daily.todaySpentCents)} · Esok ${formatRM(daily.tomorrowProjectedDailyCents.coerceAtLeast(0L))}"
                            )
                        )
                    }
                } else {
                    views.setTextViewText(R.id.widget_hero_title, trLang(lang, "Today", "今日支出", "Hari Ini"))
                    views.setTextViewText(R.id.widget_hero_amount, formatRM(daily.todaySpentCents))
                    views.setTextViewText(R.id.widget_hero_sub, trLang(lang, "Set monthly budget", "点开可设月预算", "Tetapkan bajet bulanan"))
                }

                views.setTextViewText(R.id.widget_week_label, trLang(lang, "This Week", "本周支出", "Minggu Ini"))
                views.setTextViewText(R.id.widget_month_label, trLang(lang, "This Month", "本月支出", "Bulan Ini"))
                views.setTextViewText(R.id.widget_week_amount, formatRM(weekSummary.expenseCents))
                views.setTextViewText(R.id.widget_month_amount, formatRM(daily.monthSpentCents))
            }

            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openAppPi = PendingIntent.getActivity(
                context,
                3001,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openAppPi)

            val quickAddIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_OPEN_ADD_TX, true)
            }
            val quickAddPi = PendingIntent.getActivity(
                context,
                3002,
                quickAddIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_add_btn, quickAddPi)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}

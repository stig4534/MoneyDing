package com.autoledgermy.app.service

import android.content.Context
import com.autoledgermy.app.AutoLedgerApp
import com.autoledgermy.app.data.AppLanguage
import com.autoledgermy.app.data.BudgetLimit
import com.autoledgermy.app.data.Categories
import com.autoledgermy.app.data.L10n
import com.autoledgermy.app.data.LedgerDatabase
import com.autoledgermy.app.data.TimeRanges
import com.autoledgermy.app.data.trLang
import java.time.LocalDate

object BudgetAlertChecker {
    fun checkAfterExpense(context: Context, db: LedgerDatabase, categoryId: String) {
        val budgets = db.getBudgets()
        if (budgets.isEmpty()) return
        val lang = AppLanguage.fromCode((context.applicationContext as? AutoLedgerApp)?.settings?.appLanguage)

        val today = LocalDate.now()
        val monthKey = "%04d-%02d".format(today.year, today.monthValue)
        val (start, end) = TimeRanges.thisMonthRange(today)
        val summary = db.summarizeRange(start, end)

        budgets.firstOrNull { it.categoryId == BudgetLimit.TOTAL_BUDGET_ID }?.let { totalBudget ->
            evaluateOne(
                context = context,
                db = db,
                budget = totalBudget,
                label = trLang(lang, "Monthly Total", "本月总消费", "Jumlah Bulanan"),
                spentCents = summary.expenseCents,
                monthKey = monthKey
            )
        }

        budgets.firstOrNull { it.categoryId == categoryId }?.let { catBudget ->
            val catSpent = summary.breakdowns.firstOrNull { it.category.id == categoryId }?.totalCents ?: 0L
            val cat = Categories.byId(categoryId)
            evaluateOne(
                context = context,
                db = db,
                budget = catBudget,
                label = "${cat.emoji} ${L10n.categoryName(cat.id, lang)}",
                spentCents = catSpent,
                monthKey = monthKey
            )
        }
    }

    private fun evaluateOne(
        context: Context,
        db: LedgerDatabase,
        budget: BudgetLimit,
        label: String,
        spentCents: Long,
        monthKey: String
    ) {
        if (budget.limitCents <= 0L) return
        val ratio = spentCents.toDouble() / budget.limitCents.toDouble()
        val level = when {
            ratio >= 1.0 -> 100
            ratio >= 0.8 -> 80
            else -> return
        }
        val key = "$monthKey:$level"
        if (budget.lastAlertKey == key) return
        // 如果本月已提醒过 100%，不再倒退提醒 80%
        if (level == 80 && budget.lastAlertKey == "$monthKey:100") return

        NotificationHelper.showBudgetAlertNotification(
            context = context,
            label = label,
            spentCents = spentCents,
            limitCents = budget.limitCents,
            isExceeded = level >= 100
        )
        db.updateBudgetAlertKey(budget.categoryId, key)
    }
}

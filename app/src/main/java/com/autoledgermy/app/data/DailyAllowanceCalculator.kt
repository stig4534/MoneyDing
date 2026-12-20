package com.autoledgermy.app.data

import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

data class DailyAllowanceInfo(
    val hasMonthlyBudget: Boolean,
    val monthlyBudgetCents: Long,
    val monthSpentCents: Long,
    val todaySpentCents: Long,
    val reservedBillsCents: Long,
    val remainingDaysIncludingToday: Int,
    val todayBaseAllowanceCents: Long,
    val todayRemainingCents: Long,
    val tomorrowProjectedDailyCents: Long
)

object DailyAllowanceCalculator {

    fun calculate(
        monthlyBudgetCents: Long?,
        monthTransactions: List<Transaction>,
        recurringBills: List<RecurringBill>,
        reserveUnpaidMonthlyBills: Boolean = true,
        today: LocalDate = LocalDate.now()
    ): DailyAllowanceInfo {
        val zone = ZoneId.systemDefault()
        val todayStartMs = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val tomorrowStartMs = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()

        var monthSpent = 0L
        var todaySpent = 0L
        for (tx in monthTransactions) {
            if (tx.type == TransactionType.EXPENSE) {
                monthSpent += tx.amountCents
                if (tx.timestamp >= todayStartMs && tx.timestamp < tomorrowStartMs) {
                    todaySpent += tx.amountCents
                }
            }
        }

        val reservedBills = if (reserveUnpaidMonthlyBills) {
            recurringBills
                .filter { it.enabled && it.cycle == BillCycle.MONTHLY }
                .filter { !BillScheduleHelper.evaluate(it, today).isPaidThisPeriod }
                .sumOf { it.amountCents }
        } else {
            0L
        }

        val daysInMonth = YearMonth.from(today).lengthOfMonth()
        val remainingDays = (daysInMonth - today.dayOfMonth + 1).coerceAtLeast(1)

        if (monthlyBudgetCents == null || monthlyBudgetCents <= 0L) {
            return DailyAllowanceInfo(
                hasMonthlyBudget = false,
                monthlyBudgetCents = 0L,
                monthSpentCents = monthSpent,
                todaySpentCents = todaySpent,
                reservedBillsCents = reservedBills,
                remainingDaysIncludingToday = remainingDays,
                todayBaseAllowanceCents = 0L,
                todayRemainingCents = 0L,
                tomorrowProjectedDailyCents = 0L
            )
        }

        // 截至昨晚结束时，本月剩余可供自由支配的金额（扣除待付月固定账单）
        val spentBeforeToday = (monthSpent - todaySpent).coerceAtLeast(0L)
        val poolStartOfToday = monthlyBudgetCents - spentBeforeToday - reservedBills
        val todayBase = poolStartOfToday / remainingDays
        val todayRemaining = todayBase - todaySpent

        // 若今天到此为止不再消费，明天起每天可用额度
        val daysAfterToday = (daysInMonth - today.dayOfMonth).coerceAtLeast(1)
        val poolAfterToday = monthlyBudgetCents - monthSpent - reservedBills
        val tomorrowProjected = poolAfterToday / daysAfterToday

        return DailyAllowanceInfo(
            hasMonthlyBudget = true,
            monthlyBudgetCents = monthlyBudgetCents,
            monthSpentCents = monthSpent,
            todaySpentCents = todaySpent,
            reservedBillsCents = reservedBills,
            remainingDaysIncludingToday = remainingDays,
            todayBaseAllowanceCents = todayBase,
            todayRemainingCents = todayRemaining,
            tomorrowProjectedDailyCents = tomorrowProjected
        )
    }
}

package com.autoledgermy.app.data

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

data class BillStatusInfo(
    val currentPeriodKey: String,
    val nextDueDate: LocalDate,
    val daysUntilDue: Long,
    val isPaidThisPeriod: Boolean
)

object BillScheduleHelper {

    fun evaluate(bill: RecurringBill, today: LocalDate = LocalDate.now()): BillStatusInfo {
        return when (bill.cycle) {
            BillCycle.MONTHLY -> {
                val thisYm = YearMonth.from(today)
                val thisPeriodKey = "%04d-%02d".format(thisYm.year, thisYm.monthValue)
                val thisDue = clampDay(thisYm.year, thisYm.monthValue, bill.dueDay)
                val isPaid = bill.lastPaidPeriod == thisPeriodKey

                val targetDue = if (isPaid) {
                    val nextYm = thisYm.plusMonths(1)
                    clampDay(nextYm.year, nextYm.monthValue, bill.dueDay)
                } else {
                    thisDue
                }
                val daysUntil = ChronoUnit.DAYS.between(today, targetDue)
                BillStatusInfo(
                    currentPeriodKey = thisPeriodKey,
                    nextDueDate = targetDue,
                    daysUntilDue = daysUntil,
                    isPaidThisPeriod = isPaid
                )
            }

            BillCycle.YEARLY -> {
                val thisYearKey = "%04d".format(today.year)
                val thisDue = clampDay(today.year, bill.dueMonth, bill.dueDay)
                val isPaid = bill.lastPaidPeriod == thisYearKey

                val targetDue = if (isPaid) {
                    clampDay(today.year + 1, bill.dueMonth, bill.dueDay)
                } else {
                    thisDue
                }
                val daysUntil = ChronoUnit.DAYS.between(today, targetDue)
                BillStatusInfo(
                    currentPeriodKey = thisYearKey,
                    nextDueDate = targetDue,
                    daysUntilDue = daysUntil,
                    isPaidThisPeriod = isPaid
                )
            }
        }
    }

    fun shouldRemindToday(bill: RecurringBill, today: LocalDate = LocalDate.now()): BillStatusInfo? {
        if (!bill.enabled) return null
        val info = evaluate(bill, today)
        if (info.isPaidThisPeriod) return null
        if (bill.lastRemindedPeriod == info.currentPeriodKey) return null
        return if (info.daysUntilDue <= bill.remindDaysBefore.toLong() && info.daysUntilDue >= -3L) {
            info
        } else {
            null
        }
    }

    private fun clampDay(year: Int, month: Int, desiredDay: Int): LocalDate {
        val m = month.coerceIn(1, 12)
        val maxDay = YearMonth.of(year, m).lengthOfMonth()
        return LocalDate.of(year, m, desiredDay.coerceIn(1, maxDay))
    }
}

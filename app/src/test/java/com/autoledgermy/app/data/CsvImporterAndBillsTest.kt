package com.autoledgermy.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class CsvImporterAndBillsTest {

    @Test
    fun importsStandardGoogleSheetCsv() {
        val csv = """
            Date,Time,Type,Amount,Category,Merchant,Source,Notes
            2026-12-01,09:30,Expense,RM 12.90,Coffee,"ZUS COFFEE, KL",TNG eWallet,morning latte
            2026-12-02,13:15,Expense,18.50,Food & Dining,Restoran Mamak,MAE by Maybank2u,lunch
            2026-12-03,18:00,Transfer,RM 100.00,Transfer,TNG Reload,Maybank,topup
            2026-12-04,10:00,Income,RM 50.00,Cashback,Reward,TNG,promo
        """.trimIndent()

        val result = CsvImporter.parseCsv(csv, emptyList())
        assertEquals(4, result.parsedTransactions.size)
        assertEquals(0, result.skippedRows)

        val first = result.parsedTransactions[0]
        assertEquals(1290L, first.amountCents)
        assertEquals(Categories.DRINKS.id, first.categoryId)
        assertEquals("ZUS COFFEE, KL", first.merchant)
        assertEquals("TNG", first.sourceApp)

        val second = result.parsedTransactions[1]
        assertEquals(1850L, second.amountCents)
        assertEquals(Categories.FOOD.id, second.categoryId)
        assertEquals("Maybank", second.sourceApp)

        val third = result.parsedTransactions[2]
        assertEquals(TransactionType.TRANSFER, third.type)

        val fourth = result.parsedTransactions[3]
        assertEquals(TransactionType.INCOME, fourth.type)
    }

    @Test
    fun evaluatesMonthlyAndYearlyBillRemindersCorrectly() {
        val today = LocalDate.of(2026, 2, 26)
        val monthlyRent = RecurringBill(
            id = 1,
            name = "房租",
            amountCents = 120000L,
            categoryId = Categories.HOUSING.id,
            cycle = BillCycle.MONTHLY,
            dueDay = 31, // clamped to Feb 28 in 2026
            remindDaysBefore = 3
        )
        val reminder = BillScheduleHelper.shouldRemindToday(monthlyRent, today)
        assertNotNull(reminder)
        assertEquals(LocalDate.of(2026, 2, 28), reminder!!.nextDueDate)
        assertEquals(2L, reminder.daysUntilDue)

        val paidRent = monthlyRent.copy(lastPaidPeriod = "2026-02")
        assertNull(BillScheduleHelper.shouldRemindToday(paidRent, today))

        val yearlyInsurance = RecurringBill(
            id = 2,
            name = "车险",
            amountCents = 95000L,
            categoryId = Categories.TRANSPORT.id,
            cycle = BillCycle.YEARLY,
            dueMonth = 3,
            dueDay = 5,
            remindDaysBefore = 7
        )
        val yearlyInfo = BillScheduleHelper.shouldRemindToday(yearlyInsurance, today)
        assertNotNull(yearlyInfo)
        assertEquals(7L, yearlyInfo!!.daysUntilDue)
    }

    @Test
    fun calculatesDynamicDailyAllowanceWithBillReserve() {
        val today = LocalDate.of(2026, 12, 22) // 10 days left in Dec (22..31)
        val zone = java.time.ZoneId.systemDefault()
        val dec10 = LocalDate.of(2026, 12, 10).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        val dec22 = today.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()

        val txs = listOf(
            Transaction(1, dec10, 50000L, TransactionType.EXPENSE, "Prior", Categories.FOOD.id, "TNG"),
            Transaction(2, dec22, 3000L, TransactionType.EXPENSE, "Lunch", Categories.FOOD.id, "TNG")
        )
        val bills = listOf(
            RecurringBill(1, "房租", 50000L, Categories.HOUSING.id, BillCycle.MONTHLY, dueDay = 28, enabled = true)
        )

        // Monthly budget RM 2000 (200000) - prior RM 500 - unpaid bill RM 500 = RM 1000 / 10 days = RM 100/day
        // Today spent RM 30 -> today remaining RM 70
        val info = DailyAllowanceCalculator.calculate(
            monthlyBudgetCents = 200000L,
            monthTransactions = txs,
            recurringBills = bills,
            reserveUnpaidMonthlyBills = true,
            today = today
        )
        assertEquals(true, info.hasMonthlyBudget)
        assertEquals(10, info.remainingDaysIncludingToday)
        assertEquals(50000L, info.reservedBillsCents)
        assertEquals(10000L, info.todayBaseAllowanceCents)
        assertEquals(7000L, info.todayRemainingCents)
    }

    @Test
    fun calculatesAntiImpulseSavingsPoolAccurately() {
        val items = listOf(
            WishlistItem(1, "耳机", "Sony", WishlistPriority.LOW, 35000L, status = WishlistStatus.SKIPPED_SAVED),
            WishlistItem(2, "外套", "Uniqlo", WishlistPriority.MEDIUM, 15000L, status = WishlistStatus.SKIPPED_SAVED),
            WishlistItem(3, "键盘", "Keychron", WishlistPriority.HIGH, 42000L, actualPriceCents = 38000L, status = WishlistStatus.BOUGHT, savingsUsedCents = 30000L),
            WishlistItem(4, "显示器", "Dell", WishlistPriority.MEDIUM, 80000L, status = WishlistStatus.WANT)
        )
        val summary = ImpulseSavingsCalculator.summarize(items)
        assertEquals(50000L, summary.totalSavedCents)     // RM 350 + RM 150 = RM 500
        assertEquals(30000L, summary.totalUsedCents)      // Used RM 300
        assertEquals(20000L, summary.availableCents)      // Remaining RM 200
        assertEquals(2, summary.skippedCount)
        assertEquals(1, summary.wantCount)
        assertEquals(1, summary.boughtCount)
    }
}

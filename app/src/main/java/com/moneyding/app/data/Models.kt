package com.moneyding.app.data

import java.util.Locale

data class Transaction(
    val id: Long = 0,
    val timestamp: Long,
    val amountCents: Long,
    val type: TransactionType,
    val merchant: String,
    val categoryId: String,
    val sourceApp: String,
    val note: String = "",
    val rawText: String = ""
) {
    val amount: Double get() = amountCents / 100.0
    val category: ExpenseCategory get() = Categories.byId(categoryId)
}

data class MerchantRule(
    val id: Long = 0,
    val keyword: String,
    val categoryId: String
)

data class NotificationLog(
    val id: Long = 0,
    val timestamp: Long,
    val packageName: String,
    val title: String,
    val text: String,
    val status: String
)

data class PendingReviewItem(
    val id: Long = 0,
    val timestamp: Long,
    val packageName: String,
    val sourceApp: String,
    val title: String,
    val body: String,
    val currency: String = "MYR",
    val amountCents: Long = 0L,
    val rawAmount: String = "",
    val suggestedMerchant: String = "",
    val suggestedType: TransactionType = TransactionType.EXPENSE,
    val suggestedCategoryId: String = Categories.OTHER.id,
    val reason: String = ""
)

data class CategoryBreakdown(
    val category: ExpenseCategory,
    val totalCents: Long,
    val count: Int,
    val ratio: Float
)

data class PeriodSummary(
    val expenseCents: Long,
    val incomeCents: Long,
    val transferCents: Long,
    val count: Int,
    val breakdowns: List<CategoryBreakdown>,
    val topTransaction: Transaction?
)

enum class BillCycle(val label: String) {
    MONTHLY("每月"),
    YEARLY("每年")
}

data class RecurringBill(
    val id: Long = 0,
    val name: String,
    val amountCents: Long,
    val categoryId: String,
    val cycle: BillCycle,
    val dueDay: Int,           // 1..31
    val dueMonth: Int = 1,     // 1..12 (年费专用)
    val remindDaysBefore: Int = 3,
    val enabled: Boolean = true,
    val lastPaidPeriod: String = "",      // e.g. "2026-12" or "2026"
    val lastRemindedPeriod: String = "",
    val note: String = ""
)

data class BudgetLimit(
    val categoryId: String,    // TOTAL_BUDGET_ID or expense category id
    val limitCents: Long,
    val lastAlertKey: String = "" // e.g. "2026-12:80" or "2026-12:100"
) {
    companion object {
        const val TOTAL_BUDGET_ID = "__TOTAL__"
    }
}

enum class WishlistPriority(val level: Int, val label: String, val badge: String) {
    HIGH(3, "高优先级", "高优"),
    MEDIUM(2, "中优先级", "中优"),
    LOW(1, "低优先级", "低优");

    companion object {
        fun fromLevel(lv: Int): WishlistPriority = entries.firstOrNull { it.level == lv } ?: MEDIUM
    }
}

enum class WishlistStatus(val label: String) {
    WANT("想买"),
    SKIPPED_SAVED("不买了·已省下"),
    BOUGHT("已购买")
}

data class WishlistItem(
    val id: Long = 0,
    val name: String,
    val brand: String = "",
    val priority: WishlistPriority = WishlistPriority.MEDIUM,
    val refPriceCents: Long,
    val actualPriceCents: Long = 0L,
    val purpose: String = "",
    val meaning: String = "",
    val status: WishlistStatus = WishlistStatus.WANT,
    val savingsUsedCents: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class ImpulseSavingsSummary(
    val totalSavedCents: Long,
    val totalUsedCents: Long,
    val availableCents: Long,
    val skippedCount: Int,
    val wantCount: Int,
    val boughtCount: Int
)

object ImpulseSavingsCalculator {
    fun summarize(items: List<WishlistItem>): ImpulseSavingsSummary {
        var saved = 0L
        var used = 0L
        var skippedCnt = 0
        var wantCnt = 0
        var boughtCnt = 0
        for (it in items) {
            when (it.status) {
                WishlistStatus.WANT -> wantCnt++
                WishlistStatus.SKIPPED_SAVED -> {
                    saved += it.refPriceCents
                    skippedCnt++
                }
                WishlistStatus.BOUGHT -> {
                    used += it.savingsUsedCents
                    boughtCnt++
                }
            }
        }
        return ImpulseSavingsSummary(
            totalSavedCents = saved,
            totalUsedCents = used,
            availableCents = (saved - used).coerceAtLeast(0L),
            skippedCount = skippedCnt,
            wantCount = wantCnt,
            boughtCount = boughtCnt
        )
    }
}

fun formatRM(cents: Long): String {
    val absVal = kotlin.math.abs(cents) / 100.0
    val sign = if (cents < 0) "-" else ""
    return "${sign}RM ${String.format(Locale.US, "%,.2f", absVal)}"
}

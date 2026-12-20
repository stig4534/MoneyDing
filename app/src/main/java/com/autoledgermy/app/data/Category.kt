package com.autoledgermy.app.data

import androidx.compose.ui.graphics.Color

enum class TransactionType(val label: String) {
    EXPENSE("支出"),
    INCOME("收入"),
    TRANSFER("转账/充值")
}

data class ExpenseCategory(
    val id: String,
    val name: String,
    val emoji: String,
    val colorHex: Long,
    val isIncome: Boolean = false,
    val isTransfer: Boolean = false
) {
    val color: Color get() = Color(colorHex)
}

object Categories {
    val FOOD = ExpenseCategory("food", "餐饮美食", "🍜", 0xFFEA580C)
    val DRINKS = ExpenseCategory("drinks", "咖啡茶饮", "🧋", 0xFFD97706)
    val GROCERIES = ExpenseCategory("groceries", "日用百货", "🛒", 0xFF059669)
    val TRANSPORT = ExpenseCategory("transport", "交通出行", "🚗", 0xFF2563EB)
    val BILLS = ExpenseCategory("bills", "账单水电", "💡", 0xFF7C3AED)
    val SHOPPING = ExpenseCategory("shopping", "购物消费", "🛍️", 0xFFDB2777)
    val ENTERTAINMENT = ExpenseCategory("entertainment", "娱乐休闲", "🎬", 0xFF9333EA)
    val HEALTH = ExpenseCategory("health", "医疗健康", "💊", 0xFFDC2626)
    val HOUSING = ExpenseCategory("housing", "居家房租", "🏠", 0xFF0D9488)
    val OTHER = ExpenseCategory("other", "其他支出", "📦", 0xFF64748B)
    val TRANSFER = ExpenseCategory("transfer", "转账充值", "🔄", 0xFF0284C7, isTransfer = true)
    val INCOME = ExpenseCategory("income", "收入入账", "💰", 0xFF16A34A, isIncome = true)

    val all: List<ExpenseCategory> = listOf(
        FOOD, DRINKS, GROCERIES, TRANSPORT, BILLS,
        SHOPPING, ENTERTAINMENT, HEALTH, HOUSING, OTHER,
        TRANSFER, INCOME
    )

    val expenseCategories: List<ExpenseCategory> = all.filter { !it.isIncome && !it.isTransfer }

    fun byId(id: String): ExpenseCategory = all.firstOrNull { it.id == id } ?: OTHER
}

package com.moneyding.app.data

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

enum class AppLanguage(val code: String, val label: String) {
    EN("EN", "English"),
    ZH("ZH", "中文"),
    MS("MS", "Melayu");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: EN
    }
}

val LocalAppLang = staticCompositionLocalOf { AppLanguage.EN }

@Composable
fun tr(en: String, zh: String, ms: String): String = trLang(LocalAppLang.current, en, zh, ms)

fun trLang(lang: AppLanguage, en: String, zh: String, ms: String): String = when (lang) {
    AppLanguage.EN -> en
    AppLanguage.ZH -> zh
    AppLanguage.MS -> ms
}

object L10n {
    fun categoryName(id: String, lang: AppLanguage): String = when (id) {
        Categories.FOOD.id -> trLang(lang, "Food", "餐饮美食", "Makanan")
        Categories.DRINKS.id -> trLang(lang, "Drinks", "咖啡茶饮", "Minuman")
        Categories.GROCERIES.id -> trLang(lang, "Groceries", "日用百货", "Barangan")
        Categories.TRANSPORT.id -> trLang(lang, "Transport", "交通出行", "Pengangkutan")
        Categories.BILLS.id -> trLang(lang, "Bills", "账单水电", "Bil")
        Categories.SHOPPING.id -> trLang(lang, "Shopping", "购物消费", "Membeli-belah")
        Categories.ENTERTAINMENT.id -> trLang(lang, "Fun", "娱乐休闲", "Hiburan")
        Categories.HEALTH.id -> trLang(lang, "Health", "医疗健康", "Kesihatan")
        Categories.HOUSING.id -> trLang(lang, "Housing", "居家房租", "Rumah")
        Categories.TRANSFER.id -> trLang(lang, "Transfer", "转账充值", "Pindahan")
        Categories.INCOME.id -> trLang(lang, "Income", "收入入账", "Pendapatan")
        else -> trLang(lang, "Other", "其他支出", "Lain-lain")
    }

    fun txTypeLabel(type: TransactionType, lang: AppLanguage): String = when (type) {
        TransactionType.EXPENSE -> trLang(lang, "Expense", "支出", "Perbelanjaan")
        TransactionType.INCOME -> trLang(lang, "Income", "收入", "Pendapatan")
        TransactionType.TRANSFER -> trLang(lang, "Transfer", "转账/充值", "Pindahan")
    }

    fun cycleLabel(cycle: BillCycle, lang: AppLanguage): String = when (cycle) {
        BillCycle.MONTHLY -> trLang(lang, "Monthly", "每月", "Bulanan")
        BillCycle.YEARLY -> trLang(lang, "Yearly", "每年", "Tahunan")
    }

    fun priorityLabel(priority: WishlistPriority, lang: AppLanguage): String = when (priority) {
        WishlistPriority.HIGH -> trLang(lang, "High", "高优先级", "Tinggi")
        WishlistPriority.MEDIUM -> trLang(lang, "Medium", "中优先级", "Sederhana")
        WishlistPriority.LOW -> trLang(lang, "Low", "低优先级", "Rendah")
    }

    fun priorityBadge(priority: WishlistPriority, lang: AppLanguage): String = when (priority) {
        WishlistPriority.HIGH -> trLang(lang, "High", "高优", "Tinggi")
        WishlistPriority.MEDIUM -> trLang(lang, "Med", "中优", "Sed.")
        WishlistPriority.LOW -> trLang(lang, "Low", "低优", "Rendah")
    }

    fun dayShort(dow: Int, lang: AppLanguage): String = when (dow) {
        1 -> trLang(lang, "Mon", "周一", "Isn")
        2 -> trLang(lang, "Tue", "周二", "Sel")
        3 -> trLang(lang, "Wed", "周三", "Rab")
        4 -> trLang(lang, "Thu", "周四", "Kha")
        5 -> trLang(lang, "Fri", "周五", "Jum")
        6 -> trLang(lang, "Sat", "周六", "Sab")
        else -> trLang(lang, "Sun", "周日", "Aha")
    }

    fun daySingle(dow: Int, lang: AppLanguage): String = when (dow) {
        1 -> trLang(lang, "M", "一", "I")
        2 -> trLang(lang, "T", "二", "S")
        3 -> trLang(lang, "W", "三", "R")
        4 -> trLang(lang, "T", "四", "K")
        5 -> trLang(lang, "F", "五", "J")
        6 -> trLang(lang, "S", "六", "S")
        else -> trLang(lang, "S", "日", "A")
    }

    fun sourceLabel(source: String, lang: AppLanguage): String = when (source) {
        "手动记账", "Manual" -> trLang(lang, "Manual", "手动记账", "Manual")
        "固定账单", "Bill" -> trLang(lang, "Bill", "固定账单", "Bil")
        "想买清单", "Wishlist" -> trLang(lang, "Wishlist", "想买清单", "Hajat")
        "CSV导入", "Import" -> trLang(lang, "Import", "表格导入", "Import")
        else -> source
    }

    val MEAL_TAGS = listOf("Breakfast", "Lunch", "Dinner", "Supper")

    /** Maps local hour to canonical meal tag: 05-10 Breakfast, 11-15 Lunch, 16-20 Dinner, 21-04 Supper. */
    fun mealTagForTimestamp(timestampMs: Long, zoneId: java.time.ZoneId = java.time.ZoneId.systemDefault()): String {
        val hour = java.time.Instant.ofEpochMilli(timestampMs).atZone(zoneId).hour
        return when (hour) {
            in 5..10 -> "Breakfast"
            in 11..15 -> "Lunch"
            in 16..20 -> "Dinner"
            else -> "Supper"
        }
    }

    fun mealTagLabel(tag: String, lang: AppLanguage): String = when (tag) {
        "Breakfast" -> trLang(lang, "Breakfast", "早餐", "Sarapan")
        "Lunch" -> trLang(lang, "Lunch", "午餐", "Tengah hari")
        "Dinner" -> trLang(lang, "Dinner", "晚餐", "Makan malam")
        "Supper" -> trLang(lang, "Supper", "宵夜", "Lewat malam")
        "OtherMeal" -> trLang(lang, "Unset", "未分餐", "Lain")
        else -> tag
    }

    fun mealTagEmoji(tag: String): String = when (tag) {
        "Breakfast" -> "🍳"
        "Lunch" -> "🍱"
        "Dinner" -> "🍜"
        "Supper" -> "🌙"
        "OtherMeal" -> "🕒"
        else -> "🍽️"
    }

    /**
     * Infers meal tag for a Food transaction:
     * 1) Explicit meal tags/keywords in note or merchant take priority.
     * 2) Imported 12:00 placeholder rows without meal keywords map to "OtherMeal" (avoids inflating Lunch).
     * 3) Real timestamps fall back to local hour bucket.
     */
    fun inferMealTag(
        tx: Transaction,
        zoneId: java.time.ZoneId = java.time.ZoneId.systemDefault()
    ): String {
        val text = "${tx.note} ${tx.merchant}".lowercase(java.util.Locale.ROOT)
        return when {
            text.contains("breakfast") || text.contains("早餐") || text.contains("早饭") || text.contains("sarapan") -> "Breakfast"
            text.contains("lunch") || text.contains("午餐") || text.contains("午饭") || text.contains("tengah hari") -> "Lunch"
            text.contains("dinner") || text.contains("晚餐") || text.contains("晚饭") || text.contains("makan malam") -> "Dinner"
            text.contains("supper") || text.contains("宵夜") || text.contains("夜宵") || text.contains("lewat malam") -> "Supper"
            else -> {
                val zdt = java.time.Instant.ofEpochMilli(tx.timestamp).atZone(zoneId)
                if (zdt.hour == 12 && zdt.minute == 0) "OtherMeal" else mealTagForTimestamp(tx.timestamp, zoneId)
            }
        }
    }

    /** Localizes canonical meal tags inside a transaction note while preserving custom text. */
    fun localizedMealNote(note: String, lang: AppLanguage): String {
        if (note.isBlank()) return note
        return note.split(" · ").joinToString(" · ") { part ->
            if (part in MEAL_TAGS) mealTagLabel(part, lang) else part
        }
    }
}

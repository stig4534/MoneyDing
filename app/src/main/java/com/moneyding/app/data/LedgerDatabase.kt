package com.moneyding.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class LedgerDatabase(context: Context) : SQLiteOpenHelper(context, "moneyding.db", null, 4) {

    private val _revision = MutableStateFlow(0L)
    val revision: StateFlow<Long> = _revision.asStateFlow()

    private fun bumpRevision() {
        _revision.value = _revision.value + 1L
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE transactions (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                timestamp INTEGER NOT NULL,
                amount_cents INTEGER NOT NULL,
                type TEXT NOT NULL,
                merchant TEXT NOT NULL,
                category_id TEXT NOT NULL,
                source_app TEXT NOT NULL,
                note TEXT NOT NULL DEFAULT '',
                raw_text TEXT NOT NULL DEFAULT '',
                dedup_key TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_tx_ts ON transactions(timestamp DESC)")
        db.execSQL("CREATE INDEX idx_tx_dedup ON transactions(dedup_key, timestamp)")

        db.execSQL(
            """
            CREATE TABLE merchant_rules (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                keyword TEXT NOT NULL UNIQUE,
                category_id TEXT NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE notification_logs (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                timestamp INTEGER NOT NULL,
                package_name TEXT NOT NULL,
                title TEXT NOT NULL,
                text TEXT NOT NULL,
                status TEXT NOT NULL
            )
            """.trimIndent()
        )

        createV2Tables(db)
        createV3Tables(db)
        createV4Tables(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            createV2Tables(db)
        }
        if (oldVersion < 3) {
            createV3Tables(db)
        }
        if (oldVersion < 4) {
            createV4Tables(db)
        }
    }

    private fun createV4Tables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS pending_reviews (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                timestamp INTEGER NOT NULL,
                package_name TEXT NOT NULL,
                source_app TEXT NOT NULL,
                title TEXT NOT NULL,
                body TEXT NOT NULL,
                currency TEXT NOT NULL DEFAULT 'MYR',
                amount_cents INTEGER NOT NULL DEFAULT 0,
                raw_amount TEXT NOT NULL DEFAULT '',
                suggested_merchant TEXT NOT NULL DEFAULT '',
                suggested_type TEXT NOT NULL DEFAULT 'EXPENSE',
                suggested_category_id TEXT NOT NULL DEFAULT 'other',
                reason TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_reviews_ts ON pending_reviews(timestamp DESC)")
    }

    private fun createV3Tables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS wishlist_items (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                brand TEXT NOT NULL DEFAULT '',
                priority INTEGER NOT NULL DEFAULT 2,
                ref_price_cents INTEGER NOT NULL,
                actual_price_cents INTEGER NOT NULL DEFAULT 0,
                purpose TEXT NOT NULL DEFAULT '',
                meaning TEXT NOT NULL DEFAULT '',
                status TEXT NOT NULL DEFAULT 'WANT',
                savings_used_cents INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    private fun createV2Tables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS recurring_bills (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                amount_cents INTEGER NOT NULL,
                category_id TEXT NOT NULL,
                cycle TEXT NOT NULL,
                due_day INTEGER NOT NULL,
                due_month INTEGER NOT NULL DEFAULT 1,
                remind_days_before INTEGER NOT NULL DEFAULT 3,
                enabled INTEGER NOT NULL DEFAULT 1,
                last_paid_period TEXT NOT NULL DEFAULT '',
                last_reminded_period TEXT NOT NULL DEFAULT '',
                note TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS budgets (
                category_id TEXT PRIMARY KEY,
                limit_cents INTEGER NOT NULL,
                last_alert_key TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
    }

    // ---- Transactions ----
    fun isRecentDuplicate(dedupKey: String, nowMs: Long, windowMs: Long = 180_000L): Boolean {
        if (dedupKey.isBlank()) return false
        val cutoff = nowMs - windowMs
        readableDatabase.rawQuery(
            "SELECT COUNT(1) FROM transactions WHERE dedup_key = ? AND timestamp >= ?",
            arrayOf(dedupKey, cutoff.toString())
        ).use { c ->
            return c.moveToFirst() && c.getInt(0) > 0
        }
    }

    fun existsExactTransaction(timestamp: Long, amountCents: Long, merchant: String): Boolean {
        val windowStart = timestamp - 60_000L
        val windowEnd = timestamp + 60_000L
        readableDatabase.rawQuery(
            "SELECT COUNT(1) FROM transactions WHERE timestamp >= ? AND timestamp <= ? AND amount_cents = ? AND LOWER(merchant) = LOWER(?)",
            arrayOf(windowStart.toString(), windowEnd.toString(), amountCents.toString(), merchant.trim())
        ).use { c ->
            return c.moveToFirst() && c.getInt(0) > 0
        }
    }

    /** Detects TNG GO+ auto-sweep duplicate within ±2 min of a matching incoming/transfer of the same amount. */
    fun hasRecentSameAmountTransferOrIncome(timestamp: Long, amountCents: Long, windowMs: Long = 120_000L): Boolean {
        val start = timestamp - windowMs
        val end = timestamp + windowMs
        readableDatabase.rawQuery(
            "SELECT COUNT(1) FROM transactions WHERE timestamp >= ? AND timestamp <= ? AND amount_cents = ? AND type IN ('INCOME', 'TRANSFER')",
            arrayOf(start.toString(), end.toString(), amountCents.toString())
        ).use { c ->
            return c.moveToFirst() && c.getInt(0) > 0
        }
    }

    /** Returns same-amount transactions within ±windowMs for cross-app transfer pairing. */
    fun getTransactionsInWindow(timestamp: Long, windowMs: Long, amountCents: Long): List<Transaction> {
        val start = timestamp - windowMs
        val end = timestamp + windowMs
        val list = mutableListOf<Transaction>()
        readableDatabase.rawQuery(
            "SELECT id, timestamp, amount_cents, type, merchant, category_id, source_app, note, raw_text FROM transactions WHERE timestamp >= ? AND timestamp <= ? AND amount_cents = ? ORDER BY timestamp DESC",
            arrayOf(start.toString(), end.toString(), amountCents.toString())
        ).use { c ->
            while (c.moveToNext()) {
                val type = runCatching { TransactionType.valueOf(c.getString(3)) }.getOrDefault(TransactionType.EXPENSE)
                list += Transaction(
                    id = c.getLong(0),
                    timestamp = c.getLong(1),
                    amountCents = c.getLong(2),
                    type = type,
                    merchant = c.getString(4),
                    categoryId = c.getString(5),
                    sourceApp = c.getString(6),
                    note = c.getString(7),
                    rawText = c.getString(8)
                )
            }
        }
        return list
    }

    fun insertTransaction(tx: Transaction, dedupKey: String = ""): Long {
        val cv = ContentValues().apply {
            put("timestamp", tx.timestamp)
            put("amount_cents", tx.amountCents)
            put("type", tx.type.name)
            put("merchant", tx.merchant.trim())
            put("category_id", tx.categoryId)
            put("source_app", tx.sourceApp)
            put("note", tx.note.trim())
            put("raw_text", tx.rawText)
            put("dedup_key", dedupKey)
        }
        val id = writableDatabase.insert("transactions", null, cv)
        bumpRevision()
        return id
    }

    fun insertTransactionsBatch(list: List<Transaction>): Pair<Int, Int> {
        var inserted = 0
        var skipped = 0
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (tx in list) {
                if (existsExactTransaction(tx.timestamp, tx.amountCents, tx.merchant)) {
                    skipped++
                    continue
                }
                val cv = ContentValues().apply {
                    put("timestamp", tx.timestamp)
                    put("amount_cents", tx.amountCents)
                    put("type", tx.type.name)
                    put("merchant", tx.merchant.trim())
                    put("category_id", tx.categoryId)
                    put("source_app", tx.sourceApp)
                    put("note", tx.note.trim())
                    put("raw_text", tx.rawText)
                    put("dedup_key", "import|${tx.timestamp}|${tx.amountCents}|${tx.merchant.lowercase(Locale.ROOT).take(24)}")
                }
                db.insert("transactions", null, cv)
                inserted++
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        if (inserted > 0) bumpRevision()
        return inserted to skipped
    }

    fun updateTransaction(tx: Transaction) {
        val cv = ContentValues().apply {
            put("timestamp", tx.timestamp)
            put("amount_cents", tx.amountCents)
            put("type", tx.type.name)
            put("merchant", tx.merchant.trim())
            put("category_id", tx.categoryId)
            put("source_app", tx.sourceApp)
            put("note", tx.note.trim())
        }
        writableDatabase.update("transactions", cv, "id = ?", arrayOf(tx.id.toString()))
        bumpRevision()
    }

    fun deleteTransaction(id: Long) {
        writableDatabase.delete("transactions", "id = ?", arrayOf(id.toString()))
        bumpRevision()
    }

    fun getTransactions(startMs: Long? = null, endMs: Long? = null, limit: Int = 1000): List<Transaction> {
        val whereParts = mutableListOf<String>()
        val args = mutableListOf<String>()
        if (startMs != null) {
            whereParts += "timestamp >= ?"
            args += startMs.toString()
        }
        if (endMs != null) {
            whereParts += "timestamp < ?"
            args += endMs.toString()
        }
        val where = if (whereParts.isEmpty()) "" else "WHERE ${whereParts.joinToString(" AND ")}"
        val list = mutableListOf<Transaction>()
        readableDatabase.rawQuery(
            "SELECT id, timestamp, amount_cents, type, merchant, category_id, source_app, note, raw_text FROM transactions $where ORDER BY timestamp DESC LIMIT $limit",
            args.toTypedArray()
        ).use { c ->
            while (c.moveToNext()) {
                val typeStr = c.getString(3)
                val type = runCatching { TransactionType.valueOf(typeStr) }.getOrDefault(TransactionType.EXPENSE)
                list += Transaction(
                    id = c.getLong(0),
                    timestamp = c.getLong(1),
                    amountCents = c.getLong(2),
                    type = type,
                    merchant = c.getString(4),
                    categoryId = c.getString(5),
                    sourceApp = c.getString(6),
                    note = c.getString(7),
                    rawText = c.getString(8)
                )
            }
        }
        return list
    }

    fun summarizeRange(startMs: Long, endMs: Long): PeriodSummary {
        val txs = getTransactions(startMs = startMs, endMs = endMs, limit = 10000)
        var expenseTotal = 0L
        var incomeTotal = 0L
        var transferTotal = 0L
        val catSum = linkedMapOf<String, Pair<Long, Int>>()
        var topTx: Transaction? = null

        for (tx in txs) {
            when (tx.type) {
                TransactionType.EXPENSE -> {
                    expenseTotal += tx.amountCents
                    val prev = catSum[tx.categoryId] ?: (0L to 0)
                    catSum[tx.categoryId] = (prev.first + tx.amountCents) to (prev.second + 1)
                    if (topTx == null || tx.amountCents > topTx.amountCents) {
                        topTx = tx
                    }
                }
                TransactionType.INCOME -> incomeTotal += tx.amountCents
                TransactionType.TRANSFER -> transferTotal += tx.amountCents
            }
        }

        val breakdowns = catSum.entries
            .sortedByDescending { it.value.first }
            .map { (catId, pair) ->
                val ratio = if (expenseTotal > 0L) pair.first.toFloat() / expenseTotal.toFloat() else 0f
                CategoryBreakdown(
                    category = Categories.byId(catId),
                    totalCents = pair.first,
                    count = pair.second,
                    ratio = ratio
                )
            }

        return PeriodSummary(
            expenseCents = expenseTotal,
            incomeCents = incomeTotal,
            transferCents = transferTotal,
            count = txs.count { it.type == TransactionType.EXPENSE },
            breakdowns = breakdowns,
            topTransaction = topTx
        )
    }

    // ---- Recurring Bills (月费/年费提醒) ----
    fun upsertRecurringBill(bill: RecurringBill): Long {
        val cv = ContentValues().apply {
            put("name", bill.name.trim())
            put("amount_cents", bill.amountCents)
            put("category_id", bill.categoryId)
            put("cycle", bill.cycle.name)
            put("due_day", bill.dueDay.coerceIn(1, 31))
            put("due_month", bill.dueMonth.coerceIn(1, 12))
            put("remind_days_before", bill.remindDaysBefore.coerceIn(0, 30))
            put("enabled", if (bill.enabled) 1 else 0)
            put("last_paid_period", bill.lastPaidPeriod)
            put("last_reminded_period", bill.lastRemindedPeriod)
            put("note", bill.note.trim())
        }
        val id = if (bill.id == 0L) {
            writableDatabase.insert("recurring_bills", null, cv)
        } else {
            writableDatabase.update("recurring_bills", cv, "id = ?", arrayOf(bill.id.toString()))
            bill.id
        }
        bumpRevision()
        return id
    }

    fun deleteRecurringBill(id: Long) {
        writableDatabase.delete("recurring_bills", "id = ?", arrayOf(id.toString()))
        bumpRevision()
    }

    fun getRecurringBills(): List<RecurringBill> {
        val list = mutableListOf<RecurringBill>()
        readableDatabase.rawQuery(
            "SELECT id, name, amount_cents, category_id, cycle, due_day, due_month, remind_days_before, enabled, last_paid_period, last_reminded_period, note FROM recurring_bills ORDER BY enabled DESC, cycle ASC, due_month ASC, due_day ASC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                val cycle = runCatching { BillCycle.valueOf(c.getString(4)) }.getOrDefault(BillCycle.MONTHLY)
                list += RecurringBill(
                    id = c.getLong(0),
                    name = c.getString(1),
                    amountCents = c.getLong(2),
                    categoryId = c.getString(3),
                    cycle = cycle,
                    dueDay = c.getInt(5),
                    dueMonth = c.getInt(6),
                    remindDaysBefore = c.getInt(7),
                    enabled = c.getInt(8) != 0,
                    lastPaidPeriod = c.getString(9),
                    lastRemindedPeriod = c.getString(10),
                    note = c.getString(11)
                )
            }
        }
        return list
    }

    // ---- Monthly Budgets (月度总预算 & 分类预算) ----
    fun upsertBudget(categoryId: String, limitCents: Long, lastAlertKey: String? = null) {
        if (limitCents <= 0L) {
            deleteBudget(categoryId)
            return
        }
        val existingAlert = lastAlertKey ?: getBudgets().firstOrNull { it.categoryId == categoryId }?.lastAlertKey.orEmpty()
        val cv = ContentValues().apply {
            put("category_id", categoryId)
            put("limit_cents", limitCents)
            put("last_alert_key", existingAlert)
        }
        writableDatabase.insertWithOnConflict("budgets", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        bumpRevision()
    }

    fun updateBudgetAlertKey(categoryId: String, alertKey: String) {
        val cv = ContentValues().apply { put("last_alert_key", alertKey) }
        writableDatabase.update("budgets", cv, "category_id = ?", arrayOf(categoryId))
    }

    fun deleteBudget(categoryId: String) {
        writableDatabase.delete("budgets", "category_id = ?", arrayOf(categoryId))
        bumpRevision()
    }

    fun getBudgets(): List<BudgetLimit> {
        val list = mutableListOf<BudgetLimit>()
        readableDatabase.rawQuery(
            "SELECT category_id, limit_cents, last_alert_key FROM budgets",
            null
        ).use { c ->
            while (c.moveToNext()) {
                list += BudgetLimit(
                    categoryId = c.getString(0),
                    limitCents = c.getLong(1),
                    lastAlertKey = c.getString(2)
                )
            }
        }
        return list
    }

    // ---- Wishlist & Anti-Impulse Savings Pool ----
    fun upsertWishlistItem(item: WishlistItem): Long {
        val now = System.currentTimeMillis()
        val cv = ContentValues().apply {
            put("name", item.name.trim())
            put("brand", item.brand.trim())
            put("priority", item.priority.level)
            put("ref_price_cents", item.refPriceCents)
            put("actual_price_cents", item.actualPriceCents)
            put("purpose", item.purpose.trim())
            put("meaning", item.meaning.trim())
            put("status", item.status.name)
            put("savings_used_cents", item.savingsUsedCents)
            put("created_at", if (item.id == 0L) now else item.createdAt)
            put("updated_at", now)
        }
        val id = if (item.id == 0L) {
            writableDatabase.insert("wishlist_items", null, cv)
        } else {
            writableDatabase.update("wishlist_items", cv, "id = ?", arrayOf(item.id.toString()))
            item.id
        }
        bumpRevision()
        return id
    }

    fun deleteWishlistItem(id: Long) {
        writableDatabase.delete("wishlist_items", "id = ?", arrayOf(id.toString()))
        bumpRevision()
    }

    fun getWishlistItems(): List<WishlistItem> {
        val list = mutableListOf<WishlistItem>()
        readableDatabase.rawQuery(
            "SELECT id, name, brand, priority, ref_price_cents, actual_price_cents, purpose, meaning, status, savings_used_cents, created_at, updated_at FROM wishlist_items ORDER BY priority DESC, updated_at DESC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                val st = runCatching { WishlistStatus.valueOf(c.getString(8)) }.getOrDefault(WishlistStatus.WANT)
                list += WishlistItem(
                    id = c.getLong(0),
                    name = c.getString(1),
                    brand = c.getString(2),
                    priority = WishlistPriority.fromLevel(c.getInt(3)),
                    refPriceCents = c.getLong(4),
                    actualPriceCents = c.getLong(5),
                    purpose = c.getString(6),
                    meaning = c.getString(7),
                    status = st,
                    savingsUsedCents = c.getLong(9),
                    createdAt = c.getLong(10),
                    updatedAt = c.getLong(11)
                )
            }
        }
        return list
    }

    // ---- Merchant learning rules ----
    fun upsertMerchantRule(keyword: String, categoryId: String) {
        val normalized = keyword.trim().lowercase(Locale.ROOT)
        if (normalized.length < 2) return
        val cv = ContentValues().apply {
            put("keyword", normalized)
            put("category_id", categoryId)
        }
        writableDatabase.insertWithOnConflict("merchant_rules", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        bumpRevision()
    }

    fun deleteMerchantRule(id: Long) {
        writableDatabase.delete("merchant_rules", "id = ?", arrayOf(id.toString()))
        bumpRevision()
    }

    /** 将分类回溯应用到历史上所有匹配该商户关键词的支出记录，返回更新条数 */
    fun applyCategoryToMatchingExpenses(keyword: String, categoryId: String): Int {
        val normalized = keyword.trim().lowercase(Locale.ROOT)
        if (normalized.length < 2) return 0
        val cv = ContentValues().apply {
            put("category_id", categoryId)
        }
        val updated = writableDatabase.update(
            "transactions",
            cv,
            "type = ? AND LOWER(merchant) LIKE ?",
            arrayOf(TransactionType.EXPENSE.name, "%$normalized%")
        )
        if (updated > 0) bumpRevision()
        return updated
    }

    fun getMerchantRules(): List<MerchantRule> {
        val list = mutableListOf<MerchantRule>()
        readableDatabase.rawQuery(
            "SELECT id, keyword, category_id FROM merchant_rules ORDER BY LENGTH(keyword) DESC, id DESC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                list += MerchantRule(
                    id = c.getLong(0),
                    keyword = c.getString(1),
                    categoryId = c.getString(2)
                )
            }
        }
        return list
    }

    // ---- Notification debug logs ----
    fun logNotification(packageName: String, title: String, text: String, status: String) {
        val cv = ContentValues().apply {
            put("timestamp", System.currentTimeMillis())
            put("package_name", packageName)
            put("title", title)
            put("text", text)
            put("status", status)
        }
        writableDatabase.insert("notification_logs", null, cv)
        writableDatabase.execSQL(
            "DELETE FROM notification_logs WHERE id NOT IN (SELECT id FROM notification_logs ORDER BY id DESC LIMIT 60)"
        )
        bumpRevision()
    }

    fun getNotificationLogs(): List<NotificationLog> {
        val list = mutableListOf<NotificationLog>()
        readableDatabase.rawQuery(
            "SELECT id, timestamp, package_name, title, text, status FROM notification_logs ORDER BY id DESC LIMIT 60",
            null
        ).use { c ->
            while (c.moveToNext()) {
                list += NotificationLog(
                    id = c.getLong(0),
                    timestamp = c.getLong(1),
                    packageName = c.getString(2),
                    title = c.getString(3),
                    text = c.getString(4),
                    status = c.getString(5)
                )
            }
        }
        return list
    }

    fun clearNotificationLogs() {
        writableDatabase.delete("notification_logs", null, null)
        bumpRevision()
    }

    // ---- Pending review queue ----
    fun hasRecentPendingReview(
        packageName: String,
        title: String,
        body: String,
        timestamp: Long,
        windowMs: Long = 180_000L
    ): Boolean {
        val start = timestamp - windowMs
        val end = timestamp + windowMs
        readableDatabase.rawQuery(
            "SELECT COUNT(1) FROM pending_reviews WHERE package_name = ? AND title = ? AND body = ? AND timestamp >= ? AND timestamp <= ?",
            arrayOf(packageName, title, body, start.toString(), end.toString())
        ).use { c ->
            return c.moveToFirst() && c.getInt(0) > 0
        }
    }

    fun insertPendingReview(item: PendingReviewItem): Long {
        val cv = ContentValues().apply {
            put("timestamp", item.timestamp)
            put("package_name", item.packageName)
            put("source_app", item.sourceApp)
            put("title", item.title)
            put("body", item.body)
            put("currency", item.currency)
            put("amount_cents", item.amountCents)
            put("raw_amount", item.rawAmount)
            put("suggested_merchant", item.suggestedMerchant)
            put("suggested_type", item.suggestedType.name)
            put("suggested_category_id", item.suggestedCategoryId)
            put("reason", item.reason)
        }
        val id = writableDatabase.insert("pending_reviews", null, cv)
        writableDatabase.execSQL(
            "DELETE FROM pending_reviews WHERE id NOT IN (SELECT id FROM pending_reviews ORDER BY timestamp DESC LIMIT 100)"
        )
        bumpRevision()
        return id
    }

    fun getPendingReviews(): List<PendingReviewItem> {
        val list = mutableListOf<PendingReviewItem>()
        readableDatabase.rawQuery(
            "SELECT id, timestamp, package_name, source_app, title, body, currency, amount_cents, raw_amount, suggested_merchant, suggested_type, suggested_category_id, reason FROM pending_reviews ORDER BY timestamp DESC LIMIT 100",
            null
        ).use { c ->
            while (c.moveToNext()) {
                val type = runCatching { TransactionType.valueOf(c.getString(10)) }.getOrDefault(TransactionType.EXPENSE)
                list += PendingReviewItem(
                    id = c.getLong(0),
                    timestamp = c.getLong(1),
                    packageName = c.getString(2),
                    sourceApp = c.getString(3),
                    title = c.getString(4),
                    body = c.getString(5),
                    currency = c.getString(6),
                    amountCents = c.getLong(7),
                    rawAmount = c.getString(8),
                    suggestedMerchant = c.getString(9),
                    suggestedType = type,
                    suggestedCategoryId = c.getString(11),
                    reason = c.getString(12)
                )
            }
        }
        return list
    }

    fun deletePendingReview(id: Long) {
        writableDatabase.delete("pending_reviews", "id = ?", arrayOf(id.toString()))
        bumpRevision()
    }

    fun clearPendingReviews() {
        writableDatabase.delete("pending_reviews", null, null)
        bumpRevision()
    }

    // ---- CSV Export ----
    fun exportCsvToFile(cacheDir: File, lang: AppLanguage = AppLanguage.EN): File {
        val exportDir = File(cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val outFile = File(exportDir, "MoneyDing_$stamp.csv")
        val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)

        val txs = getTransactions(limit = 50000)
        val sb = StringBuilder()
        sb.append('\uFEFF')
        val header = when (lang) {
            AppLanguage.ZH -> "日期时间,类型,金额(MYR),分类,商户/对象,来源,备注\n"
            AppLanguage.MS -> "Tarikh,Jenis,Jumlah(MYR),Kategori,Peniaga,Sumber,Nota\n"
            AppLanguage.EN -> "DateTime,Type,Amount(MYR),Category,Merchant,Source,Note\n"
        }
        sb.append(header)
        for (tx in txs) {
            val cols = listOf(
                dateFmt.format(Date(tx.timestamp)),
                L10n.txTypeLabel(tx.type, lang),
                String.format(Locale.US, "%.2f", tx.amount),
                L10n.categoryName(tx.categoryId, lang),
                tx.merchant,
                L10n.sourceLabel(tx.sourceApp, lang),
                tx.note
            )
            sb.append(cols.joinToString(",") { csvEscape(it) }).append('\n')
        }
        outFile.writeText(sb.toString(), Charsets.UTF_8)
        return outFile
    }

    private fun csvEscape(raw: String): String {
        val escaped = raw.replace("\"", "\"\"")
        return if (escaped.contains(',') || escaped.contains('"') || escaped.contains('\n')) {
            "\"$escaped\""
        } else {
            escaped
        }
    }
}

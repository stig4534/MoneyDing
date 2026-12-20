package com.autoledgermy.app.data

import com.autoledgermy.app.parser.BankNotificationParser
import org.json.JSONArray
import org.json.JSONObject
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.io.File
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToLong

data class CsvImportResult(
    val parsedTransactions: List<Transaction>,
    val skippedRows: Int
)

object CsvImporter {

    private val dateTimeFormats = listOf(
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
        DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss"),
        DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm"),
        DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss"),
        DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"),
        DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm:ss"),
        DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm"),
        DateTimeFormatter.ofPattern("MM/dd/yyyy HH:mm:ss"),
        DateTimeFormatter.ofPattern("MM/dd/yyyy HH:mm"),
        DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("d MMM yyyy HH:mm", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss")
    )

    private val dateOnlyFormats = listOf(
        DateTimeFormatter.ofPattern("yyyy-MM-dd"),
        DateTimeFormatter.ofPattern("yyyy/MM/dd"),
        DateTimeFormatter.ofPattern("dd/MM/yyyy"),
        DateTimeFormatter.ofPattern("dd-MM-yyyy"),
        DateTimeFormatter.ofPattern("d/M/yyyy"),
        DateTimeFormatter.ofPattern("d-M-yyyy"),
        DateTimeFormatter.ofPattern("MM/dd/yyyy"),
        DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH),
        DateTimeFormatter.ofPattern("MMM dd, yyyy", Locale.ENGLISH)
    )

    /** 自动按文件内容判断是 Excel (.xlsx) 还是纯文本 CSV */
    fun parseBytes(bytes: ByteArray, userRules: List<MerchantRule>): CsvImportResult {
        val isZipXlsx = bytes.size >= 4 &&
            bytes[0] == 0x50.toByte() &&
            bytes[1] == 0x4B.toByte()
        return if (isZipXlsx) {
            parseXlsx(bytes, userRules)
        } else {
            parseCsv(bytes.toString(Charsets.UTF_8), userRules)
        }
    }

    /** 原生解析 .xlsx（零第三方库，支持多行表头与 Excel 日期序列号） */
    fun parseXlsx(bytes: ByteArray, userRules: List<MerchantRule>): CsvImportResult {
        val entries = linkedMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory && (
                        entry.name == "xl/sharedStrings.xml" ||
                            entry.name.startsWith("xl/worksheets/sheet")
                        )
                ) {
                    entries[entry.name] = zis.readBytes()
                }
                entry = zis.nextEntry
            }
        }

        val sheetBytes = entries["xl/worksheets/sheet1.xml"]
            ?: entries.entries.firstOrNull { it.key.startsWith("xl/worksheets/sheet") }?.value
            ?: return CsvImportResult(emptyList(), 0)

        val dbf = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = false }
        val sharedStrings = mutableListOf<String>()
        entries["xl/sharedStrings.xml"]?.let { ssBytes ->
            val doc = dbf.newDocumentBuilder().parse(ByteArrayInputStream(ssBytes))
            val siNodes = doc.getElementsByTagName("si")
            for (i in 0 until siNodes.length) {
                val el = siNodes.item(i) as? Element ?: continue
                val tNodes = el.getElementsByTagName("t")
                val sb = StringBuilder()
                for (j in 0 until tNodes.length) {
                    sb.append(tNodes.item(j).textContent ?: "")
                }
                sharedStrings += sb.toString()
            }
        }

        val sheetDoc = dbf.newDocumentBuilder().parse(ByteArrayInputStream(sheetBytes))
        val rowNodes = sheetDoc.getElementsByTagName("row")
        val table = mutableListOf<List<String>>()
        for (i in 0 until rowNodes.length) {
            val rowEl = rowNodes.item(i) as? Element ?: continue
            val cellNodes = rowEl.getElementsByTagName("c")
            if (cellNodes.length == 0) continue
            val rowMap = linkedMapOf<Int, String>()
            var maxCol = -1
            for (j in 0 until cellNodes.length) {
                val cEl = cellNodes.item(j) as? Element ?: continue
                val ref = cEl.getAttribute("r")
                val colIndex = if (ref.isNotEmpty()) excelColToIndex(ref) else j
                if (colIndex > maxCol) maxCol = colIndex
                val cellType = cEl.getAttribute("t")
                val value = when (cellType) {
                    "s" -> {
                        val idx = cEl.getElementsByTagName("v").item(0)?.textContent?.trim()?.toIntOrNull()
                        if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else ""
                    }
                    "inlineStr" -> {
                        val tNodes = cEl.getElementsByTagName("t")
                        val sb = StringBuilder()
                        for (k in 0 until tNodes.length) sb.append(tNodes.item(k).textContent ?: "")
                        sb.toString()
                    }
                    else -> cEl.getElementsByTagName("v").item(0)?.textContent?.trim().orEmpty()
                }
                rowMap[colIndex] = value
            }
            if (maxCol >= 0) {
                val rowList = MutableList(maxCol + 1) { idx -> rowMap[idx].orEmpty() }
                if (rowList.any { it.isNotBlank() }) {
                    table += rowList
                }
            }
        }
        return parseTableRows(table, userRules)
    }

    private fun excelColToIndex(cellRef: String): Int {
        var acc = 0
        for (ch in cellRef) {
            if (ch in 'A'..'Z') {
                acc = acc * 26 + (ch - 'A' + 1)
            } else if (ch in 'a'..'z') {
                acc = acc * 26 + (ch - 'a' + 1)
            } else {
                break
            }
        }
        return (acc - 1).coerceAtLeast(0)
    }

    fun parseCsv(csvText: String, userRules: List<MerchantRule>): CsvImportResult {
        val cleaned = csvText.removePrefix("\uFEFF")
        val rows = parseCsvRows(cleaned).filter { row -> row.any { it.isNotBlank() } }
        return parseTableRows(rows, userRules)
    }

    private fun parseTableRows(rows: List<List<String>>, userRules: List<MerchantRule>): CsvImportResult {
        if (rows.size < 2) return CsvImportResult(emptyList(), 0)

        // 自动在前 15 行里寻找真正的表头行（适配前几行为标题/汇总行的表格）
        val scanLimit = minOf(rows.size - 1, 15)
        var headerRowIndex = -1
        var dateIdx = -1
        var timeIdx = -1
        var amountIdx = -1
        var fallbackAmountIdx = -1
        var typeIdx = -1
        var merchantIdx = -1
        var categoryIdx = -1
        var sourceIdx = -1
        var noteIdx = -1

        for (r in 0 until scanLimit) {
            val h = rows[r].map { it.trim().lowercase(Locale.ROOT) }
            val aRm = findCol(h, listOf("amount (rm)", "amount (myr)", "金额(myr)", "金额(rm)", "amount_rm"))
            val aGen = findCol(h, listOf("金额", "amount", "myr", "rm", "value", "total", "debit", "spent"))
            val d = findCol(h, listOf("日期时间", "日期", "datetime", "timestamp", "date", "tarikh"))
            val tp = findCol(h, listOf("类型", "type", "transaction type", "flow", "kind"))
            val m = findCol(h, listOf("paid to / from", "paid to", "paid from", "商户", "对象", "merchant", "description", "desc", "title", "payee", "recipient", "store", "name", "details", "item"))
            val c = findCol(h, listOf("分类", "category", "cat", "tag"))

            val hasAmt = aRm >= 0 || aGen >= 0
            val otherMatches = listOf(d, tp, m, c).count { it >= 0 }
            if (hasAmt && otherMatches >= 1) {
                headerRowIndex = r
                dateIdx = d
                timeIdx = findCol(h, listOf("时间", "time", "masa"))
                amountIdx = if (aRm >= 0) aRm else aGen
                fallbackAmountIdx = if (aRm >= 0 && aGen >= 0 && aGen != aRm) aGen else -1
                typeIdx = tp
                merchantIdx = m
                categoryIdx = c
                sourceIdx = findCol(h, listOf("来源", "source", "app", "wallet", "account", "bank", "payment method", "method"))
                noteIdx = findCol(h, listOf("备注", "note", "notes", "remark", "remarks", "memo"))
                break
            }
        }

        if (headerRowIndex < 0 || amountIdx < 0) return CsvImportResult(emptyList(), rows.size)

        val result = mutableListOf<Transaction>()
        var skipped = 0

        for (i in (headerRowIndex + 1) until rows.size) {
            val row = rows[i]
            val rawAmtPrimary = row.getOrNull(amountIdx)?.trim().orEmpty()
            val rawAmt = if (rawAmtPrimary.isNotEmpty()) rawAmtPrimary else row.getOrNull(fallbackAmountIdx)?.trim().orEmpty()
            val parsedAmt = parseAmount(rawAmt)
            if (parsedAmt == null || parsedAmt == 0.0) {
                skipped++
                continue
            }

            val rawDate = row.getOrNull(dateIdx)?.trim().orEmpty()
            val rawTime = if (timeIdx >= 0 && timeIdx != dateIdx) row.getOrNull(timeIdx)?.trim().orEmpty() else ""
            val combinedDate = listOf(rawDate, rawTime).filter { it.isNotEmpty() }.joinToString(" ")
            val timestamp = parseTimestamp(combinedDate) ?: System.currentTimeMillis()

            val rawType = row.getOrNull(typeIdx)?.trim().orEmpty()
            val rawCat = row.getOrNull(categoryIdx)?.trim().orEmpty()
            val rawMerchant = row.getOrNull(merchantIdx)?.trim().orEmpty()
            val rawNote = row.getOrNull(noteIdx)?.trim().orEmpty()
            // 当商户列为空但备注列有内容时，自动用备注补作商户名
            val merchant = when {
                rawMerchant.isNotEmpty() -> rawMerchant
                rawNote.isNotEmpty() -> rawNote
                else -> "导入账单"
            }
            val note = if (rawMerchant.isEmpty() && rawNote.isNotEmpty()) "" else rawNote
            val source = normalizeSource(row.getOrNull(sourceIdx)?.trim().orEmpty())

            val type = inferType(rawType, rawCat, parsedAmt)
            val amountCents = (abs(parsedAmt) * 100.0).roundToLong()
            if (amountCents <= 0L) {
                skipped++
                continue
            }

            val categoryId = when (type) {
                TransactionType.INCOME -> Categories.INCOME.id
                TransactionType.TRANSFER -> Categories.TRANSFER.id
                TransactionType.EXPENSE -> mapCategory(rawCat, merchant, rawNote, userRules)
            }

            result += Transaction(
                timestamp = timestamp,
                amountCents = amountCents,
                type = type,
                merchant = merchant.take(60),
                categoryId = categoryId,
                sourceApp = source,
                note = note.take(120),
                rawText = "表格导入"
            )
        }

        return CsvImportResult(result, skipped)
    }

    private fun findCol(headers: List<String>, candidates: List<String>): Int {
        for (cand in candidates) {
            val exact = headers.indexOfFirst { it == cand }
            if (exact >= 0) return exact
        }
        for (cand in candidates) {
            val partial = headers.indexOfFirst { it.contains(cand) }
            if (partial >= 0) return partial
        }
        return -1
    }

    private fun parseAmount(raw: String): Double? {
        if (raw.isBlank()) return null
        val cleaned = raw
            .replace("RM", "", ignoreCase = true)
            .replace("MYR", "", ignoreCase = true)
            .replace(",", "")
            .replace(" ", "")
            .trim()
        // Handle accounting parentheses like (12.50)
        if (cleaned.startsWith("(") && cleaned.endsWith(")")) {
            val inner = cleaned.substring(1, cleaned.length - 1).toDoubleOrNull() ?: return null
            return -inner
        }
        return cleaned.toDoubleOrNull()
    }

    private fun inferType(rawType: String, rawCat: String, signedAmt: Double): TransactionType {
        val t = "${rawType.lowercase(Locale.ROOT)} ${rawCat.lowercase(Locale.ROOT)}"
        return when {
            t.contains("transfer") || t.contains("reload") || t.contains("top up") || t.contains("top-up") || t.contains("转账") || t.contains("充值") ->
                TransactionType.TRANSFER
            t.contains("income") || t.contains("credit") || t.contains("refund") || t.contains("salary") || t.contains("收入") || t.contains("入账") ->
                TransactionType.INCOME
            t.contains("expense") || t.contains("debit") || t.contains("spent") || t.contains("支出") || t.contains("消费") ->
                TransactionType.EXPENSE
            signedAmt < 0 -> TransactionType.EXPENSE
            else -> TransactionType.EXPENSE
        }
    }

    private fun mapCategory(
        rawCat: String,
        merchant: String,
        note: String,
        userRules: List<MerchantRule>
    ): String {
        val c = rawCat.trim().lowercase(Locale.ROOT)
        if (c.isNotEmpty()) {
            // Exact Chinese match first
            Categories.all.firstOrNull { it.name.lowercase(Locale.ROOT) == c || it.id == c }?.let {
                if (!it.isIncome && !it.isTransfer) return it.id
            }
            // 合并分类 "Food & Drink" 先看商户/备注是否明显属于咖啡奶茶，否则归为餐饮美食
            if (c == "food & drink" || c == "food & drinks" || c == "food and drink") {
                val inferred = BankNotificationParser.classifyExpense(merchant, "$merchant $note", userRules)
                return if (inferred == Categories.DRINKS.id) Categories.DRINKS.id else Categories.FOOD.id
            }
            when {
                c.contains("coffee") || c.contains("beverage") || c.contains("tea") || c.contains("cafe") || c.contains("drink") || c.contains("茶") || c.contains("咖啡") ->
                    return Categories.DRINKS.id
                c.contains("food") || c.contains("dining") || c.contains("meal") || c.contains("eat") || c.contains("restaurant") || c.contains("餐") || c.contains("食") ->
                    return Categories.FOOD.id
                c.contains("grocer") || c.contains("supermarket") || c.contains("mart") || c.contains("daily") || c.contains("household") || c.contains("日用") || c.contains("百货") ->
                    return Categories.GROCERIES.id
                c.contains("transport") || c.contains("fuel") || c.contains("petrol") || c.contains("parking") || c.contains("toll") || c.contains("travel") || c.contains("commute") || c.contains("交通") ->
                    return Categories.TRANSPORT.id
                c.contains("bill") || c.contains("util") || c.contains("telco") || c.contains("internet") || c.contains("electric") || c.contains("water") || c.contains("insurance") || c.contains("subscription") || c.contains("水电") || c.contains("账单") ->
                    return Categories.BILLS.id
                c.contains("shop") || c.contains("cloth") || c.contains("fashion") || c.contains("electronic") || c.contains("gadget") || c.contains("购物") ->
                    return Categories.SHOPPING.id
                c.contains("entertain") || c.contains("movie") || c.contains("game") || c.contains("fun") || c.contains("leisure") || c.contains("sport") || c.contains("娱乐") ->
                    return Categories.ENTERTAINMENT.id
                c.contains("health") || c.contains("medical") || c.contains("clinic") || c.contains("pharmacy") || c.contains("doctor") || c.contains("医疗") ->
                    return Categories.HEALTH.id
                c.contains("hous") || c.contains("rent") || c.contains("home") || c.contains("condo") || c.contains("房租") || c.contains("居家") ->
                    return Categories.HOUSING.id
            }
        }
        return BankNotificationParser.classifyExpense(merchant, "$merchant $note $rawCat", userRules)
    }

    private fun normalizeSource(raw: String): String {
        val s = raw.lowercase(Locale.ROOT)
        return when {
            s.contains("tng") || s.contains("touch") -> "TNG"
            s.contains("maybank") || s.contains("mae") || s.contains("m2u") -> "Maybank"
            s.contains("cimb") -> "CIMB"
            s.contains("public") || s.contains("pbb") -> "Public Bank"
            s.contains("gx") -> "GXBank"
            s.contains("grab") -> "Grab"
            raw.isNotBlank() -> raw.take(20)
            else -> "CSV导入"
        }
    }

    private fun parseTimestamp(raw: String): Long? {
        val s = raw.trim()
        if (s.isEmpty()) return null
        val zone = ZoneId.systemDefault()

        // 识别 Excel 序列号日期（如 46362.0 -> 2026-12-06）
        val serial = s.toDoubleOrNull()
        if (serial != null && serial >= 25569.0 && serial <= 80000.0) {
            val wholeDays = floor(serial).toLong()
            val fracSeconds = ((serial - wholeDays) * 86400.0).roundToLong()
            val baseDate = LocalDate.of(1899, 12, 30).plusDays(wholeDays)
            val dt = if (fracSeconds > 0L) {
                baseDate.atStartOfDay().plusSeconds(fracSeconds)
            } else {
                baseDate.atTime(12, 0)
            }
            return dt.atZone(zone).toInstant().toEpochMilli()
        }

        runCatching { return Instant.parse(s).toEpochMilli() }

        for (fmt in dateTimeFormats) {
            runCatching {
                return LocalDateTime.parse(s, fmt).atZone(zone).toInstant().toEpochMilli()
            }
        }
        for (fmt in dateOnlyFormats) {
            runCatching {
                return LocalDate.parse(s, fmt).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
            }
        }
        // Try first token (date part before space)
        val firstPart = s.substringBefore(' ').trim()
        if (firstPart != s && firstPart.isNotEmpty()) {
            for (fmt in dateOnlyFormats) {
                runCatching {
                    return LocalDate.parse(firstPart, fmt).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
                }
            }
        }
        return null
    }

    internal fun parseCsvRows(input: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < input.length) {
            val ch = input[i]
            when {
                inQuotes -> {
                    if (ch == '"') {
                        if (i + 1 < input.length && input[i + 1] == '"') {
                            cell.append('"')
                            i++
                        } else {
                            inQuotes = false
                        }
                    } else {
                        cell.append(ch)
                    }
                }
                ch == '"' -> inQuotes = true
                ch == ',' -> {
                    currentRow += cell.toString()
                    cell.clear()
                }
                ch == '\r' -> {
                    // ignore CR, handle LF next or end row
                    if (i + 1 >= input.length || input[i + 1] != '\n') {
                        currentRow += cell.toString()
                        cell.clear()
                        rows += currentRow.toList()
                        currentRow.clear()
                    }
                }
                ch == '\n' -> {
                    currentRow += cell.toString()
                    cell.clear()
                    rows += currentRow.toList()
                    currentRow.clear()
                }
                else -> cell.append(ch)
            }
            i++
        }
        if (cell.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow += cell.toString()
            rows += currentRow.toList()
        }
        return rows
    }
}

data class BackupRestoreResult(
    val transactionsInserted: Int,
    val transactionsSkipped: Int,
    val rulesImported: Int,
    val billsImported: Int,
    val budgetsImported: Int,
    val wishlistImported: Int = 0
)

object JsonBackupManager {

    fun exportBackupToFile(db: LedgerDatabase, cacheDir: File): File {
        val exportDir = File(cacheDir, "exports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val outFile = File(exportDir, "AutoLedgerMY_Backup_$stamp.json")

        val root = JSONObject().apply {
            put("app", "AutoLedgerMY")
            put("version", 3)
            put("exportedAt", System.currentTimeMillis())

            val txArr = JSONArray()
            for (tx in db.getTransactions(limit = 100000)) {
                txArr.put(JSONObject().apply {
                    put("timestamp", tx.timestamp)
                    put("amountCents", tx.amountCents)
                    put("type", tx.type.name)
                    put("merchant", tx.merchant)
                    put("categoryId", tx.categoryId)
                    put("sourceApp", tx.sourceApp)
                    put("note", tx.note)
                    put("rawText", tx.rawText)
                })
            }
            put("transactions", txArr)

            val ruleArr = JSONArray()
            for (r in db.getMerchantRules()) {
                ruleArr.put(JSONObject().apply {
                    put("keyword", r.keyword)
                    put("categoryId", r.categoryId)
                })
            }
            put("merchantRules", ruleArr)

            val billArr = JSONArray()
            for (b in db.getRecurringBills()) {
                billArr.put(JSONObject().apply {
                    put("name", b.name)
                    put("amountCents", b.amountCents)
                    put("categoryId", b.categoryId)
                    put("cycle", b.cycle.name)
                    put("dueDay", b.dueDay)
                    put("dueMonth", b.dueMonth)
                    put("remindDaysBefore", b.remindDaysBefore)
                    put("enabled", b.enabled)
                    put("lastPaidPeriod", b.lastPaidPeriod)
                    put("note", b.note)
                })
            }
            put("recurringBills", billArr)

            val budgetArr = JSONArray()
            for (bg in db.getBudgets()) {
                budgetArr.put(JSONObject().apply {
                    put("categoryId", bg.categoryId)
                    put("limitCents", bg.limitCents)
                })
            }
            put("budgets", budgetArr)

            val wishArr = JSONArray()
            for (w in db.getWishlistItems()) {
                wishArr.put(JSONObject().apply {
                    put("name", w.name)
                    put("brand", w.brand)
                    put("priority", w.priority.level)
                    put("refPriceCents", w.refPriceCents)
                    put("actualPriceCents", w.actualPriceCents)
                    put("purpose", w.purpose)
                    put("meaning", w.meaning)
                    put("status", w.status.name)
                    put("savingsUsedCents", w.savingsUsedCents)
                    put("createdAt", w.createdAt)
                    put("updatedAt", w.updatedAt)
                })
            }
            put("wishlistItems", wishArr)
        }

        outFile.writeText(root.toString(2), Charsets.UTF_8)
        return outFile
    }

    fun restoreFromJson(db: LedgerDatabase, jsonText: String): BackupRestoreResult {
        val root = JSONObject(jsonText)

        val txs = mutableListOf<Transaction>()
        val txArr = root.optJSONArray("transactions") ?: JSONArray()
        for (i in 0 until txArr.length()) {
            val o = txArr.getJSONObject(i)
            val type = runCatching { TransactionType.valueOf(o.optString("type", "EXPENSE")) }
                .getOrDefault(TransactionType.EXPENSE)
            txs += Transaction(
                timestamp = o.optLong("timestamp", System.currentTimeMillis()),
                amountCents = o.optLong("amountCents", 0L),
                type = type,
                merchant = o.optString("merchant", "恢复账单"),
                categoryId = o.optString("categoryId", Categories.OTHER.id),
                sourceApp = o.optString("sourceApp", "备份恢复"),
                note = o.optString("note", ""),
                rawText = o.optString("rawText", "")
            )
        }
        val (txInserted, txSkipped) = db.insertTransactionsBatch(txs.filter { it.amountCents > 0L })

        var rulesCount = 0
        val ruleArr = root.optJSONArray("merchantRules") ?: JSONArray()
        for (i in 0 until ruleArr.length()) {
            val o = ruleArr.getJSONObject(i)
            val kw = o.optString("keyword", "")
            val cat = o.optString("categoryId", Categories.OTHER.id)
            if (kw.length >= 2) {
                db.upsertMerchantRule(kw, cat)
                rulesCount++
            }
        }

        var billsCount = 0
        val existingBillNames = db.getRecurringBills().map { "${it.name}|${it.cycle.name}" }.toMutableSet()
        val billArr = root.optJSONArray("recurringBills") ?: JSONArray()
        for (i in 0 until billArr.length()) {
            val o = billArr.getJSONObject(i)
            val name = o.optString("name", "").trim()
            val cycle = runCatching { BillCycle.valueOf(o.optString("cycle", "MONTHLY")) }
                .getOrDefault(BillCycle.MONTHLY)
            val key = "$name|${cycle.name}"
            if (name.isNotEmpty() && !existingBillNames.contains(key)) {
                db.upsertRecurringBill(
                    RecurringBill(
                        name = name,
                        amountCents = o.optLong("amountCents", 0L),
                        categoryId = o.optString("categoryId", Categories.BILLS.id),
                        cycle = cycle,
                        dueDay = o.optInt("dueDay", 1),
                        dueMonth = o.optInt("dueMonth", 1),
                        remindDaysBefore = o.optInt("remindDaysBefore", 3),
                        enabled = o.optBoolean("enabled", true),
                        lastPaidPeriod = o.optString("lastPaidPeriod", ""),
                        note = o.optString("note", "")
                    )
                )
                existingBillNames += key
                billsCount++
            }
        }

        var budgetsCount = 0
        val budgetArr = root.optJSONArray("budgets") ?: JSONArray()
        for (i in 0 until budgetArr.length()) {
            val o = budgetArr.getJSONObject(i)
            val catId = o.optString("categoryId", "")
            val limit = o.optLong("limitCents", 0L)
            if (catId.isNotEmpty() && limit > 0L) {
                db.upsertBudget(catId, limit)
                budgetsCount++
            }
        }

        var wishCount = 0
        val existingWishKeys = db.getWishlistItems().map { "${it.name}|${it.refPriceCents}|${it.status.name}" }.toMutableSet()
        val wishArr = root.optJSONArray("wishlistItems") ?: JSONArray()
        for (i in 0 until wishArr.length()) {
            val o = wishArr.getJSONObject(i)
            val name = o.optString("name", "").trim()
            val refCents = o.optLong("refPriceCents", 0L)
            val status = runCatching { WishlistStatus.valueOf(o.optString("status", "WANT")) }
                .getOrDefault(WishlistStatus.WANT)
            val key = "$name|$refCents|${status.name}"
            if (name.isNotEmpty() && refCents > 0L && !existingWishKeys.contains(key)) {
                db.upsertWishlistItem(
                    WishlistItem(
                        name = name,
                        brand = o.optString("brand", ""),
                        priority = WishlistPriority.fromLevel(o.optInt("priority", 2)),
                        refPriceCents = refCents,
                        actualPriceCents = o.optLong("actualPriceCents", 0L),
                        purpose = o.optString("purpose", ""),
                        meaning = o.optString("meaning", ""),
                        status = status,
                        savingsUsedCents = o.optLong("savingsUsedCents", 0L),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
                existingWishKeys += key
                wishCount++
            }
        }

        return BackupRestoreResult(txInserted, txSkipped, rulesCount, billsCount, budgetsCount, wishCount)
    }
}

package com.autoledgermy.app

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.autoledgermy.app.data.BillScheduleHelper
import com.autoledgermy.app.data.BudgetLimit
import com.autoledgermy.app.data.Categories
import com.autoledgermy.app.data.CsvImporter
import com.autoledgermy.app.data.DailyAllowanceCalculator
import com.autoledgermy.app.data.ImpulseSavingsCalculator
import com.autoledgermy.app.data.JsonBackupManager
import com.autoledgermy.app.data.TimeRanges
import com.autoledgermy.app.data.Transaction
import com.autoledgermy.app.data.TransactionType
import com.autoledgermy.app.data.WishlistStatus
import com.autoledgermy.app.data.formatRM
import com.autoledgermy.app.parser.BankNotificationParser
import com.autoledgermy.app.parser.ParseResult
import com.autoledgermy.app.service.BankNotificationListenerService
import com.autoledgermy.app.service.BudgetAlertChecker
import com.autoledgermy.app.service.NotificationHelper
import com.autoledgermy.app.ui.AppThemePreset
import com.autoledgermy.app.ui.AutoLedgerTheme
import com.autoledgermy.app.ui.BillsAndBudgetsScreen
import com.autoledgermy.app.ui.OverviewScreen
import com.autoledgermy.app.ui.ReportsScreen
import com.autoledgermy.app.ui.RulesAndTesterScreen
import com.autoledgermy.app.ui.SettingsScreen
import com.autoledgermy.app.ui.ThemeMode
import com.autoledgermy.app.ui.WishlistScreen
import com.autoledgermy.app.widget.LedgerWidgetProvider
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_OPEN_ADD_TX = "extra_open_add_tx"
    }

    private var permissionRefreshTick = mutableIntStateOf(0)
    private var openAddTxTick = mutableIntStateOf(0)

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* handled silently */ }

    private val importCsvLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) handleImportCsvUri(uri)
    }

    private val importJsonLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) handleImportJsonUri(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (intent?.getBooleanExtra(EXTRA_OPEN_ADD_TX, false) == true) {
            openAddTxTick.intValue += 1
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        val app = application as AutoLedgerApp

        setContent {
            var themeMode by remember { mutableStateOf(ThemeMode.fromKey(app.settings.themeMode)) }
            var themePreset by remember { mutableStateOf(AppThemePreset.fromKey(app.settings.themePreset)) }

            AutoLedgerTheme(themeMode = themeMode, themePreset = themePreset) {
                MainAppScaffold(
                    app = app,
                    refreshTick = permissionRefreshTick.intValue,
                    openAddTrigger = openAddTxTick.intValue,
                    themeMode = themeMode,
                    themePreset = themePreset,
                    onChangeThemeMode = {
                        themeMode = it
                        app.settings.themeMode = it.key
                    },
                    onChangeThemePreset = {
                        themePreset = it
                        app.settings.themePreset = it.key
                    },
                    isListenerEnabled = { isNotificationListenerEnabled() },
                    isBatteryOptimized = { isAppBatteryOptimized() },
                    onOpenListenerSettings = {
                        startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    },
                    onOpenBatterySettings = { openBatteryUnrestrictedSettings() },
                    onImportCsv = {
                        importCsvLauncher.launch(
                            arrayOf(
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                "text/csv",
                                "text/comma-separated-values",
                                "text/*",
                                "*/*"
                            )
                        )
                    },
                    onExportCsv = {
                        shareExportedFile(app.database.exportCsvToFile(cacheDir), "text/csv", "导出/分享 CSV 账单")
                    },
                    onExportJsonBackup = {
                        shareExportedFile(
                            JsonBackupManager.exportBackupToFile(app.database, cacheDir),
                            "application/json",
                            "保存/分享完整备份 (.json)"
                        )
                    },
                    onImportJsonBackup = {
                        importJsonLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(EXTRA_OPEN_ADD_TX, false)) {
            openAddTxTick.intValue += 1
        }
    }

    override fun onResume() {
        super.onResume()
        permissionRefreshTick.intValue += 1
        if (isNotificationListenerEnabled()) {
            runCatching {
                android.service.notification.NotificationListenerService.requestRebind(
                    ComponentName(this, BankNotificationListenerService::class.java)
                )
            }
        }
        LedgerWidgetProvider.refreshAll(this)
    }

    private fun handleImportCsvUri(uri: Uri) {
        val app = application as AutoLedgerApp
        runCatching {
            val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("无法读取所选文件")
            val parsed = CsvImporter.parseBytes(bytes, app.database.getMerchantRules())
            if (parsed.parsedTransactions.isEmpty()) {
                Toast.makeText(this, "未在表格中识别到有效金额记录，请确认选择的是有效的 .xlsx 或 .csv 文件", Toast.LENGTH_LONG).show()
                return
            }
            val (inserted, duplicateSkipped) = app.database.insertTransactionsBatch(parsed.parsedTransactions)
            LedgerWidgetProvider.refreshAll(this)
            Toast.makeText(
                this,
                "导入完成：新增 $inserted 条，跳过重复 $duplicateSkipped 条（忽略空/汇总行 ${parsed.skippedRows}）",
                Toast.LENGTH_LONG
            ).show()
        }.onFailure { e ->
            Toast.makeText(this, "导入失败：${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun handleImportJsonUri(uri: Uri) {
        val app = application as AutoLedgerApp
        runCatching {
            val text = contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                ?: error("无法读取备份文件")
            val res = JsonBackupManager.restoreFromJson(app.database, text)
            LedgerWidgetProvider.refreshAll(this)
            Toast.makeText(
                this,
                "备份恢复完成：账单 +${res.transactionsInserted}，清单 ${res.wishlistImported}，固定账单 ${res.billsImported}，预算 ${res.budgetsImported}",
                Toast.LENGTH_LONG
            ).show()
        }.onFailure { e ->
            Toast.makeText(this, "备份恢复失败：${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun isNotificationListenerEnabled(): Boolean {
        val cn = ComponentName(this, BankNotificationListenerService::class.java)
        val flat = Settings.Secure.getString(contentResolver, "enabled_notification_listeners") ?: return false
        return flat.contains(cn.flattenToString()) || flat.contains(packageName)
    }

    private fun isAppBatteryOptimized(): Boolean {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        return !pm.isIgnoringBatteryOptimizations(packageName)
    }

    private fun openBatteryUnrestrictedSettings() {
        runCatching {
            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivity(intent)
        }.onFailure {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }

    private fun shareExportedFile(file: File, mimeType: String, chooserTitle: String) {
        runCatching {
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, chooserTitle)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(shareIntent, chooserTitle))
        }.onFailure { e ->
            Toast.makeText(this, "导出失败：${e.message}", Toast.LENGTH_SHORT).show()
        }
    }
}

@Composable
private fun MainAppScaffold(
    app: AutoLedgerApp,
    refreshTick: Int,
    openAddTrigger: Int,
    themeMode: ThemeMode,
    themePreset: AppThemePreset,
    onChangeThemeMode: (ThemeMode) -> Unit,
    onChangeThemePreset: (AppThemePreset) -> Unit,
    isListenerEnabled: () -> Boolean,
    isBatteryOptimized: () -> Boolean,
    onOpenListenerSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onImportCsv: () -> Unit,
    onExportCsv: () -> Unit,
    onExportJsonBackup: () -> Unit,
    onImportJsonBackup: () -> Unit
) {
    val db = app.database
    val settings = app.settings
    val rev by db.revision.collectAsState()
    var tabIndex by remember { mutableIntStateOf(0) }
    var showRulesPage by remember { mutableStateOf(false) }
    var reserveBillsInDaily by remember { mutableStateOf(settings.reserveBillsInDailyBudget) }

    val listenerEnabled = remember(refreshTick) { isListenerEnabled() }
    val batteryOptimized = remember(refreshTick) { isBatteryOptimized() }

    val transactions = remember(rev) { db.getTransactions(limit = 2000) }
    val rules = remember(rev) { db.getMerchantRules() }
    val logs = remember(rev) { db.getNotificationLogs() }
    val bills = remember(rev) { db.getRecurringBills() }
    val budgets = remember(rev) { db.getBudgets() }
    val wishlistItems = remember(rev) { db.getWishlistItems() }
    val savingsSummary = remember(wishlistItems) { ImpulseSavingsCalculator.summarize(wishlistItems) }

    val today = LocalDate.now()
    val thisWeek = remember(rev) {
        val (s, e) = TimeRanges.thisWeekRange(today)
        db.summarizeRange(s, e)
    }
    val lastWeek = remember(rev) {
        val (s, e) = TimeRanges.lastWeekRange(today)
        db.summarizeRange(s, e)
    }
    val thisMonth = remember(rev) {
        val (s, e) = TimeRanges.thisMonthRange(today)
        db.summarizeRange(s, e)
    }
    val lastMonth = remember(rev) {
        val (s, e) = TimeRanges.lastMonthRange(today)
        db.summarizeRange(s, e)
    }
    val twoMonthsAgo = remember(rev) {
        val (s, e) = TimeRanges.twoMonthsAgoRange(today)
        db.summarizeRange(s, e)
    }
    val allTime = remember(rev) {
        db.summarizeRange(0L, Long.MAX_VALUE)
    }

    val totalBudget = remember(budgets) {
        budgets.firstOrNull { it.categoryId == BudgetLimit.TOTAL_BUDGET_ID }
    }

    val dailyAllowance = remember(rev, reserveBillsInDaily) {
        val (ms, me) = TimeRanges.thisMonthRange(today)
        val monthTxs = db.getTransactions(startMs = ms, endMs = me, limit = 5000)
        DailyAllowanceCalculator.calculate(
            monthlyBudgetCents = totalBudget?.limitCents,
            monthTransactions = monthTxs,
            recurringBills = bills,
            reserveUnpaidMonthlyBills = reserveBillsInDaily,
            today = today
        )
    }

    val markBillPaid: (com.autoledgermy.app.data.RecurringBill, String) -> Unit = { bill, periodKey ->
        db.upsertRecurringBill(bill.copy(lastPaidPeriod = periodKey))
        val tx = Transaction(
            timestamp = System.currentTimeMillis(),
            amountCents = bill.amountCents,
            type = TransactionType.EXPENSE,
            merchant = bill.name,
            categoryId = bill.categoryId,
            sourceApp = "固定账单",
            note = "${bill.cycle.label}账单已付 ($periodKey)" + if (bill.note.isNotBlank()) " · ${bill.note}" else ""
        )
        db.insertTransaction(tx)
        BudgetAlertChecker.checkAfterExpense(app, db, tx.categoryId)
        LedgerWidgetProvider.refreshAll(app)
        Toast.makeText(app, "已标记「${bill.name}」本期已付并记入账单", Toast.LENGTH_SHORT).show()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp
            ) {
                NavigationBarItem(
                    selected = tabIndex == 0 && !showRulesPage,
                    onClick = { showRulesPage = false; tabIndex = 0 },
                    icon = { Icon(Icons.Default.Home, contentDescription = "账本") },
                    label = { Text("账本") }
                )
                NavigationBarItem(
                    selected = tabIndex == 1 && !showRulesPage,
                    onClick = { showRulesPage = false; tabIndex = 1 },
                    icon = { Icon(Icons.Default.BarChart, contentDescription = "统计") },
                    label = { Text("统计") }
                )
                NavigationBarItem(
                    selected = tabIndex == 2 && !showRulesPage,
                    onClick = { showRulesPage = false; tabIndex = 2 },
                    icon = { Icon(Icons.Default.Checklist, contentDescription = "清单") },
                    label = { Text("清单") }
                )
                NavigationBarItem(
                    selected = tabIndex == 3 && !showRulesPage,
                    onClick = { showRulesPage = false; tabIndex = 3 },
                    icon = { Icon(Icons.Default.EventRepeat, contentDescription = "提醒") },
                    label = { Text("提醒") }
                )
                NavigationBarItem(
                    selected = tabIndex == 4 || showRulesPage,
                    onClick = { showRulesPage = false; tabIndex = 4 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = "设置") },
                    label = { Text("设置") }
                )
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
            if (showRulesPage) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { showRulesPage = false }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回设置")
                        }
                        Text("返回设置", fontWeight = FontWeight.SemiBold)
                    }
                    RulesAndTesterScreen(
                        rules = rules,
                        onAddRule = { kw, catId ->
                            db.upsertMerchantRule(kw, catId)
                            val updated = db.applyCategoryToMatchingExpenses(kw, catId)
                            Toast.makeText(
                                app,
                                if (updated > 0) "已保存规则，并同步更新了 $updated 笔历史账单" else "已保存商户分类规则",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        onDeleteRule = { id -> db.deleteMerchantRule(id) },
                        onSimulateNotification = { pkg, sourceName, title, text ->
                            when (val parsed = BankNotificationParser.parse(pkg, sourceName, title, text, db.getMerchantRules())) {
                                is ParseResult.Ignored -> {
                                    db.logNotification(pkg, title, text, "测试忽略：${parsed.reason}")
                                    "已拦截忽略：${parsed.reason}"
                                }
                                is ParseResult.Success -> {
                                    val p = parsed.tx
                                    val tx = Transaction(
                                        timestamp = System.currentTimeMillis(),
                                        amountCents = p.amountCents,
                                        type = p.type,
                                        merchant = p.merchant,
                                        categoryId = p.categoryId,
                                        sourceApp = sourceName,
                                        rawText = "$title | $text"
                                    )
                                    val id = db.insertTransaction(tx)
                                    db.logNotification(pkg, title, text, "已入账(测试)：${tx.category.name} ${formatRM(tx.amountCents)}")
                                    if (settings.notifyOnAutoCapture) {
                                        NotificationHelper.showCaptureNotification(app, tx.copy(id = id))
                                    }
                                    if (tx.type == TransactionType.EXPENSE) {
                                        BudgetAlertChecker.checkAfterExpense(app, db, tx.categoryId)
                                    }
                                    LedgerWidgetProvider.refreshAll(app)
                                    "解析成功并已入账：${tx.category.emoji} ${tx.category.name} · ${formatRM(tx.amountCents)} · ${tx.merchant}（类型：${tx.type.label}）"
                                }
                            }
                        }
                    )
                }
            } else when (tabIndex) {
                0 -> OverviewScreen(
                    transactions = transactions,
                    dailyAllowance = dailyAllowance,
                    thisMonth = thisMonth,
                    lastMonth = lastMonth,
                    thisWeek = thisWeek,
                    lastWeek = lastWeek,
                    totalBudget = totalBudget,
                    upcomingBills = bills,
                    listenerEnabled = listenerEnabled,
                    batteryOptimized = batteryOptimized,
                    openAddTrigger = openAddTrigger,
                    onOpenListenerSettings = onOpenListenerSettings,
                    onOpenBatterySettings = onOpenBatterySettings,
                    onGoToBudgets = { tabIndex = 3 },
                    onMarkBillPaid = markBillPaid,
                    onSaveTransaction = { tx, learnRule ->
                        if (tx.id == 0L) db.insertTransaction(tx) else db.updateTransaction(tx)
                        if (learnRule && tx.merchant.isNotBlank() && tx.merchant != "手动记账") {
                            db.upsertMerchantRule(tx.merchant, tx.categoryId)
                            val updated = db.applyCategoryToMatchingExpenses(tx.merchant, tx.categoryId)
                            if (updated > 1) {
                                Toast.makeText(app, "已记住「${tx.merchant}」，并同步更新了 $updated 笔历史记录", Toast.LENGTH_SHORT).show()
                            }
                        }
                        if (tx.type == TransactionType.EXPENSE) {
                            BudgetAlertChecker.checkAfterExpense(app, db, tx.categoryId)
                        }
                        LedgerWidgetProvider.refreshAll(app)
                    },
                    onDeleteTransaction = { id ->
                        db.deleteTransaction(id)
                        LedgerWidgetProvider.refreshAll(app)
                    }
                )

                1 -> ReportsScreen(
                    allTransactions = transactions,
                    thisWeek = thisWeek,
                    lastWeek = lastWeek,
                    thisMonth = thisMonth,
                    lastMonth = lastMonth,
                    twoMonthsAgo = twoMonthsAgo,
                    allTime = allTime
                )

                2 -> WishlistScreen(
                    items = wishlistItems,
                    savings = savingsSummary,
                    onSaveItem = { item -> db.upsertWishlistItem(item) },
                    onDeleteItem = { id -> db.deleteWishlistItem(id) },
                    onSkipAndSave = { item ->
                        db.upsertWishlistItem(
                            item.copy(
                                status = WishlistStatus.SKIPPED_SAVED,
                                savingsUsedCents = 0L
                            )
                        )
                        Toast.makeText(
                            app,
                            "克制住了！已将「${item.name}」的 ${formatRM(item.refPriceCents)} 存入反冲动省钱罐",
                            Toast.LENGTH_LONG
                        ).show()
                    },
                    onRestoreToWant = { item ->
                        db.upsertWishlistItem(
                            item.copy(
                                status = WishlistStatus.WANT,
                                savingsUsedCents = 0L
                            )
                        )
                        Toast.makeText(app, "已移回待买清单", Toast.LENGTH_SHORT).show()
                    },
                    onConfirmPurchase = { item, actualCents, usedSavingsCents, recordExpense ->
                        db.upsertWishlistItem(
                            item.copy(
                                status = WishlistStatus.BOUGHT,
                                actualPriceCents = actualCents,
                                savingsUsedCents = usedSavingsCents
                            )
                        )
                        if (recordExpense) {
                            val noteParts = mutableListOf<String>()
                            if (item.brand.isNotBlank()) noteParts += item.brand
                            if (usedSavingsCents > 0L) noteParts += "愿望金抵扣 ${formatRM(usedSavingsCents)}"
                            val tx = Transaction(
                                timestamp = System.currentTimeMillis(),
                                amountCents = actualCents,
                                type = TransactionType.EXPENSE,
                                merchant = item.name,
                                categoryId = Categories.SHOPPING.id,
                                sourceApp = "想买清单",
                                note = noteParts.joinToString(" · ")
                            )
                            db.insertTransaction(tx)
                            BudgetAlertChecker.checkAfterExpense(app, db, tx.categoryId)
                            LedgerWidgetProvider.refreshAll(app)
                        }
                        val msg = if (usedSavingsCents > 0L) {
                            "已购买「${item.name}」，动用省钱罐 ${formatRM(usedSavingsCents)}"
                        } else {
                            "已标记购买「${item.name}」"
                        }
                        Toast.makeText(app, msg, Toast.LENGTH_SHORT).show()
                    }
                )

                3 -> BillsAndBudgetsScreen(
                    bills = bills,
                    budgets = budgets,
                    thisMonth = thisMonth,
                    reserveBillsInDailyBudget = reserveBillsInDaily,
                    onToggleReserveBills = {
                        reserveBillsInDaily = it
                        settings.reserveBillsInDailyBudget = it
                        LedgerWidgetProvider.refreshAll(app)
                    },
                    onSaveBill = { bill ->
                        db.upsertRecurringBill(bill)
                        LedgerWidgetProvider.refreshAll(app)
                    },
                    onDeleteBill = { id ->
                        db.deleteRecurringBill(id)
                        LedgerWidgetProvider.refreshAll(app)
                    },
                    onMarkBillPaid = markBillPaid,
                    onPreviewBillReminder = { bill ->
                        val info = BillScheduleHelper.evaluate(bill, today)
                        NotificationHelper.showBillReminderNotification(
                            context = app,
                            billId = bill.id,
                            billName = bill.name,
                            amountCents = bill.amountCents,
                            cycleLabel = bill.cycle.label,
                            daysUntilDue = info.daysUntilDue,
                            dueDateText = info.nextDueDate.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
                        )
                        Toast.makeText(app, "已发送「${bill.name}」到期提醒通知，请下拉通知栏查看", Toast.LENGTH_SHORT).show()
                    },
                    onSaveBudget = { catId, limitCents ->
                        db.upsertBudget(catId, limitCents)
                        LedgerWidgetProvider.refreshAll(app)
                    },
                    onDeleteBudget = { catId ->
                        db.deleteBudget(catId)
                        LedgerWidgetProvider.refreshAll(app)
                    }
                )

                4 -> SettingsScreen(
                    settings = settings,
                    logs = logs,
                    rulesCount = rules.size,
                    themeMode = themeMode,
                    themePreset = themePreset,
                    onOpenRulesAndTester = { showRulesPage = true },
                    onChangeThemeMode = onChangeThemeMode,
                    onChangeThemePreset = onChangeThemePreset,
                    onOpenListenerSettings = onOpenListenerSettings,
                    onOpenBatterySettings = onOpenBatterySettings,
                    onTriggerWeeklyPreview = {
                        NotificationHelper.showWeeklyReportNotification(app, thisWeek, lastWeek)
                        Toast.makeText(app, "已发送本周消费报告通知，请下拉通知栏查看", Toast.LENGTH_SHORT).show()
                    },
                    onTriggerMonthlyPreview = {
                        val prevMonth = today.minusMonths(1)
                        val hasLastMonth = lastMonth.count > 0
                        val target = if (hasLastMonth) lastMonth else thisMonth
                        val baseline = if (hasLastMonth) twoMonthsAgo else lastMonth
                        val label = if (hasLastMonth) "${prevMonth.monthValue}月（上月）" else "${today.monthValue}月（本月预览）"
                        NotificationHelper.showMonthlyReportNotification(app, label, target, baseline)
                        Toast.makeText(app, "已发送月度消费总结通知，请下拉通知栏查看", Toast.LENGTH_SHORT).show()
                    },
                    onImportCsv = onImportCsv,
                    onExportCsv = onExportCsv,
                    onExportJsonBackup = onExportJsonBackup,
                    onImportJsonBackup = onImportJsonBackup,
                    onClearLogs = { db.clearNotificationLogs() }
                )
            }
        }
    }
}

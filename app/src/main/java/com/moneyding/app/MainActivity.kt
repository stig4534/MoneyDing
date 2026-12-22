package com.moneyding.app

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
import android.service.notification.NotificationListenerService
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.moneyding.app.data.AppLanguage
import com.moneyding.app.data.BillScheduleHelper
import com.moneyding.app.data.BudgetLimit
import com.moneyding.app.data.Categories
import com.moneyding.app.data.CsvImporter
import com.moneyding.app.data.DailyAllowanceCalculator
import com.moneyding.app.data.ImpulseSavingsCalculator
import com.moneyding.app.data.JsonBackupManager
import com.moneyding.app.data.L10n
import com.moneyding.app.data.LocalAppLang
import com.moneyding.app.data.PendingReviewItem
import com.moneyding.app.data.TimeRanges
import com.moneyding.app.data.Transaction
import com.moneyding.app.data.TransactionType
import com.moneyding.app.data.WishlistStatus
import com.moneyding.app.data.formatRM
import com.moneyding.app.data.tr
import com.moneyding.app.data.trLang
import com.moneyding.app.parser.BankNotificationParser
import com.moneyding.app.parser.ParseResult
import com.moneyding.app.service.BankNotificationListenerService
import com.moneyding.app.service.BudgetAlertChecker
import com.moneyding.app.service.NotificationHelper
import com.moneyding.app.ui.AppThemePreset
import com.moneyding.app.ui.MoneyDingTheme
import com.moneyding.app.ui.BillsAndBudgetsScreen
import com.moneyding.app.ui.MarkBillPaidDialog
import com.moneyding.app.ui.OnboardingScreen
import com.moneyding.app.ui.OverviewScreen
import com.moneyding.app.ui.ReportsScreen
import com.moneyding.app.ui.ReviewQueueDialog
import com.moneyding.app.ui.RulesAndTesterScreen
import com.moneyding.app.ui.SettingsScreen
import com.moneyding.app.ui.ThemeMode
import com.moneyding.app.ui.TransactionEditorDialog
import com.moneyding.app.ui.WishlistScreen
import com.moneyding.app.util.AutoStartHelper
import com.moneyding.app.widget.LedgerWidgetProvider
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

        val app = application as MoneyDingApp

        setContent {
            var appLanguage by remember { mutableStateOf(AppLanguage.fromCode(app.settings.appLanguage)) }
            var themeMode by remember { mutableStateOf(ThemeMode.fromKey(app.settings.themeMode)) }
            var themePreset by remember { mutableStateOf(AppThemePreset.fromKey(app.settings.themePreset)) }

            CompositionLocalProvider(LocalAppLang provides appLanguage) {
                MoneyDingTheme(themeMode = themeMode, themePreset = themePreset) {
                    MainAppScaffold(
                        app = app,
                        refreshTick = permissionRefreshTick.intValue,
                        openAddTrigger = openAddTxTick.intValue,
                        appLanguage = appLanguage,
                        themeMode = themeMode,
                        themePreset = themePreset,
                        onChangeLanguage = {
                            appLanguage = it
                            app.settings.appLanguage = it.code
                            NotificationHelper.ensureChannels(this)
                            LedgerWidgetProvider.refreshAll(this)
                        },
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
                        onOpenListenerSettings = { AutoStartHelper.openNotificationListenerSettings(this) },
                        onOpenBatterySettings = { AutoStartHelper.openBatteryUnrestrictedSettings(this) },
                        onOpenAutoStartSettings = { AutoStartHelper.openAutoStartSettings(this) },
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
                            shareExportedFile(app.database.exportCsvToFile(cacheDir, appLanguage), "text/csv", "MoneyDing CSV")
                        },
                        onExportJsonBackup = {
                            shareExportedFile(
                                JsonBackupManager.exportBackupToFile(app.database, cacheDir),
                                "application/json",
                                "MoneyDing Backup (.json)"
                            )
                        },
                        onImportJsonBackup = {
                            importJsonLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
                        }
                    )
                }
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
                NotificationListenerService.requestRebind(
                    ComponentName(this, BankNotificationListenerService::class.java)
                )
            }
        }
        LedgerWidgetProvider.refreshAll(this)
    }

    private fun handleImportCsvUri(uri: Uri) {
        val app = application as MoneyDingApp
        val lang = AppLanguage.fromCode(app.settings.appLanguage)
        runCatching {
            val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("Cannot read file")
            val parsed = CsvImporter.parseBytes(bytes, app.database.getMerchantRules())
            if (parsed.parsedTransactions.isEmpty()) {
                Toast.makeText(
                    this,
                    trLang(lang, "No valid amount found in file", "未识别到有效金额记录", "Tiada jumlah sah ditemui"),
                    Toast.LENGTH_LONG
                ).show()
                return
            }
            val (inserted, dupSkipped) = app.database.insertTransactionsBatch(parsed.parsedTransactions)
            LedgerWidgetProvider.refreshAll(this)
            Toast.makeText(
                this,
                trLang(
                    lang,
                    "Imported: +$inserted, skipped dup: $dupSkipped",
                    "导入完成：新增 $inserted 条，跳过重复 $dupSkipped 条",
                    "Diimport: +$inserted, pendua dilangkau: $dupSkipped"
                ),
                Toast.LENGTH_LONG
            ).show()
        }.onFailure { e ->
            Toast.makeText(this, "Import error: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun handleImportJsonUri(uri: Uri) {
        val app = application as MoneyDingApp
        val lang = AppLanguage.fromCode(app.settings.appLanguage)
        runCatching {
            val text = contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                ?: error("Cannot read backup")
            val res = JsonBackupManager.restoreFromJson(app.database, text)
            LedgerWidgetProvider.refreshAll(this)
            Toast.makeText(
                this,
                trLang(
                    lang,
                    "Restored: +${res.transactionsInserted} tx, ${res.wishlistImported} wishlist, ${res.billsImported} bills",
                    "恢复完成：账单 +${res.transactionsInserted}，清单 ${res.wishlistImported}，固定账单 ${res.billsImported}",
                    "Dipulih: +${res.transactionsInserted} rekod, ${res.wishlistImported} hajat, ${res.billsImported} bil"
                ),
                Toast.LENGTH_LONG
            ).show()
        }.onFailure { e ->
            Toast.makeText(this, "Restore error: ${e.message}", Toast.LENGTH_LONG).show()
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
            Toast.makeText(this, "Export error: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }
}

@Composable
private fun MainAppScaffold(
    app: MoneyDingApp,
    refreshTick: Int,
    openAddTrigger: Int,
    appLanguage: AppLanguage,
    themeMode: ThemeMode,
    themePreset: AppThemePreset,
    onChangeLanguage: (AppLanguage) -> Unit,
    onChangeThemeMode: (ThemeMode) -> Unit,
    onChangeThemePreset: (AppThemePreset) -> Unit,
    isListenerEnabled: () -> Boolean,
    isBatteryOptimized: () -> Boolean,
    onOpenListenerSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenAutoStartSettings: () -> Unit,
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

    var autostartOpened by remember { mutableStateOf(settings.autostartOpened) }
    var lastBackPressMs by remember { mutableStateOf(0L) }
    var pendingBillToMark by remember { mutableStateOf<Pair<com.moneyding.app.data.RecurringBill, String>?>(null) }

    var showOnboarding by remember {
        mutableStateOf(!settings.onboardingDone && !listenerEnabled && transactions.isEmpty())
    }

    if (showOnboarding) {
        BackHandler {
            if (settings.onboardingDone) {
                showOnboarding = false
            } else {
                val now = System.currentTimeMillis()
                if (now - lastBackPressMs < 2000L) {
                    settings.onboardingDone = true
                    showOnboarding = false
                } else {
                    lastBackPressMs = now
                    Toast.makeText(
                        app,
                        trLang(appLanguage, "Press back again to continue", "再按一次跳过引导", "Tekan lagi untuk teruskan"),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
        OnboardingScreen(
            appLanguage = appLanguage,
            listenerEnabled = listenerEnabled,
            batteryOptimized = batteryOptimized,
            autostartOpened = autostartOpened,
            onChangeLanguage = onChangeLanguage,
            onOpenListenerSettings = onOpenListenerSettings,
            onOpenBatterySettings = onOpenBatterySettings,
            onOpenAutoStartSettings = {
                autostartOpened = true
                settings.autostartOpened = true
                onOpenAutoStartSettings()
            },
            onFinish = {
                settings.onboardingDone = true
                showOnboarding = false
            }
        )
        return
    }
    val rules = remember(rev) { db.getMerchantRules() }
    val logs = remember(rev) { db.getNotificationLogs() }
    val pendingReviews = remember(rev) { db.getPendingReviews() }
    var showReviewDialog by remember { mutableStateOf(false) }
    var loggingReviewItem by remember { mutableStateOf<PendingReviewItem?>(null) }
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

    val activity = androidx.compose.ui.platform.LocalContext.current as? ComponentActivity
    BackHandler {
        when {
            showReviewDialog -> showReviewDialog = false
            loggingReviewItem != null -> loggingReviewItem = null
            pendingBillToMark != null -> pendingBillToMark = null
            showRulesPage -> showRulesPage = false
            tabIndex != 0 -> tabIndex = 0
            else -> {
                val now = System.currentTimeMillis()
                if (now - lastBackPressMs < 2000L) {
                    activity?.finish()
                } else {
                    lastBackPressMs = now
                    Toast.makeText(
                        app,
                        trLang(appLanguage, "Press back again to exit", "再按一次退出", "Tekan sekali lagi untuk keluar"),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    val markBillPaid: (com.moneyding.app.data.RecurringBill, String) -> Unit = { bill, periodKey ->
        pendingBillToMark = bill to periodKey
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
                    icon = { Icon(Icons.Default.Home, contentDescription = null) },
                    label = { Text(tr("Ledger", "账本", "Lejar"), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) }
                )
                NavigationBarItem(
                    selected = tabIndex == 1 && !showRulesPage,
                    onClick = { showRulesPage = false; tabIndex = 1 },
                    icon = { Icon(Icons.Default.BarChart, contentDescription = null) },
                    label = { Text(tr("Stats", "统计", "Statistik"), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) }
                )
                NavigationBarItem(
                    selected = tabIndex == 2 && !showRulesPage,
                    onClick = { showRulesPage = false; tabIndex = 2 },
                    icon = { Icon(Icons.Default.Checklist, contentDescription = null) },
                    label = { Text(tr("Wishlist", "清单", "Hajat"), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) }
                )
                NavigationBarItem(
                    selected = tabIndex == 3 && !showRulesPage,
                    onClick = { showRulesPage = false; tabIndex = 3 },
                    icon = { Icon(Icons.Default.EventRepeat, contentDescription = null) },
                    label = { Text(tr("Bills", "提醒", "Bil"), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) }
                )
                NavigationBarItem(
                    selected = tabIndex == 4 || showRulesPage,
                    onClick = { showRulesPage = false; tabIndex = 4 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                    label = { Text(tr("Settings", "设置", "Tetapan"), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) }
                )
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
            val saveTxHandler: (Transaction, Boolean) -> Unit = { tx, learnRule ->
                if (tx.id == 0L) db.insertTransaction(tx) else db.updateTransaction(tx)
                if (learnRule && tx.merchant.isNotBlank() && tx.merchant != "Manual" && tx.merchant != "手动记账") {
                    db.upsertMerchantRule(tx.merchant, tx.categoryId)
                    val updated = db.applyCategoryToMatchingExpenses(tx.merchant, tx.categoryId)
                    if (updated > 1) {
                        Toast.makeText(
                            app,
                            trLang(appLanguage, "Synced $updated past records", "已同步更新 $updated 笔历史记录", "$updated rekod lalu dikemas kini"),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
                if (tx.type == TransactionType.EXPENSE) {
                    BudgetAlertChecker.checkAfterExpense(app, db, tx.categoryId)
                }
                LedgerWidgetProvider.refreshAll(app)
            }
            val deleteTxHandler: (Long) -> Unit = { id ->
                db.deleteTransaction(id)
                LedgerWidgetProvider.refreshAll(app)
            }

            if (showRulesPage) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { showRulesPage = false }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("Back", "返回", "Kembali"))
                        }
                        Text(tr("Settings", "返回设置", "Tetapan"), fontWeight = FontWeight.SemiBold)
                    }
                    RulesAndTesterScreen(
                        rules = rules,
                        onAddRule = { kw, catId ->
                            db.upsertMerchantRule(kw, catId)
                            val updated = db.applyCategoryToMatchingExpenses(kw, catId)
                            Toast.makeText(
                                app,
                                if (updated > 0) {
                                    trLang(appLanguage, "Rule saved · synced $updated past records", "已保存并同步 $updated 笔历史账单", "Disimpan · $updated rekod dikemas kini")
                                } else {
                                    trLang(appLanguage, "Rule saved", "已保存规则", "Peraturan disimpan")
                                },
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        onDeleteRule = { id -> db.deleteMerchantRule(id) },
                        onSimulateNotification = { pkg, sourceName, title, text ->
                            when (val parsed = BankNotificationParser.parse(pkg, sourceName, title, text, db.getMerchantRules(), settings.ownerFullName)) {
                                is ParseResult.Ignored -> {
                                    db.logNotification(pkg, title, text, "Test ignored: ${parsed.reason}")
                                    "Ignored: ${parsed.reason}"
                                }
                                is ParseResult.NeedsReview -> {
                                    db.insertPendingReview(parsed.item)
                                    db.logNotification(pkg, title, text, "Test review: ${parsed.item.reason}")
                                    "To review: ${parsed.item.reason}"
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
                                        note = p.note,
                                        rawText = "$title | $text"
                                    )
                                    val id = db.insertTransaction(tx)
                                    db.logNotification(pkg, title, text, "Test logged: ${L10n.categoryName(tx.categoryId, appLanguage)} ${formatRM(tx.amountCents)}")
                                    if (settings.notifyOnAutoCapture) {
                                        NotificationHelper.showCaptureNotification(app, tx.copy(id = id))
                                    }
                                    if (tx.type == TransactionType.EXPENSE) {
                                        BudgetAlertChecker.checkAfterExpense(app, db, tx.categoryId)
                                    }
                                    LedgerWidgetProvider.refreshAll(app)
                                    "${tx.category.emoji} ${L10n.categoryName(tx.categoryId, appLanguage)} · ${formatRM(tx.amountCents)} · ${tx.merchant}"
                                }
                            }
                        }
                    )
                }
            } else when (tabIndex) {
                0 -> OverviewScreen(
                    transactions = transactions,
                    pendingReviews = pendingReviews,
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
                    onOpenAutoStartSettings = onOpenAutoStartSettings,
                    onGoToBudgets = { tabIndex = 3 },
                    onMarkBillPaid = markBillPaid,
                    onOpenReviewQueue = { showReviewDialog = true },
                    onSaveTransaction = saveTxHandler,
                    onDeleteTransaction = deleteTxHandler
                )

                1 -> ReportsScreen(
                    allTransactions = transactions,
                    thisWeek = thisWeek,
                    lastWeek = lastWeek,
                    thisMonth = thisMonth,
                    lastMonth = lastMonth,
                    twoMonthsAgo = twoMonthsAgo,
                    allTime = allTime,
                    onSaveTransaction = saveTxHandler,
                    onDeleteTransaction = deleteTxHandler
                )

                2 -> WishlistScreen(
                    items = wishlistItems,
                    savings = savingsSummary,
                    onSaveItem = { item -> db.upsertWishlistItem(item) },
                    onDeleteItem = { id -> db.deleteWishlistItem(id) },
                    onSkipAndSave = { item ->
                        db.upsertWishlistItem(item.copy(status = WishlistStatus.SKIPPED_SAVED, savingsUsedCents = 0L))
                        Toast.makeText(
                            app,
                            trLang(appLanguage, "Saved ${formatRM(item.refPriceCents)} to pool", "已省下 ${formatRM(item.refPriceCents)} 存入省钱罐", "Disimpan ${formatRM(item.refPriceCents)}"),
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    onRestoreToWant = { item ->
                        db.upsertWishlistItem(item.copy(status = WishlistStatus.WANT, savingsUsedCents = 0L))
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
                            if (usedSavingsCents > 0L) noteParts += "Pool -${formatRM(usedSavingsCents)}"
                            val tx = Transaction(
                                timestamp = System.currentTimeMillis(),
                                amountCents = actualCents,
                                type = TransactionType.EXPENSE,
                                merchant = item.name,
                                categoryId = Categories.SHOPPING.id,
                                sourceApp = "Wishlist",
                                note = noteParts.joinToString(" · ")
                            )
                            db.insertTransaction(tx)
                            BudgetAlertChecker.checkAfterExpense(app, db, tx.categoryId)
                            LedgerWidgetProvider.refreshAll(app)
                        }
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
                            cycleLabel = L10n.cycleLabel(bill.cycle, appLanguage),
                            daysUntilDue = info.daysUntilDue,
                            dueDateText = info.nextDueDate.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
                        )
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
                    pendingReviewsCount = pendingReviews.size,
                    rulesCount = rules.size,
                    appLanguage = appLanguage,
                    themeMode = themeMode,
                    themePreset = themePreset,
                    onChangeLanguage = onChangeLanguage,
                    onOpenRulesAndTester = { showRulesPage = true },
                    onOpenReviewQueue = { showReviewDialog = true },
                    onChangeThemeMode = onChangeThemeMode,
                    onChangeThemePreset = onChangeThemePreset,
                    onOpenListenerSettings = onOpenListenerSettings,
                    onOpenBatterySettings = onOpenBatterySettings,
                    onOpenAutoStartSettings = onOpenAutoStartSettings,
                    onOpenOnboarding = { showOnboarding = true },
                    onTriggerWeeklyPreview = {
                        NotificationHelper.showWeeklyReportNotification(app, thisWeek, lastWeek)
                    },
                    onTriggerMonthlyPreview = {
                        val prevMonth = today.minusMonths(1)
                        val hasLastMonth = lastMonth.count > 0
                        val target = if (hasLastMonth) lastMonth else thisMonth
                        val baseline = if (hasLastMonth) twoMonthsAgo else lastMonth
                        val label = if (hasLastMonth) {
                            "${prevMonth.year}-${"%02d".format(prevMonth.monthValue)}"
                        } else {
                            "${today.year}-${"%02d".format(today.monthValue)}"
                        }
                        NotificationHelper.showMonthlyReportNotification(app, label, target, baseline)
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

    if (showReviewDialog) {
        ReviewQueueDialog(
            items = pendingReviews,
            onDismissDialog = { showReviewDialog = false },
            onSelectToLog = { item ->
                showReviewDialog = false
                loggingReviewItem = item
            },
            onDismissItem = { id -> db.deletePendingReview(id) },
            onClearAll = {
                db.clearPendingReviews()
                showReviewDialog = false
            }
        )
    }

    loggingReviewItem?.let { item ->
        val rawCombined = listOf(item.title, item.body).filter { it.isNotBlank() }.joinToString(" | ")
        val prefillNote = if (item.currency != "MYR" && item.rawAmount.isNotBlank()) item.rawAmount else ""
        TransactionEditorDialog(
            initial = Transaction(
                id = 0L,
                timestamp = item.timestamp,
                amountCents = item.amountCents,
                type = item.suggestedType,
                merchant = item.suggestedMerchant,
                categoryId = item.suggestedCategoryId,
                sourceApp = item.sourceApp,
                note = prefillNote,
                rawText = rawCombined
            ),
            onDismiss = {
                loggingReviewItem = null
                if (pendingReviews.isNotEmpty()) showReviewDialog = true
            },
            onSave = { tx, learnRule ->
                db.insertTransaction(tx)
                db.deletePendingReview(item.id)
                if (learnRule && tx.merchant.isNotBlank() && tx.merchant != "Manual") {
                    db.upsertMerchantRule(tx.merchant, tx.categoryId)
                    db.applyCategoryToMatchingExpenses(tx.merchant, tx.categoryId)
                }
                if (tx.type == TransactionType.EXPENSE) {
                    BudgetAlertChecker.checkAfterExpense(app, db, tx.categoryId)
                }
                LedgerWidgetProvider.refreshAll(app)
                loggingReviewItem = null
            },
            onDelete = {
                db.deletePendingReview(item.id)
                loggingReviewItem = null
            }
        )
    }

    pendingBillToMark?.let { (bill, periodKey) ->
        val recentExpenses = remember(transactions) {
            transactions.filter { it.type == TransactionType.EXPENSE }.take(60)
        }
        MarkBillPaidDialog(
            bill = bill,
            periodKey = periodKey,
            recentExpenses = recentExpenses,
            onDismiss = { pendingBillToMark = null },
            onMarkPaidOnly = {
                db.upsertRecurringBill(bill.copy(lastPaidPeriod = periodKey))
                LedgerWidgetProvider.refreshAll(app)
                pendingBillToMark = null
                Toast.makeText(
                    app,
                    trLang(appLanguage, "Marked paid: ${bill.name}", "已标已付（未新建账单）：${bill.name}", "Ditanda bayar: ${bill.name}"),
                    Toast.LENGTH_SHORT
                ).show()
            },
            onLinkTransaction = { tx ->
                db.upsertRecurringBill(bill.copy(lastPaidPeriod = periodKey))
                val mergedNote = listOf(tx.note.trim(), bill.name)
                    .filter { it.isNotBlank() }
                    .distinct()
                    .joinToString(" · ")
                db.updateTransaction(tx.copy(note = mergedNote))
                LedgerWidgetProvider.refreshAll(app)
                pendingBillToMark = null
                Toast.makeText(
                    app,
                    trLang(appLanguage, "Linked & paid: ${bill.name}", "已关联并标已付：${bill.name}", "Dipaut & bayar: ${bill.name}"),
                    Toast.LENGTH_SHORT
                ).show()
            },
            onCreateNewExpense = {
                db.upsertRecurringBill(bill.copy(lastPaidPeriod = periodKey))
                val tx = Transaction(
                    timestamp = System.currentTimeMillis(),
                    amountCents = bill.amountCents,
                    type = TransactionType.EXPENSE,
                    merchant = bill.name,
                    categoryId = bill.categoryId,
                    sourceApp = "Bill",
                    note = "${L10n.cycleLabel(bill.cycle, appLanguage)} ($periodKey)" + if (bill.note.isNotBlank()) " · ${bill.note}" else ""
                )
                db.insertTransaction(tx)
                BudgetAlertChecker.checkAfterExpense(app, db, tx.categoryId)
                LedgerWidgetProvider.refreshAll(app)
                pendingBillToMark = null
                Toast.makeText(
                    app,
                    trLang(appLanguage, "Paid & logged: ${bill.name}", "已付并新建账单：${bill.name}", "Dibayar & direkod: ${bill.name}"),
                    Toast.LENGTH_SHORT
                ).show()
            }
        )
    }
}

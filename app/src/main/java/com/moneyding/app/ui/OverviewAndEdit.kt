package com.moneyding.app.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moneyding.app.data.AppLanguage
import com.moneyding.app.data.BillScheduleHelper
import com.moneyding.app.data.BudgetLimit
import com.moneyding.app.data.Categories
import com.moneyding.app.data.DailyAllowanceInfo
import com.moneyding.app.data.L10n
import com.moneyding.app.data.LocalAppLang
import com.moneyding.app.data.PendingReviewItem
import com.moneyding.app.data.PeriodSummary
import com.moneyding.app.data.RecurringBill
import com.moneyding.app.data.Transaction
import com.moneyding.app.data.TransactionType
import com.moneyding.app.data.formatRM
import com.moneyding.app.data.tr
import com.moneyding.app.util.AutoStartHelper
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

@Composable
fun OverviewScreen(
    transactions: List<Transaction>,
    pendingReviews: List<PendingReviewItem>,
    dailyAllowance: DailyAllowanceInfo,
    thisMonth: PeriodSummary,
    lastMonth: PeriodSummary,
    thisWeek: PeriodSummary,
    lastWeek: PeriodSummary,
    totalBudget: BudgetLimit?,
    upcomingBills: List<RecurringBill>,
    listenerEnabled: Boolean,
    batteryOptimized: Boolean,
    openAddTrigger: Int,
    onOpenListenerSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenAutoStartSettings: () -> Unit,
    onGoToBudgets: () -> Unit,
    onMarkBillPaid: (RecurringBill, String) -> Unit,
    onOpenReviewQueue: () -> Unit,
    onSaveTransaction: (Transaction, Boolean) -> Unit,
    onDeleteTransaction: (Long) -> Unit
) {
    var editingTx by remember { mutableStateOf<Transaction?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    LaunchedEffect(openAddTrigger) {
        if (openAddTrigger > 0) showAddDialog = true
    }

    var searchQuery by remember { mutableStateOf("") }
    var selectedSourceFilter by remember { mutableStateOf("ALL") }
    var selectedCategoryFilter by remember { mutableStateOf("ALL") }

    val lang = LocalAppLang.current
    val dateHeaderFmt = remember(lang) {
        when (lang) {
            AppLanguage.ZH -> SimpleDateFormat("M月d日 E", Locale.SIMPLIFIED_CHINESE)
            AppLanguage.MS -> SimpleDateFormat("d MMM, E", Locale("ms", "MY"))
            AppLanguage.EN -> SimpleDateFormat("d MMM, E", Locale.ENGLISH)
        }
    }
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.US) }
    val today = LocalDate.now()
    val semantic = LedgerTheme.colors
    val showAutoStartTip = remember { AutoStartHelper.isAggressiveOem() }

    val filteredTransactions = remember(transactions, searchQuery, selectedSourceFilter, selectedCategoryFilter, lang) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        transactions.filter { tx ->
            val matchQuery = q.isEmpty() ||
                tx.merchant.lowercase(Locale.ROOT).contains(q) ||
                tx.note.lowercase(Locale.ROOT).contains(q) ||
                L10n.categoryName(tx.categoryId, lang).lowercase(Locale.ROOT).contains(q) ||
                tx.sourceApp.lowercase(Locale.ROOT).contains(q)
            val matchSource = selectedSourceFilter == "ALL" || tx.sourceApp.equals(selectedSourceFilter, ignoreCase = true)
            val matchCat = selectedCategoryFilter == "ALL" || tx.categoryId == selectedCategoryFilter
            matchQuery && matchSource && matchCat
        }
    }

    val grouped = remember(filteredTransactions, dateHeaderFmt) {
        filteredTransactions.groupBy { dateHeaderFmt.format(Date(it.timestamp)) }
    }

    val dueSoonBills = remember(upcomingBills, today) {
        upcomingBills.mapNotNull { bill ->
            if (!bill.enabled) return@mapNotNull null
            val info = BillScheduleHelper.evaluate(bill, today)
            if (!info.isPaidThisPeriod && info.daysUntilDue <= 7L) bill to info else null
        }.sortedBy { it.second.daysUntilDue }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = tr("Add", "记账", "Rekod"))
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!listenerEnabled || batteryOptimized) {
                item {
                    PermissionBanner(
                        listenerEnabled = listenerEnabled,
                        batteryOptimized = batteryOptimized,
                        showAutoStart = showAutoStartTip,
                        onOpenListenerSettings = onOpenListenerSettings,
                        onOpenBatterySettings = onOpenBatterySettings,
                        onOpenAutoStartSettings = onOpenAutoStartSettings
                    )
                }
            }

            if (pendingReviews.isNotEmpty()) {
                item {
                    SurfaceCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenReviewQueue),
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tr(
                                        "To Review (${pendingReviews.size})",
                                        "待确认通知 (${pendingReviews.size})",
                                        "Perlu Semakan (${pendingReviews.size})"
                                    ),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = tr(
                                        "Unclear or foreign currency alerts — tap to log or dismiss",
                                        "未确定或外币通知，点击入账或忽略",
                                        "Notis tidak jelas atau mata wang asing — ketuk untuk semak"
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                                )
                            }
                            TextButton(onClick = onOpenReviewQueue) {
                                Text(tr("Review", "处理", "Semak"), fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            if (dueSoonBills.isNotEmpty()) {
                item {
                    SurfaceCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = semantic.warningContainer
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = tr(
                                    "Upcoming Bills (${dueSoonBills.size})",
                                    "待付账单 (${dueSoonBills.size})",
                                    "Bil Akan Datang (${dueSoonBills.size})"
                                ),
                                fontWeight = FontWeight.SemiBold,
                                color = semantic.warning,
                                style = MaterialTheme.typography.labelLarge
                            )
                            dueSoonBills.take(3).forEach { (bill, info) ->
                                val dueLabel = when {
                                    info.daysUntilDue < 0 -> tr("Overdue ${abs(info.daysUntilDue)}d", "逾期 ${abs(info.daysUntilDue)} 天", "Lewat ${abs(info.daysUntilDue)}h")
                                    info.daysUntilDue == 0L -> tr("Due today", "今天到期", "Tamat hari ini")
                                    else -> tr("In ${info.daysUntilDue}d", "${info.daysUntilDue} 天后", "Dalam ${info.daysUntilDue}h")
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${Categories.byId(bill.categoryId).emoji} ${bill.name} · ${formatRM(bill.amountCents)}",
                                            fontWeight = FontWeight.Medium,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${L10n.cycleLabel(bill.cycle, lang)} · $dueLabel",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = semantic.warning
                                        )
                                    }
                                    TextButton(onClick = { onMarkBillPaid(bill, info.currentPeriodKey) }) {
                                        Text(tr("Paid", "已付", "Bayar"), color = semantic.warning, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                HeroBalanceCard(
                    daily = dailyAllowance,
                    thisMonth = thisMonth,
                    lastMonth = lastMonth,
                    totalBudget = totalBudget,
                    onGoToBudgets = onGoToBudgets
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val diffWeek = thisWeek.expenseCents - lastWeek.expenseCents
                    val weekSub = when {
                        lastWeek.expenseCents == 0L -> tr("${thisWeek.count} tx", "${thisWeek.count} 笔", "${thisWeek.count} rekod")
                        diffWeek > 0 -> tr("+${formatRM(diffWeek)} vs last wk", "比上周 +${formatRM(diffWeek)}", "+${formatRM(diffWeek)} mgg lalu")
                        diffWeek < 0 -> tr("-${formatRM(abs(diffWeek))} vs last wk", "比上周省 ${formatRM(abs(diffWeek))}", "-${formatRM(abs(diffWeek))} mgg lalu")
                        else -> tr("Same as last wk", "与上周持平", "Sama mgg lalu")
                    }
                    val weekSubColor = when {
                        lastWeek.expenseCents == 0L -> MaterialTheme.colorScheme.onSurfaceVariant
                        diffWeek > 0 -> semantic.danger
                        diffWeek < 0 -> semantic.positive
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    MiniMetricCard(
                        modifier = Modifier.weight(1f),
                        title = tr("This Week", "本周消费", "Minggu Ini"),
                        amount = formatRM(thisWeek.expenseCents),
                        subtitle = weekSub,
                        subtitleColor = weekSubColor
                    )
                    MiniMetricCard(
                        modifier = Modifier.weight(1f),
                        title = tr("Last Month", "上月消费", "Bulan Lepas"),
                        amount = formatRM(lastMonth.expenseCents),
                        subtitle = tr("${lastMonth.count} tx · In ${formatRM(thisMonth.incomeCents)}", "${lastMonth.count} 笔 · 收入 ${formatRM(thisMonth.incomeCents)}", "${lastMonth.count} · Masuk ${formatRM(thisMonth.incomeCents)}"),
                        subtitleColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(tr("Search", "搜索账单", "Cari"), fontSize = 13.sp) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = tr("Clear", "清除", "Padam"), modifier = Modifier.size(18.dp))
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = selectedSourceFilter == "ALL" && selectedCategoryFilter == "ALL",
                                onClick = {
                                    selectedSourceFilter = "ALL"
                                    selectedCategoryFilter = "ALL"
                                },
                                label = { Text(tr("All", "全部", "Semua"), fontSize = 12.sp) }
                            )
                        }
                        item {
                            FilterChip(
                                selected = selectedSourceFilter == "TNG",
                                onClick = {
                                    selectedSourceFilter = if (selectedSourceFilter == "TNG") "ALL" else "TNG"
                                },
                                label = { Text("TNG", fontSize = 12.sp) }
                            )
                        }
                        item {
                            FilterChip(
                                selected = selectedSourceFilter == "Maybank",
                                onClick = {
                                    selectedSourceFilter = if (selectedSourceFilter == "Maybank") "ALL" else "Maybank"
                                },
                                label = { Text("Maybank", fontSize = 12.sp) }
                            )
                        }
                        items(Categories.expenseCategories, key = { it.id }) { cat ->
                            FilterChip(
                                selected = selectedCategoryFilter == cat.id,
                                onClick = {
                                    selectedCategoryFilter = if (selectedCategoryFilter == cat.id) "ALL" else cat.id
                                },
                                label = { Text("${cat.emoji} ${L10n.categoryName(cat.id, lang)}", fontSize = 12.sp) }
                            )
                        }
                    }
                }
            }

            item {
                val isFiltered = searchQuery.isNotBlank() || selectedSourceFilter != "ALL" || selectedCategoryFilter != "ALL"
                val filteredSum = filteredTransactions
                    .filter { it.type == TransactionType.EXPENSE }
                    .sumOf { it.amountCents }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isFiltered) {
                            tr("Filtered (${filteredTransactions.size})", "筛选 · ${filteredTransactions.size} 笔", "Tapis (${filteredTransactions.size})")
                        } else {
                            tr("Transactions", "账单", "Rekod")
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (isFiltered) {
                        Text(
                            text = formatRM(filteredSum),
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (filteredTransactions.isEmpty()) {
                item {
                    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (transactions.isEmpty()) {
                                    tr("No records yet", "暂无记录", "Tiada rekod")
                                } else {
                                    tr("No matches", "无匹配记录", "Tiada padanan")
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                grouped.forEach { (dateLabel, list) ->
                    item(key = "hdr_$dateLabel") {
                        val dayExpense = list.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountCents }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, bottom = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = dateLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (dayExpense > 0L) {
                                Text(
                                    text = formatRM(dayExpense),
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    items(list, key = { it.id }) { tx ->
                        TransactionRow(
                            tx = tx,
                            timeText = timeFmt.format(Date(tx.timestamp)),
                            onClick = { editingTx = tx }
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(76.dp)) }
        }
    }

    if (showAddDialog) {
        TransactionEditorDialog(
            initial = null,
            onDismiss = { showAddDialog = false },
            onSave = { tx, learnRule ->
                onSaveTransaction(tx, learnRule)
                showAddDialog = false
            },
            onDelete = null
        )
    }

    editingTx?.let { current ->
        TransactionEditorDialog(
            initial = current,
            onDismiss = { editingTx = null },
            onSave = { tx, learnRule ->
                onSaveTransaction(tx, learnRule)
                editingTx = null
            },
            onDelete = {
                onDeleteTransaction(current.id)
                editingTx = null
            }
        )
    }
}

@Composable
private fun HeroBalanceCard(
    daily: DailyAllowanceInfo,
    thisMonth: PeriodSummary,
    lastMonth: PeriodSummary,
    totalBudget: BudgetLimit?,
    onGoToBudgets: () -> Unit
) {
    val semantic = LedgerTheme.colors
    val gradient = Brush.linearGradient(listOf(semantic.heroStart, semantic.heroEnd))

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(gradient)
            .padding(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (daily.hasMonthlyBudget) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (daily.todayRemainingCents >= 0L) {
                            tr("Today Left", "今日可用", "Baki Hari Ini")
                        } else {
                            tr("Today Over", "今日超支", "Lebih Hari Ini")
                        },
                        color = semantic.heroMuted,
                        style = MaterialTheme.typography.labelLarge
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White.copy(alpha = 0.14f),
                        modifier = Modifier.clickable(onClick = onGoToBudgets)
                    ) {
                        Text(
                            text = tr("${daily.remainingDaysIncludingToday}d left", "剩 ${daily.remainingDaysIncludingToday} 天", "Baki ${daily.remainingDaysIncludingToday}h"),
                            color = semantic.heroContent,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                val heroNumber = if (daily.todayRemainingCents >= 0L) {
                    formatRM(daily.todayRemainingCents)
                } else {
                    "-${formatRM(abs(daily.todayRemainingCents))}"
                }
                Text(
                    text = heroNumber,
                    color = if (daily.todayRemainingCents >= 0L) semantic.heroContent else Color(0xFFFCA5A5),
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum")
                )

                val dailyDetail = if (daily.todayRemainingCents >= 0L) {
                    tr(
                        "Spent ${formatRM(daily.todaySpentCents)} / ${formatRM(daily.todayBaseAllowanceCents)}",
                        "今日已花 ${formatRM(daily.todaySpentCents)} / ${formatRM(daily.todayBaseAllowanceCents)}",
                        "Belanja ${formatRM(daily.todaySpentCents)} / ${formatRM(daily.todayBaseAllowanceCents)}"
                    )
                } else {
                    tr(
                        "Spent ${formatRM(daily.todaySpentCents)} · Tmr ${formatRM(daily.tomorrowProjectedDailyCents.coerceAtLeast(0L))}/d",
                        "今日已花 ${formatRM(daily.todaySpentCents)} · 明日日均 ${formatRM(daily.tomorrowProjectedDailyCents.coerceAtLeast(0L))}",
                        "Belanja ${formatRM(daily.todaySpentCents)} · Esok ${formatRM(daily.tomorrowProjectedDailyCents.coerceAtLeast(0L))}/h"
                    )
                }
                Text(
                    text = dailyDetail,
                    color = semantic.heroMuted,
                    style = MaterialTheme.typography.labelSmall
                )

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    color = Color.White.copy(alpha = 0.16f)
                )

                val limit = totalBudget?.limitCents ?: daily.monthlyBudgetCents
                val ratio = if (limit > 0L) thisMonth.expenseCents.toFloat() / limit.toFloat() else 0f
                val barColor = when {
                    ratio >= 1f -> Color(0xFFFCA5A5)
                    ratio >= 0.8f -> Color(0xFFFCD34D)
                    else -> Color(0xFF99F6E4)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = tr("Month ${formatRM(thisMonth.expenseCents)}", "本月 ${formatRM(thisMonth.expenseCents)}", "Bulan ${formatRM(thisMonth.expenseCents)}"),
                        color = semantic.heroContent,
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = tr("Budget ${formatRM(limit)} · ${(ratio * 100).toInt()}%", "预算 ${formatRM(limit)} · ${(ratio * 100).toInt()}%", "Bajet ${formatRM(limit)} · ${(ratio * 100).toInt()}%"),
                        color = semantic.heroMuted,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                LinearProgressIndicator(
                    progress = { ratio.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = barColor,
                    trackColor = Color.White.copy(alpha = 0.2f)
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = tr("This Month", "本月支出", "Bulan Ini"),
                        color = semantic.heroMuted,
                        style = MaterialTheme.typography.labelLarge
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White.copy(alpha = 0.16f),
                        modifier = Modifier.clickable(onClick = onGoToBudgets)
                    ) {
                        Text(
                            text = tr("Set Budget", "设预算", "Set Bajet"),
                            color = semantic.heroContent,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }

                Text(
                    text = formatRM(thisMonth.expenseCents),
                    color = semantic.heroContent,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum")
                )

                val diffMonth = thisMonth.expenseCents - lastMonth.expenseCents
                val compare = when {
                    lastMonth.expenseCents == 0L -> tr("Today ${formatRM(daily.todaySpentCents)} · ${thisMonth.count} tx", "今日 ${formatRM(daily.todaySpentCents)} · ${thisMonth.count} 笔", "Hari ini ${formatRM(daily.todaySpentCents)} · ${thisMonth.count}")
                    diffMonth > 0 -> tr("Today ${formatRM(daily.todaySpentCents)} · +${formatRM(diffMonth)} vs last mo", "今日 ${formatRM(daily.todaySpentCents)} · 较上月 +${formatRM(diffMonth)}", "Hari ini ${formatRM(daily.todaySpentCents)} · +${formatRM(diffMonth)}")
                    diffMonth < 0 -> tr("Today ${formatRM(daily.todaySpentCents)} · -${formatRM(abs(diffMonth))} vs last mo", "今日 ${formatRM(daily.todaySpentCents)} · 较上月省 ${formatRM(abs(diffMonth))}", "Hari ini ${formatRM(daily.todaySpentCents)} · -${formatRM(abs(diffMonth))}")
                    else -> tr("Today ${formatRM(daily.todaySpentCents)} · Flat vs last mo", "今日 ${formatRM(daily.todaySpentCents)} · 与上月持平", "Hari ini ${formatRM(daily.todaySpentCents)} · Sama")
                }
                Text(
                    text = compare,
                    color = semantic.heroMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PermissionBanner(
    listenerEnabled: Boolean,
    batteryOptimized: Boolean,
    showAutoStart: Boolean,
    onOpenListenerSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenAutoStartSettings: () -> Unit
) {
    val semantic = LedgerTheme.colors
    SurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = semantic.warningContainer
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (!listenerEnabled) Icons.Default.NotificationsActive else Icons.Default.Warning,
                    contentDescription = null,
                    tint = semantic.warning,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (!listenerEnabled) {
                        tr("Allow notification access", "请开启通知使用权", "Benarkan akses notifikasi")
                    } else {
                        tr("Keep running in background", "建议放行后台与自启动", "Benarkan jalan di latar")
                    },
                    fontWeight = FontWeight.SemiBold,
                    color = semantic.warning,
                    style = MaterialTheme.typography.titleSmall
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!listenerEnabled) {
                    PrimaryBtn(tr("Notif Access", "通知权限", "Akses Notis"), onOpenListenerSettings)
                }
                if (batteryOptimized) {
                    SecondaryBtn(tr("Battery", "电池设置", "Bateri"), onOpenBatterySettings)
                }
                if (showAutoStart) {
                    SecondaryBtn(tr("Autostart", "自启动", "Auto-mula"), onOpenAutoStartSettings)
                }
            }
        }
    }
}

@Composable
private fun MiniMetricCard(
    modifier: Modifier,
    title: String,
    amount: String,
    subtitle: String,
    subtitleColor: Color
) {
    SurfaceCard(modifier = modifier) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = amount,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = subtitleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun TransactionRow(
    tx: Transaction,
    timeText: String,
    onClick: () -> Unit
) {
    val lang = LocalAppLang.current
    val cat = tx.category
    val semantic = LedgerTheme.colors
    SurfaceCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        cornerRadius = 14.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(cat.color.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Text(cat.emoji, fontSize = 19.sp)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tx.merchant,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = L10n.categoryName(cat.id, lang),
                        style = MaterialTheme.typography.labelSmall,
                        color = cat.color
                    )
                    Text(
                        text = "· ${L10n.sourceLabel(tx.sourceApp, lang)} · $timeText",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (tx.note.isNotBlank()) {
                    Text(
                        text = L10n.localizedMealNote(tx.note, lang),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            val amountColor = when (tx.type) {
                TransactionType.EXPENSE -> MaterialTheme.colorScheme.onSurface
                TransactionType.INCOME -> semantic.positive
                TransactionType.TRANSFER -> semantic.info
            }
            val prefix = when (tx.type) {
                TransactionType.EXPENSE -> "-"
                TransactionType.INCOME -> "+"
                TransactionType.TRANSFER -> ""
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "$prefix${formatRM(tx.amountCents)}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = amountColor
                )
                if (tx.type == TransactionType.TRANSFER) {
                    Text(
                        text = tr("Excluded", "不计消费", "Dikecuali"),
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.info
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TransactionEditorDialog(
    initial: Transaction?,
    onDismiss: () -> Unit,
    onSave: (Transaction, Boolean) -> Unit,
    onDelete: (() -> Unit)?
) {
    var merchant by remember { mutableStateOf(initial?.merchant ?: "") }
    var amountText by remember {
        mutableStateOf(
            if (initial != null && initial.amountCents > 0L) String.format(Locale.US, "%.2f", initial.amount) else ""
        )
    }
    var type by remember { mutableStateOf(initial?.type ?: TransactionType.EXPENSE) }
    var categoryId by remember { mutableStateOf(initial?.categoryId ?: Categories.FOOD.id) }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var rememberRule by remember { mutableStateOf(initial != null && initial.id != 0L) }
    var selectedTimestamp by remember { mutableStateOf(initial?.timestamp ?: System.currentTimeMillis()) }
    val context = LocalContext.current
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.US) }
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.US) }
    val semantic = LedgerTheme.colors
    val lang = LocalAppLang.current

    val amountColor = when (type) {
        TransactionType.EXPENSE -> MaterialTheme.colorScheme.onSurface
        TransactionType.INCOME -> semantic.positive
        TransactionType.TRANSFER -> semantic.info
    }
    val amountTintBg = when (type) {
        TransactionType.EXPENSE -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        TransactionType.INCOME -> semantic.positiveContainer.copy(alpha = 0.45f)
        TransactionType.TRANSFER -> semantic.infoContainer.copy(alpha = 0.45f)
    }
    val activeMealTag = remember(note) {
        note.split(" · ").firstOrNull { it in L10n.MEAL_TAGS }
    }

    LedgerDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                val activeCat = Categories.byId(categoryId)
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(activeCat.color.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(activeCat.emoji, fontSize = 14.sp)
                }
                Text(
                    if (initial == null || initial.id == 0L) tr("New Entry", "记一笔", "Rekod Baru") else tr("Edit Entry", "编辑账单", "Edit Rekod"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = tr("Delete", "删除", "Padam"),
                        tint = semantic.danger,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        },
        content = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Segmented Pill Control (Expense / Income / Transfer)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TransactionType.entries.forEach { t ->
                        val selected = type == t
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.surface else Color.Transparent
                                )
                                .then(
                                    if (selected) Modifier.border(
                                        1.dp,
                                        semantic.cardBorder,
                                        RoundedCornerShape(10.dp)
                                    ) else Modifier
                                )
                                .clickable {
                                    type = t
                                    if (t == TransactionType.INCOME) categoryId = Categories.INCOME.id
                                    else if (t == TransactionType.TRANSFER) categoryId = Categories.TRANSFER.id
                                    else if (categoryId == Categories.INCOME.id || categoryId == Categories.TRANSFER.id) {
                                        categoryId = Categories.FOOD.id
                                    }
                                }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = L10n.txTypeLabel(t, lang),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) {
                                    when (t) {
                                        TransactionType.EXPENSE -> MaterialTheme.colorScheme.onSurface
                                        TransactionType.INCOME -> semantic.positive
                                        TransactionType.TRANSFER -> semantic.info
                                    }
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // 2. Hero Borderless Amount Input
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(amountTintBg)
                        .padding(horizontal = 16.dp, vertical = 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "RM",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = amountColor.copy(alpha = 0.65f)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (amountText.isEmpty()) {
                                Text(
                                    text = "0.00",
                                    fontSize = 36.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = amountColor.copy(alpha = 0.28f),
                                    style = TextStyle(fontFeatureSettings = "tnum")
                                )
                            }
                            BasicTextField(
                                value = amountText,
                                onValueChange = { raw ->
                                    val filtered = raw.filter { it.isDigit() || it == '.' || it == ',' }
                                    amountText = filtered
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                textStyle = TextStyle(
                                    color = amountColor,
                                    fontSize = 36.sp,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Start,
                                    fontFeatureSettings = "tnum"
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.width(IntrinsicSize.Min).widthIn(min = 84.dp, max = 210.dp)
                            )
                        }
                    }
                }

                // 3. Minimalist Grouped Form Card (no clunky outlined text boxes)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f))
                        .border(1.dp, semantic.cardBorder, RoundedCornerShape(16.dp))
                ) {
                    // Merchant Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Storefront,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (merchant.isEmpty()) {
                                Text(
                                    text = tr("Merchant or item", "商户 / 项目名称", "Peniaga atau item"),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                )
                            }
                            BasicTextField(
                                value = merchant,
                                onValueChange = { merchant = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Medium
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    HorizontalDivider(color = semantic.cardBorder, modifier = Modifier.padding(horizontal = 14.dp))

                    // Date & Time Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1.25f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .clickable {
                                    val cal = java.util.Calendar.getInstance().apply { timeInMillis = selectedTimestamp }
                                    DatePickerDialog(
                                        context,
                                        { _, y, m, d ->
                                            cal.set(java.util.Calendar.YEAR, y)
                                            cal.set(java.util.Calendar.MONTH, m)
                                            cal.set(java.util.Calendar.DAY_OF_MONTH, d)
                                            selectedTimestamp = cal.timeInMillis
                                        },
                                        cal.get(java.util.Calendar.YEAR),
                                        cal.get(java.util.Calendar.MONTH),
                                        cal.get(java.util.Calendar.DAY_OF_MONTH)
                                    ).show()
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Default.CalendarToday,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = dateFmt.format(Date(selectedTimestamp)),
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            modifier = Modifier
                                .weight(0.9f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .clickable {
                                    val cal = java.util.Calendar.getInstance().apply { timeInMillis = selectedTimestamp }
                                    TimePickerDialog(
                                        context,
                                        { _, h, min ->
                                            cal.set(java.util.Calendar.HOUR_OF_DAY, h)
                                            cal.set(java.util.Calendar.MINUTE, min)
                                            selectedTimestamp = cal.timeInMillis
                                        },
                                        cal.get(java.util.Calendar.HOUR_OF_DAY),
                                        cal.get(java.util.Calendar.MINUTE),
                                        true
                                    ).show()
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Default.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = timeFmt.format(Date(selectedTimestamp)),
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    HorizontalDivider(color = semantic.cardBorder, modifier = Modifier.padding(horizontal = 14.dp))

                    // Note Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.EditNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (note.isEmpty()) {
                                Text(
                                    text = tr("Add a note (optional)", "添加备注（可选）", "Tambah nota (pilihan)"),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                )
                            }
                            BasicTextField(
                                value = note,
                                onValueChange = { note = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // 4. Category Pills (Soft tinted pills, no heavy Material chip borders)
                if (type == TransactionType.EXPENSE) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            tr("Category", "分类", "Kategori"),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Categories.expenseCategories.forEach { cat ->
                                val selected = categoryId == cat.id
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (selected) cat.color.copy(alpha = 0.16f)
                                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                        )
                                        .border(
                                            width = if (selected) 1.2.dp else 1.dp,
                                            color = if (selected) cat.color else Color.Transparent,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable {
                                            categoryId = cat.id
                                            if (cat.id == Categories.FOOD.id && note.isBlank()) {
                                                note = L10n.mealTagForTimestamp(selectedTimestamp)
                                            }
                                        }
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(cat.emoji, fontSize = 14.sp)
                                    Text(
                                        text = L10n.categoryName(cat.id, lang),
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) cat.color else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Quick Meal Tag strip for Food expenses
                    if (categoryId == Categories.FOOD.id) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                tr("Meal Time", "餐次", "Waktu Makan"),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                L10n.MEAL_TAGS.forEach { tag ->
                                    val selected = activeMealTag == tag
                                    val accent = Categories.FOOD.color
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                if (selected) accent.copy(alpha = 0.16f)
                                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                            )
                                            .border(
                                                1.dp,
                                                if (selected) accent else Color.Transparent,
                                                RoundedCornerShape(10.dp)
                                            )
                                            .clickable {
                                                val extras = note.split(" · ")
                                                    .map { it.trim() }
                                                    .filter { it.isNotEmpty() && it !in L10n.MEAL_TAGS }
                                                note = if (selected) {
                                                    extras.joinToString(" · ")
                                                } else {
                                                    (listOf(tag) + extras).joinToString(" · ")
                                                }
                                            }
                                            .padding(horizontal = 9.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(L10n.mealTagEmoji(tag), fontSize = 12.sp)
                                        Text(
                                            text = L10n.mealTagLabel(tag, lang),
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 5. Remember merchant rule toggle (Switch instead of clunky Checkbox)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                            .clickable { rememberRule = !rememberRule }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = tr("Apply to past & future", "同步历史并记住商户", "Guna rekod lalu & baru"),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(checked = rememberRule, onCheckedChange = { rememberRule = it })
                    }
                }

                if (initial != null && initial.rawText.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    ) {
                        Text(
                            text = "${tr("Raw", "原始", "Asal")}: ${initial.rawText}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        },
        actions = {
            SecondaryBtn(tr("Cancel", "取消", "Batal"), onDismiss, Modifier.weight(1f))
            PrimaryBtn(tr("Save", "保存", "Simpan"), {
                val amt = amountText.replace(",", "").toDoubleOrNull() ?: return@PrimaryBtn
                val cents = (amt * 100.0).roundToLong()
                if (cents <= 0L) return@PrimaryBtn
                val finalMerchant = merchant.trim().ifEmpty { "Manual" }
                val finalCat = when (type) {
                    TransactionType.INCOME -> Categories.INCOME.id
                    TransactionType.TRANSFER -> Categories.TRANSFER.id
                    TransactionType.EXPENSE -> categoryId
                }
                val tx = Transaction(
                    id = initial?.id ?: 0L,
                    timestamp = selectedTimestamp,
                    amountCents = cents,
                    type = type,
                    merchant = finalMerchant,
                    categoryId = finalCat,
                    sourceApp = initial?.sourceApp ?: "Manual",
                    note = note.trim(),
                    rawText = initial?.rawText ?: ""
                )
                onSave(tx, rememberRule && type == TransactionType.EXPENSE)
            }, Modifier.weight(1f))
        }
    )
}

@Composable
fun ReviewQueueDialog(
    items: List<PendingReviewItem>,
    onDismissDialog: () -> Unit,
    onSelectToLog: (PendingReviewItem) -> Unit,
    onDismissItem: (Long) -> Unit,
    onClearAll: () -> Unit
) {
    val fmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.US) }
    val semantic = LedgerTheme.colors
    val lang = LocalAppLang.current

    LedgerDialog(
        onDismissRequest = onDismissDialog,
        title = {
            Text(
                tr(
                    "To Review (${items.size})",
                    "待确认通知 (${items.size})",
                    "Perlu Semakan (${items.size})"
                ),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        content = {
            if (items.isEmpty()) {
                Text(
                    tr(
                        "All caught up! No notifications waiting for review.",
                        "没有待确认的通知。",
                        "Tiada notis menunggu semakan."
                    )
                )
            } else {
                LazyColumn(
                    modifier = Modifier.height(380.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(items, key = { it.id }) { item ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${L10n.sourceLabel(item.sourceApp, lang)} · ${fmt.format(Date(item.timestamp))}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (item.rawAmount.isNotBlank()) {
                                        Text(
                                            text = item.rawAmount,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                Text(
                                    text = item.reason,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = semantic.warning
                                )
                                if (item.title.isNotBlank()) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                if (item.body.isNotBlank()) {
                                    Text(
                                        text = item.body,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 4,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TextButton(onClick = { onDismissItem(item.id) }) {
                                        Text(
                                            tr("Dismiss", "忽略", "Abaikan"),
                                            color = semantic.danger
                                        )
                                    }
                                    PrimaryBtn(tr("Log", "记账", "Rekod"), { onSelectToLog(item) })
                                }
                            }
                        }
                    }
                }
            }
        },
        actions = {
            if (items.isNotEmpty()) {
                TextButton(onClick = onClearAll) {
                    Text(tr("Clear All", "全部忽略", "Padam Semua"), color = semantic.danger)
                }
            }
            PrimaryBtn(tr("Close", "关闭", "Tutup"), onDismissDialog)
        }
    )
}

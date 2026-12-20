package com.autoledgermy.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autoledgermy.app.data.BillScheduleHelper
import com.autoledgermy.app.data.BudgetLimit
import com.autoledgermy.app.data.Categories
import com.autoledgermy.app.data.DailyAllowanceInfo
import com.autoledgermy.app.data.PeriodSummary
import com.autoledgermy.app.data.RecurringBill
import com.autoledgermy.app.data.Transaction
import com.autoledgermy.app.data.TransactionType
import com.autoledgermy.app.data.formatRM
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

@Composable
fun OverviewScreen(
    transactions: List<Transaction>,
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
    onGoToBudgets: () -> Unit,
    onMarkBillPaid: (RecurringBill, String) -> Unit,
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

    val dateHeaderFmt = remember { SimpleDateFormat("M月d日 E", Locale.SIMPLIFIED_CHINESE) }
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.US) }
    val today = LocalDate.now()
    val semantic = LedgerTheme.colors

    val filteredTransactions = remember(transactions, searchQuery, selectedSourceFilter, selectedCategoryFilter) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        transactions.filter { tx ->
            val matchQuery = q.isEmpty() ||
                tx.merchant.lowercase(Locale.ROOT).contains(q) ||
                tx.note.lowercase(Locale.ROOT).contains(q) ||
                tx.category.name.lowercase(Locale.ROOT).contains(q) ||
                tx.sourceApp.lowercase(Locale.ROOT).contains(q)
            val matchSource = when (selectedSourceFilter) {
                "ALL" -> true
                else -> tx.sourceApp.equals(selectedSourceFilter, ignoreCase = true)
            }
            val matchCat = selectedCategoryFilter == "ALL" || tx.categoryId == selectedCategoryFilter
            matchQuery && matchSource && matchCat
        }
    }

    val grouped = remember(filteredTransactions) {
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
                Icon(Icons.Default.Add, contentDescription = "手动记账")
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
            // 仅在缺失关键权限时出现，正常运行时保持零噪音（Dieter Rams #5 Unobtrusive）
            if (!listenerEnabled || batteryOptimized) {
                item {
                    PermissionBanner(
                        listenerEnabled = listenerEnabled,
                        batteryOptimized = batteryOptimized,
                        onOpenListenerSettings = onOpenListenerSettings,
                        onOpenBatterySettings = onOpenBatterySettings
                    )
                }
            }

            // 7 天内即将到期的固定账单快捷提醒条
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
                                text = "近期固定账单待付（${dueSoonBills.size} 笔）",
                                fontWeight = FontWeight.SemiBold,
                                color = semantic.warning,
                                style = MaterialTheme.typography.labelLarge
                            )
                            dueSoonBills.take(3).forEach { (bill, info) ->
                                val dueLabel = when {
                                    info.daysUntilDue < 0 -> "已逾期 ${abs(info.daysUntilDue)} 天"
                                    info.daysUntilDue == 0L -> "今天到期"
                                    else -> "${info.daysUntilDue} 天后到期"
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
                                            text = "${bill.cycle.label} · $dueLabel",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = semantic.warning
                                        )
                                    }
                                    TextButton(onClick = { onMarkBillPaid(bill, info.currentPeriodKey) }) {
                                        Text("已付入账", color = semantic.warning, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 主英雄驾驶舱卡片：今日还能花（动态日额度） + 本月消费进度
            item {
                HeroBalanceCard(
                    daily = dailyAllowance,
                    thisMonth = thisMonth,
                    lastMonth = lastMonth,
                    totalBudget = totalBudget,
                    onGoToBudgets = onGoToBudgets
                )
            }

            // Bento 双列指标卡：本周 vs 上月
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val diffWeek = thisWeek.expenseCents - lastWeek.expenseCents
                    val weekSub = when {
                        lastWeek.expenseCents == 0L -> "${thisWeek.count} 笔消费"
                        diffWeek > 0 -> "比上周 +${formatRM(diffWeek)}"
                        diffWeek < 0 -> "比上周省 ${formatRM(abs(diffWeek))}"
                        else -> "与上周持平"
                    }
                    val weekSubColor = when {
                        lastWeek.expenseCents == 0L -> MaterialTheme.colorScheme.onSurfaceVariant
                        diffWeek > 0 -> semantic.danger
                        diffWeek < 0 -> semantic.positive
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    MiniMetricCard(
                        modifier = Modifier.weight(1f),
                        title = "本周消费",
                        amount = formatRM(thisWeek.expenseCents),
                        subtitle = weekSub,
                        subtitleColor = weekSubColor
                    )
                    MiniMetricCard(
                        modifier = Modifier.weight(1f),
                        title = "上月消费",
                        amount = formatRM(lastMonth.expenseCents),
                        subtitle = "${lastMonth.count} 笔 · 收入 ${formatRM(thisMonth.incomeCents)}",
                        subtitleColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 极简搜索 + 胶囊筛选条
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("搜索账单", fontSize = 13.sp) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "清除", modifier = Modifier.size(18.dp))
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
                                label = { Text("全部", fontSize = 12.sp) }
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
                                label = { Text("${cat.emoji} ${cat.name}", fontSize = 12.sp) }
                            )
                        }
                    }
                }
            }

            // 列表小标题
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
                        text = if (isFiltered) "筛选 · ${filteredTransactions.size} 笔" else "账单",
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
                                text = if (transactions.isEmpty()) "暂无记录" else "无匹配记录",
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
                        text = if (daily.todayRemainingCents >= 0L) "今日可用" else "今日超支",
                        color = semantic.heroMuted,
                        style = MaterialTheme.typography.labelLarge
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White.copy(alpha = 0.14f),
                        modifier = Modifier.clickable(onClick = onGoToBudgets)
                    ) {
                        Text(
                            text = "剩 ${daily.remainingDaysIncludingToday} 天",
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
                    "今日已花 ${formatRM(daily.todaySpentCents)} / ${formatRM(daily.todayBaseAllowanceCents)}"
                } else {
                    "今日已花 ${formatRM(daily.todaySpentCents)} · 明日日均 ${formatRM(daily.tomorrowProjectedDailyCents.coerceAtLeast(0L))}"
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
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "本月 ${formatRM(thisMonth.expenseCents)}",
                        color = semantic.heroContent,
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "预算 ${formatRM(limit)} · ${(ratio * 100).toInt()}%",
                        color = semantic.heroMuted,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum")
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
                        text = "本月支出",
                        color = semantic.heroMuted,
                        style = MaterialTheme.typography.labelLarge
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White.copy(alpha = 0.16f),
                        modifier = Modifier.clickable(onClick = onGoToBudgets)
                    ) {
                        Text(
                            text = "设预算",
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
                    lastMonth.expenseCents == 0L -> "今日 ${formatRM(daily.todaySpentCents)} · ${thisMonth.count} 笔"
                    diffMonth > 0 -> "今日 ${formatRM(daily.todaySpentCents)} · 较上月 +${formatRM(diffMonth)}"
                    diffMonth < 0 -> "今日 ${formatRM(daily.todaySpentCents)} · 较上月省 ${formatRM(abs(diffMonth))}"
                    else -> "今日 ${formatRM(daily.todaySpentCents)} · 与上月持平"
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

@Composable
private fun PermissionBanner(
    listenerEnabled: Boolean,
    batteryOptimized: Boolean,
    onOpenListenerSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit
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
                    text = if (!listenerEnabled) "开启「通知使用权」启动自动记账" else "建议设为「电池无限制」防后台漏记",
                    fontWeight = FontWeight.SemiBold,
                    color = semantic.warning,
                    style = MaterialTheme.typography.titleSmall
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!listenerEnabled) {
                    PrimaryBtn("开启通知权限", onOpenListenerSettings, Modifier.weight(1f))
                }
                if (batteryOptimized) {
                    SecondaryBtn("电池无限制", onOpenBatterySettings, Modifier.weight(1f))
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
                        text = cat.name,
                        style = MaterialTheme.typography.labelSmall,
                        color = cat.color
                    )
                    Text(
                        text = "· ${tx.sourceApp} · $timeText",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (tx.note.isNotBlank()) {
                    Text(
                        text = tx.note,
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
                        text = "不计消费",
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
            if (initial != null) String.format(Locale.US, "%.2f", initial.amount) else ""
        )
    }
    var type by remember { mutableStateOf(initial?.type ?: TransactionType.EXPENSE) }
    var categoryId by remember { mutableStateOf(initial?.categoryId ?: Categories.FOOD.id) }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var rememberRule by remember { mutableStateOf(initial != null) }
    val semantic = LedgerTheme.colors

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (initial == null) "手动记一笔" else "编辑账单")
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "删除",
                            tint = semantic.danger,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("删除", color = semantic.danger)
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TransactionType.entries.forEach { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = {
                                type = t
                                if (t == TransactionType.INCOME) categoryId = Categories.INCOME.id
                                else if (t == TransactionType.TRANSFER) categoryId = Categories.TRANSFER.id
                                else if (categoryId == Categories.INCOME.id || categoryId == Categories.TRANSFER.id) {
                                    categoryId = Categories.FOOD.id
                                }
                            },
                            label = { Text(t.label) }
                        )
                    }
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("金额 (RM)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = merchant,
                    onValueChange = { merchant = it },
                    label = { Text("商户 / 消费项目") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (type == TransactionType.EXPENSE) {
                    Text("选择分类", style = MaterialTheme.typography.labelMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Categories.expenseCategories.forEach { cat ->
                            FilterChip(
                                selected = categoryId == cat.id,
                                onClick = { categoryId = cat.id },
                                label = { Text("${cat.emoji} ${cat.name}", fontSize = 12.sp) }
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { rememberRule = !rememberRule }
                    ) {
                        Checkbox(checked = rememberRule, onCheckedChange = { rememberRule = it })
                        Text(
                            text = "记住该商户，并同步更新全部历史同商户账单",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("备注（可选）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (initial != null && initial.rawText.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = "原始通知：${initial.rawText}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.replace(",", "").toDoubleOrNull() ?: return@Button
                    val cents = (amt * 100.0).roundToLong()
                    if (cents <= 0L) return@Button
                    val finalMerchant = merchant.trim().ifEmpty { "手动记账" }
                    val finalCat = when (type) {
                        TransactionType.INCOME -> Categories.INCOME.id
                        TransactionType.TRANSFER -> Categories.TRANSFER.id
                        TransactionType.EXPENSE -> categoryId
                    }
                    val tx = Transaction(
                        id = initial?.id ?: 0L,
                        timestamp = initial?.timestamp ?: System.currentTimeMillis(),
                        amountCents = cents,
                        type = type,
                        merchant = finalMerchant,
                        categoryId = finalCat,
                        sourceApp = initial?.sourceApp ?: "手动记账",
                        note = note.trim(),
                        rawText = initial?.rawText ?: ""
                    )
                    onSave(tx, rememberRule && type == TransactionType.EXPENSE)
                }
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

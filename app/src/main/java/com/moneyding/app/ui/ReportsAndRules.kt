package com.moneyding.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moneyding.app.data.Categories
import com.moneyding.app.data.L10n
import com.moneyding.app.data.LocalAppLang
import com.moneyding.app.data.MerchantRule
import com.moneyding.app.data.PeriodSummary
import com.moneyding.app.data.TimeRanges
import com.moneyding.app.data.Transaction
import com.moneyding.app.data.TransactionType
import com.moneyding.app.data.formatRM
import com.moneyding.app.data.tr
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportsScreen(
    allTransactions: List<Transaction>,
    thisWeek: PeriodSummary,
    lastWeek: PeriodSummary,
    thisMonth: PeriodSummary,
    lastMonth: PeriodSummary,
    twoMonthsAgo: PeriodSummary,
    allTime: PeriodSummary,
    onSaveTransaction: (Transaction, Boolean) -> Unit = { _, _ -> },
    onDeleteTransaction: (Long) -> Unit = {}
) {
    var viewMode by remember { mutableIntStateOf(0) }
    var selectedTab by remember { mutableIntStateOf(1) }
    var drilldownCatId by remember { mutableStateOf<String?>(null) }
    var editingTx by remember { mutableStateOf<Transaction?>(null) }
    val lang = LocalAppLang.current
    val tabs = listOf(
        tr("Week", "本周", "Minggu"),
        tr("Month", "本月", "Bulan"),
        tr("Last Mo", "上月", "Bln Lepas"),
        tr("All", "全部", "Semua")
    )
    val semantic = LedgerTheme.colors

    var calendarMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedDay by remember { mutableStateOf<LocalDate?>(LocalDate.now()) }
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.US) }

    val current = when (selectedTab) {
        0 -> thisWeek
        1 -> thisMonth
        2 -> lastMonth
        else -> allTime
    }
    val compareBaseline = when (selectedTab) {
        0 -> lastWeek
        1 -> lastMonth
        2 -> twoMonthsAgo
        else -> null
    }
    val compareLabel = when (selectedTab) {
        0 -> tr("last wk", "上周", "mgg lalu")
        1 -> tr("last mo", "上月", "bln lepas")
        2 -> tr("prior mo", "前月", "bln sblm")
        else -> ""
    }

    val zone = ZoneId.systemDefault()
    val today = LocalDate.now()
    val activeRange = remember(selectedTab, today) {
        when (selectedTab) {
            0 -> TimeRanges.thisWeekRange(today)
            1 -> TimeRanges.thisMonthRange(today)
            2 -> TimeRanges.lastMonthRange(today)
            else -> 0L to Long.MAX_VALUE
        }
    }
    val baselineRange = remember(selectedTab, today) {
        when (selectedTab) {
            0 -> TimeRanges.lastWeekRange(today)
            1 -> TimeRanges.lastMonthRange(today)
            2 -> TimeRanges.twoMonthsAgoRange(today)
            else -> null
        }
    }
    val drillDateTimeFmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.US) }
    val monthTxsByDate = remember(allTransactions, calendarMonth) {
        allTransactions
            .filter { tx ->
                val d = Instant.ofEpochMilli(tx.timestamp).atZone(zone).toLocalDate()
                YearMonth.from(d) == calendarMonth
            }
            .groupBy { tx -> Instant.ofEpochMilli(tx.timestamp).atZone(zone).toLocalDate() }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("Reports", "统计", "Laporan"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = viewMode == 0,
                        onClick = { viewMode = 0 },
                        label = { ChipText(tr("Summary", "分类", "Ringkasan")) }
                    )
                    FilterChip(
                        selected = viewMode == 1,
                        onClick = { viewMode = 1 },
                        label = { ChipText(tr("Calendar", "月历", "Kalendar")) }
                    )
                }
            }
        }

        if (viewMode == 0) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    tabs.forEachIndexed { idx, label ->
                        FilterChip(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            label = { ChipText(label) }
                        )
                    }
                }
            }

            item {
                SurfaceCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = "${tabs[selectedTab]} · ${tr("Spent", "支出", "Belanja")}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = formatRM(current.expenseCents),
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum")
                        )

                        if (compareBaseline != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            val diff = current.expenseCents - compareBaseline.expenseCents
                            val diffText = when {
                                compareBaseline.expenseCents == 0L -> tr("No $compareLabel data", "${compareLabel}暂无记录", "Tiada data $compareLabel")
                                diff > 0 -> "+${formatRM(diff)} vs $compareLabel"
                                diff < 0 -> "-${formatRM(abs(diff))} vs $compareLabel"
                                else -> tr("Same as $compareLabel", "与${compareLabel}持平", "Sama dgn $compareLabel")
                            }
                            Text(
                                text = diffText,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (diff > 0) semantic.danger else semantic.positive
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(tr("Count", "笔数", "Bil."), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${current.count}", fontWeight = FontWeight.SemiBold)
                            }
                            Column {
                                Text(tr("Income", "收入", "Masuk"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(formatRM(current.incomeCents), fontWeight = FontWeight.SemiBold, color = semantic.positive)
                            }
                            Column {
                                Text(tr("Transfer", "转账/充值", "Pindahan"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(formatRM(current.transferCents), fontWeight = FontWeight.SemiBold, color = semantic.info)
                            }
                        }

                        current.topTransaction?.let { top ->
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "${tr("Top", "最高", "Terbesar")}: ${top.category.emoji} ${top.merchant} (${formatRM(top.amountCents)})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                Text(tr("Categories", "分类明细", "Kategori"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }

            if (current.breakdowns.isEmpty()) {
                item {
                    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = tr("No expenses", "暂无支出", "Tiada perbelanjaan"),
                            modifier = Modifier.padding(20.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(current.breakdowns, key = { it.category.id }) { item ->
                    SurfaceCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { drilldownCatId = item.category.id },
                        cornerRadius = 14.dp
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${item.category.emoji} ${L10n.categoryName(item.category.id, lang)} (${item.count})",
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "${formatRM(item.totalCents)} · ${(item.ratio * 100).toInt()}%",
                                        fontWeight = FontWeight.Bold,
                                        color = item.category.color,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")
                                    )
                                    Icon(
                                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.width(18.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { item.ratio.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = item.category.color,
                                trackColor = item.category.color.copy(alpha = 0.16f)
                            )
                        }
                    }
                }
            }
        } else {
            item {
                val monthExpenseTotal = monthTxsByDate.values.flatten()
                    .filter { it.type == TransactionType.EXPENSE }
                    .sumOf { it.amountCents }

                SurfaceCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = {
                                calendarMonth = calendarMonth.minusMonths(1)
                                selectedDay = calendarMonth.atDay(1)
                            }) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "${calendarMonth.year}-${"%02d".format(calendarMonth.monthValue)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = formatRM(monthExpenseTotal),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(onClick = {
                                calendarMonth = calendarMonth.plusMonths(1)
                                selectedDay = calendarMonth.atDay(1)
                            }) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth()) {
                            (1..7).forEach { dow ->
                                Text(
                                    text = L10n.daySingle(dow, lang),
                                    modifier = Modifier.weight(1f),
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        val firstDay = calendarMonth.atDay(1)
                        val startOffset = firstDay.dayOfWeek.value - 1
                        val daysInMonth = calendarMonth.lengthOfMonth()
                        val totalCells = ((startOffset + daysInMonth + 6) / 7) * 7

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (rowStart in 0 until totalCells step 7) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    for (col in 0 until 7) {
                                        val cellIdx = rowStart + col
                                        val dayNum = cellIdx - startOffset + 1
                                        if (dayNum in 1..daysInMonth) {
                                            val date = calendarMonth.atDay(dayNum)
                                            val dayTxs = monthTxsByDate[date].orEmpty()
                                            val daySpent = dayTxs
                                                .filter { it.type == TransactionType.EXPENSE }
                                                .sumOf { it.amountCents }
                                            val isSelected = selectedDay == date
                                            val bg = when {
                                                isSelected -> MaterialTheme.colorScheme.primaryContainer
                                                daySpent >= 10000L -> semantic.dangerContainer
                                                daySpent > 0L -> semantic.positiveContainer
                                                else -> Color.Transparent
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(50.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(bg)
                                                    .then(
                                                        if (isSelected) Modifier.border(
                                                            1.5.dp,
                                                            MaterialTheme.colorScheme.primary,
                                                            RoundedCornerShape(8.dp)
                                                        ) else Modifier
                                                    )
                                                    .clickable { selectedDay = date },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                    Text(
                                                        text = dayNum.toString(),
                                                        fontSize = 13.sp,
                                                        fontWeight = if (date == LocalDate.now() || isSelected) FontWeight.Bold else FontWeight.Normal,
                                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                                    )
                                                    if (daySpent > 0L) {
                                                        val compact = if (daySpent >= 100000L) {
                                                            "${daySpent / 100}"
                                                        } else {
                                                            String.format(Locale.US, "%.0f", daySpent / 100.0)
                                                        }
                                                        Text(
                                                            text = compact,
                                                            fontSize = 10.sp,
                                                            color = if (daySpent >= 10000L) semantic.danger else semantic.positive,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Clip
                                                        )
                                                    }
                                                }
                                            }
                                        } else {
                                            Spacer(modifier = Modifier.weight(1f).height(50.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            val activeDate = selectedDay ?: LocalDate.now()
            val dayList = monthTxsByDate[activeDate].orEmpty()
            val dayExpenseSum = dayList.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountCents }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${activeDate.monthValue}/${activeDate.dayOfMonth} (${dayList.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = formatRM(dayExpenseSum),
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (dayList.isEmpty()) {
                item {
                    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = tr("No records", "当天无记录", "Tiada rekod"),
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(dayList, key = { it.id }) { tx ->
                    TransactionRow(
                        tx = tx,
                        timeText = timeFmt.format(Date(tx.timestamp)),
                        onClick = { editingTx = tx }
                    )
                }
            }
        }
    }

    drilldownCatId?.let { catId ->
        val cat = Categories.byId(catId)
        val (rangeStart, rangeEnd) = activeRange
        val matching = remember(allTransactions, catId, rangeStart, rangeEnd) {
            allTransactions.filter { tx ->
                tx.type == TransactionType.EXPENSE &&
                    tx.categoryId == catId &&
                    tx.timestamp >= rangeStart &&
                    tx.timestamp < rangeEnd
            }
        }
        val prevCatSum = remember(allTransactions, catId, baselineRange) {
            baselineRange?.let { (bs, be) ->
                allTransactions.filter { tx ->
                    tx.type == TransactionType.EXPENSE &&
                        tx.categoryId == catId &&
                        tx.timestamp >= bs &&
                        tx.timestamp < be
                }.sumOf { it.amountCents }
            }
        }
        val catSum = matching.sumOf { it.amountCents }
        val avgCents = if (matching.isNotEmpty()) catSum / matching.size else 0L

        var mealFilter by remember(catId) { mutableStateOf<String?>(null) }
        var merchantFilter by remember(catId) { mutableStateOf<String?>(null) }

        val mealBuckets = remember(matching, catId, zone) {
            if (catId != Categories.FOOD.id) emptyList()
            else {
                val grouped = matching.groupBy { L10n.inferMealTag(it, zone) }
                (L10n.MEAL_TAGS + "OtherMeal").mapNotNull { tag ->
                    val list = grouped[tag].orEmpty()
                    if (list.isEmpty()) null
                    else Triple(tag, list.sumOf { it.amountCents }, list.size)
                }.sortedByDescending { it.second }
            }
        }

        val topMerchants = remember(matching) {
            matching.groupBy { it.merchant.trim().ifEmpty { "Unknown" } }
                .map { (name, list) -> Triple(name, list.sumOf { it.amountCents }, list.size) }
                .sortedByDescending { it.second }
                .take(5)
        }

        val visibleTxs = remember(matching, mealFilter, merchantFilter, zone) {
            matching.filter { tx ->
                val okMeal = mealFilter == null || L10n.inferMealTag(tx, zone) == mealFilter
                val okMerch = merchantFilter == null || tx.merchant.trim().equals(merchantFilter, ignoreCase = false)
                okMeal && okMerch
            }
        }

        val topMeal = mealBuckets.firstOrNull { it.first != "OtherMeal" }
        val topMerchant = topMerchants.firstOrNull()
        val insightLine = when {
            catSum <= 0L -> ""
            topMeal != null && topMerchant != null -> {
                val mealPct = ((topMeal.second * 100) / catSum).toInt()
                tr(
                    "Focus: ${L10n.mealTagLabel(topMeal.first, lang)} ($mealPct%) · ${topMerchant.first} (${formatRM(topMerchant.second)})",
                    "重点：${L10n.mealTagLabel(topMeal.first, lang)} ($mealPct%) · ${topMerchant.first} (${formatRM(topMerchant.second)})",
                    "Fokus: ${L10n.mealTagLabel(topMeal.first, lang)} ($mealPct%) · ${topMerchant.first} (${formatRM(topMerchant.second)})"
                )
            }
            topMerchant != null -> {
                val mPct = ((topMerchant.second * 100) / catSum).toInt()
                tr(
                    "Top driver: ${topMerchant.first} (${formatRM(topMerchant.second)} · $mPct%)",
                    "主开销：${topMerchant.first}（${formatRM(topMerchant.second)} · $mPct%）",
                    "Utama: ${topMerchant.first} (${formatRM(topMerchant.second)} · $mPct%)"
                )
            }
            else -> ""
        }

        LedgerDialog(
            onDismissRequest = { drilldownCatId = null },
            title = {
                Text(
                    text = "${cat.emoji} ${L10n.categoryName(catId, lang)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = formatRM(catSum),
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = cat.color
                )
            },
            content = {
                if (matching.isEmpty()) {
                    Text(tr("No records", "暂无记录", "Tiada rekod"))
                } else {
                    LazyColumn(
                        modifier = Modifier.height(440.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Summary metrics + period comparison + actionable focus line
                        item {
                            SurfaceCard(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 14.dp,
                                containerColor = cat.color.copy(alpha = 0.08f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = tr(
                                                "${matching.size} tx · Avg ${formatRM(avgCents)}",
                                                "${matching.size} 笔 · 均 ${formatRM(avgCents)}",
                                                "${matching.size} rekod · Purata ${formatRM(avgCents)}"
                                            ),
                                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (prevCatSum != null) {
                                            val diff = catSum - prevCatSum
                                            val pctText = if (prevCatSum > 0L) " (${if (diff >= 0) "+" else ""}${((diff * 100) / prevCatSum)}%)" else ""
                                            val diffColor = when {
                                                diff > 0L -> semantic.danger
                                                diff < 0L -> semantic.positive
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                            Text(
                                                text = when {
                                                    prevCatSum == 0L -> tr("New vs $compareLabel", "较${compareLabel}新增", "Baru")
                                                    diff > 0L -> "+${formatRM(diff)}$pctText"
                                                    diff < 0L -> "-${formatRM(abs(diff))}$pctText"
                                                    else -> tr("Flat", "持平", "Sama")
                                                },
                                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                fontWeight = FontWeight.Bold,
                                                color = diffColor
                                            )
                                        }
                                    }
                                    if (insightLine.isNotEmpty()) {
                                        Text(
                                            text = insightLine,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        // Food meal-period breakdown (%)
                        if (mealBuckets.isNotEmpty()) {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = tr("By Meal Time (tap to filter)", "按餐次占比（点击筛选）", "Mengikut Waktu Makan"),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    mealBuckets.forEach { (tag, sumCents, count) ->
                                        val ratio = if (catSum > 0L) sumCents.toFloat() / catSum.toFloat() else 0f
                                        val pct = (ratio * 100).toInt()
                                        val active = mealFilter == tag
                                        val barColor = when (tag) {
                                            "Breakfast" -> Color(0xFFF59E0B)
                                            "Lunch" -> Color(0xFF10B981)
                                            "Dinner" -> Color(0xFFEF4444)
                                            "Supper" -> Color(0xFF6366F1)
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    if (active) barColor.copy(alpha = 0.14f)
                                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                                )
                                                .clickable {
                                                    mealFilter = if (active) null else tag
                                                }
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "${L10n.mealTagEmoji(tag)} ${L10n.mealTagLabel(tag, lang)} ($count)",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = "${formatRM(sumCents)} · $pct%",
                                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                                    fontWeight = FontWeight.Bold,
                                                    color = barColor
                                                )
                                            }
                                            LinearProgressIndicator(
                                                progress = { ratio.coerceIn(0f, 1f) },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(6.dp)
                                                    .clip(RoundedCornerShape(3.dp)),
                                                color = barColor,
                                                trackColor = barColor.copy(alpha = 0.16f)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Top Merchants breakdown (%)
                        if (topMerchants.size >= 2 || (topMerchants.isNotEmpty() && catId != Categories.FOOD.id)) {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = tr("Top Places (tap to filter)", "消费最多商户（点击筛选）", "Tempat Tertinggi"),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    topMerchants.forEach { (merch, sumCents, count) ->
                                        val ratio = if (catSum > 0L) sumCents.toFloat() / catSum.toFloat() else 0f
                                        val pct = (ratio * 100).toInt()
                                        val active = merchantFilter == merch
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    if (active) cat.color.copy(alpha = 0.14f)
                                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                                                )
                                                .clickable {
                                                    merchantFilter = if (active) null else merch
                                                }
                                                .padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "$merch ($count)",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "${formatRM(sumCents)} · $pct%",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                    fontWeight = FontWeight.Bold,
                                                    color = cat.color
                                                )
                                            }
                                            LinearProgressIndicator(
                                                progress = { ratio.coerceIn(0f, 1f) },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(5.dp)
                                                    .clip(RoundedCornerShape(3.dp)),
                                                color = cat.color,
                                                trackColor = cat.color.copy(alpha = 0.14f)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Filtered records header
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = tr(
                                        "Records (${visibleTxs.size})",
                                        "明细 (${visibleTxs.size})",
                                        "Rekod (${visibleTxs.size})"
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (mealFilter != null || merchantFilter != null) {
                                    TextButton(onClick = { mealFilter = null; merchantFilter = null }) {
                                        Text(tr("Clear filter", "清除筛选", "Reset"), fontSize = 11.sp)
                                    }
                                }
                            }
                        }

                        items(visibleTxs, key = { it.id }) { tx ->
                            TransactionRow(
                                tx = tx,
                                timeText = drillDateTimeFmt.format(Date(tx.timestamp)),
                                onClick = { editingTx = tx }
                            )
                        }
                    }
                }
            },
            actions = {
                PrimaryBtn(tr("Close", "关闭", "Tutup"), { drilldownCatId = null })
            }
        )
    }

    editingTx?.let { currentTx ->
        TransactionEditorDialog(
            initial = currentTx,
            onDismiss = { editingTx = null },
            onSave = { tx, learnRule ->
                onSaveTransaction(tx, learnRule)
                editingTx = null
            },
            onDelete = {
                onDeleteTransaction(currentTx.id)
                editingTx = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RulesAndTesterScreen(
    rules: List<MerchantRule>,
    onAddRule: (String, String) -> Unit,
    onDeleteRule: (Long) -> Unit,
    onSimulateNotification: (String, String, String, String) -> String
) {
    var keywordInput by remember { mutableStateOf("") }
    var selectedCatId by remember { mutableStateOf(Categories.FOOD.id) }
    val lang = LocalAppLang.current

    var simTitle by remember { mutableStateOf("Payment Successful") }
    var simText by remember { mutableStateOf("You have successfully paid RM 12.90 to ZUS COFFEE. Tap to view details.") }
    var simResult by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(tr("Rules & Tester", "分类规则与测试", "Peraturan & Uji"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }

        item {
            SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(tr("Simulate Notification", "模拟通知测试", "Uji Notifikasi"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryBtn("TNG RM12.90", {
                            simResult = onSimulateNotification(
                                "my.com.tngdigital.ewallet",
                                "TNG",
                                "Payment Successful",
                                "You have successfully paid RM 12.90 to ZUS COFFEE BUKIT BINTANG."
                            )
                        }, Modifier.weight(1f))
                        SecondaryBtn("MAE RM16.50", {
                            simResult = onSimulateNotification(
                                "com.maybank2u.life",
                                "Maybank",
                                "DuitNow QR Payment",
                                "Successful payment of RM 16.50 to RESTORAN NASI LEMAK via DuitNow."
                            )
                        }, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryBtn("TNG RM34.80", {
                            simResult = onSimulateNotification(
                                "my.com.tngdigital.ewallet",
                                "TNG",
                                "Payment Successful",
                                "You have successfully paid RM 34.80 to 99 SPEEDMART SDN BHD."
                            )
                        }, Modifier.weight(1f))
                        SecondaryBtn(tr("Top-up RM100", "充 TNG 防重", "Isi semula"), {
                            simResult = onSimulateNotification(
                                "com.maybank2u.life",
                                "Maybank",
                                "Transfer Successful",
                                "Successful payment of RM 100.00 to TNG DIGITAL SDN BHD via DuitNow."
                            )
                        }, Modifier.weight(1f))
                    }

                    OutlinedTextField(
                        value = simTitle,
                        onValueChange = { simTitle = it },
                        label = { Text(tr("Title", "标题", "Tajuk")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = simText,
                        onValueChange = { simText = it },
                        label = { Text(tr("Body", "内容", "Isi")) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    PrimaryBtn(tr("Parse & Log", "执行解析", "Uji & Rekod"), {
                        simResult = onSimulateNotification("my.com.tngdigital.ewallet", "TNG", simTitle, simText)
                    })

                    if (simResult.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .padding(10.dp)
                        ) {
                            Text(
                                text = simResult,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        }

        item {
            SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(tr("Add Merchant Rule", "新增商户规则", "Tambah Peraturan"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = keywordInput,
                        onValueChange = { keywordInput = it },
                        label = { Text(tr("Keyword", "关键词", "Kata kunci")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Categories.expenseCategories.forEach { cat ->
                            FilterChip(
                                selected = selectedCatId == cat.id,
                                onClick = { selectedCatId = cat.id },
                                label = { Text("${cat.emoji} ${L10n.categoryName(cat.id, lang)}", fontSize = 12.sp) }
                            )
                        }
                    }
                    PrimaryBtn(tr("Add & Sync History", "添加并同步历史", "Tambah & Segerak"), {
                        if (keywordInput.trim().length >= 2) {
                            onAddRule(keywordInput.trim(), selectedCatId)
                            keywordInput = ""
                        }
                    })
                }
            }
        }

        item {
            Text(
                text = tr("Saved Rules (${rules.size})", "已记忆规则 (${rules.size})", "Peraturan (${rules.size})"),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }

        if (rules.isEmpty()) {
            item {
                Text(
                    text = tr("No custom rules yet", "暂无规则", "Tiada peraturan"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(rules, key = { it.id }) { rule ->
                val cat = Categories.byId(rule.categoryId)
                SurfaceCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 12.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(cat.emoji, fontSize = 18.sp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(rule.keyword, fontWeight = FontWeight.SemiBold)
                                Text(L10n.categoryName(cat.id, lang), style = MaterialTheme.typography.labelSmall, color = cat.color)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { onAddRule(rule.keyword, rule.categoryId) }) {
                                Text(tr("Sync", "同步", "Segerak"), fontSize = 12.sp)
                            }
                            IconButton(onClick = { onDeleteRule(rule.id) }) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = tr("Delete", "删除", "Padam"),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

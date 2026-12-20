package com.autoledgermy.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import com.autoledgermy.app.data.Categories
import com.autoledgermy.app.data.MerchantRule
import com.autoledgermy.app.data.PeriodSummary
import com.autoledgermy.app.data.Transaction
import com.autoledgermy.app.data.TransactionType
import com.autoledgermy.app.data.formatRM
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@Composable
fun ReportsScreen(
    allTransactions: List<Transaction>,
    thisWeek: PeriodSummary,
    lastWeek: PeriodSummary,
    thisMonth: PeriodSummary,
    lastMonth: PeriodSummary,
    twoMonthsAgo: PeriodSummary,
    allTime: PeriodSummary
) {
    var viewMode by remember { mutableIntStateOf(0) }
    var selectedTab by remember { mutableIntStateOf(1) }
    val tabs = listOf("本周", "本月", "上月", "全部")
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
        0 -> "上周"
        1 -> "上月"
        2 -> "前月"
        else -> ""
    }

    val zone = ZoneId.systemDefault()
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("统计", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = viewMode == 0,
                        onClick = { viewMode = 0 },
                        label = { Text("报表") }
                    )
                    FilterChip(
                        selected = viewMode == 1,
                        onClick = { viewMode = 1 },
                        label = { Text("月历") }
                    )
                }
            }
        }

        if (viewMode == 0) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    tabs.forEachIndexed { idx, label ->
                        FilterChip(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            label = { Text(label) }
                        )
                    }
                }
            }

            item {
                SurfaceCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = "${tabs[selectedTab]}总支出",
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
                                compareBaseline.expenseCents == 0L -> "${compareLabel}暂无记录"
                                diff > 0 -> "比${compareLabel}多花了 ${formatRM(diff)}"
                                diff < 0 -> "比${compareLabel}少花了 ${formatRM(abs(diff))}"
                                else -> "与${compareLabel}持平"
                            }
                            Text(
                                text = "${compareLabel}支出 ${formatRM(compareBaseline.expenseCents)} · $diffText",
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
                                Text("笔数", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${current.count}", fontWeight = FontWeight.SemiBold)
                            }
                            Column {
                                Text("收入", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(formatRM(current.incomeCents), fontWeight = FontWeight.SemiBold, color = semantic.positive)
                            }
                            Column {
                                Text("转账", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(formatRM(current.transferCents), fontWeight = FontWeight.SemiBold, color = semantic.info)
                            }
                        }

                        current.topTransaction?.let { top ->
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "单笔最高：${top.category.emoji} ${top.merchant}（${formatRM(top.amountCents)}）",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    text = "分类消费明细",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            if (current.breakdowns.isEmpty()) {
                item {
                    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "该时间段内暂无支出记录。",
                            modifier = Modifier.padding(20.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(current.breakdowns, key = { it.category.id }) { item ->
                    SurfaceCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${item.category.emoji} ${item.category.name}（${item.count} 笔）",
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${formatRM(item.totalCents)} · ${(item.ratio * 100).toInt()}%",
                                    fontWeight = FontWeight.Bold,
                                    color = item.category.color,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")
                                )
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
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "上个月")
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "${calendarMonth.year}年 ${calendarMonth.monthValue}月",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "当月总支出 ${formatRM(monthExpenseTotal)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(onClick = {
                                calendarMonth = calendarMonth.plusMonths(1)
                                selectedDay = calendarMonth.atDay(1)
                            }) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "下个月")
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth()) {
                            listOf("一", "二", "三", "四", "五", "六", "日").forEach { w ->
                                Text(
                                    text = w,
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
                        text = "${activeDate.monthValue}月${activeDate.dayOfMonth}日明细（${dayList.size} 笔）",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "支出 ${formatRM(dayExpenseSum)}",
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
                            text = "当天没有消费记录。",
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
                        onClick = {}
                    )
                }
            }
        }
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

    var simTitle by remember { mutableStateOf("Payment Successful") }
    var simText by remember { mutableStateOf("You have successfully paid RM 12.90 to ZUS COFFEE. Tap to view details.") }
    var simResult by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("规则与测试", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }

        item {
            SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("通知测试", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryBtn("TNG 咖啡", {
                            simResult = onSimulateNotification(
                                "my.com.tngdigital.ewallet",
                                "TNG",
                                "Payment Successful",
                                "You have successfully paid RM 12.90 to ZUS COFFEE BUKIT BINTANG."
                            )
                        }, Modifier.weight(1f))
                        SecondaryBtn("MAE 餐饮", {
                            simResult = onSimulateNotification(
                                "com.maybank2u.life",
                                "Maybank",
                                "DuitNow QR Payment",
                                "Successful payment of RM 16.50 to RESTORAN NASI LEMAK ANTARABANGSA via DuitNow."
                            )
                        }, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryBtn("TNG 日用", {
                            simResult = onSimulateNotification(
                                "my.com.tngdigital.ewallet",
                                "TNG",
                                "Payment Successful",
                                "You have successfully paid RM 34.80 to 99 SPEEDMART SDN BHD."
                            )
                        }, Modifier.weight(1f))
                        SecondaryBtn("MAE 充 TNG", {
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
                        label = { Text("标题") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = simText,
                        onValueChange = { simText = it },
                        label = { Text("内容") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    PrimaryBtn("执行测试", {
                        simResult = onSimulateNotification(
                            "my.com.tngdigital.ewallet",
                            "TNG",
                            simTitle,
                            simText
                        )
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
                    Text("新增商户规则", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = keywordInput,
                        onValueChange = { keywordInput = it },
                        label = { Text("商户关键词") },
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
                                label = { Text("${cat.emoji} ${cat.name}", fontSize = 12.sp) }
                            )
                        }
                    }
                    PrimaryBtn("添加规则", {
                        if (keywordInput.trim().length >= 2) {
                            onAddRule(keywordInput.trim(), selectedCatId)
                            keywordInput = ""
                        }
                    })
                }
            }
        }

        item {
            Text("已保存规则（${rules.size}）", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }

        if (rules.isEmpty()) {
            item {
                Text("暂无自定义规则", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                Text(cat.name, style = MaterialTheme.typography.labelSmall, color = cat.color)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.TextButton(
                                onClick = { onAddRule(rule.keyword, rule.categoryId) }
                            ) {
                                Text("同步历史", fontSize = 12.sp)
                            }
                            IconButton(onClick = { onDeleteRule(rule.id) }) {
                                Icon(
                                    Icons.Default.Delete,
                                    contentDescription = "删除规则",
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

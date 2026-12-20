package com.autoledgermy.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autoledgermy.app.data.BillCycle
import com.autoledgermy.app.data.BillScheduleHelper
import com.autoledgermy.app.data.BudgetLimit
import com.autoledgermy.app.data.Categories
import com.autoledgermy.app.data.PeriodSummary
import com.autoledgermy.app.data.RecurringBill
import com.autoledgermy.app.data.formatRM
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

@Composable
fun BillsAndBudgetsScreen(
    bills: List<RecurringBill>,
    budgets: List<BudgetLimit>,
    thisMonth: PeriodSummary,
    reserveBillsInDailyBudget: Boolean,
    onToggleReserveBills: (Boolean) -> Unit,
    onSaveBill: (RecurringBill) -> Unit,
    onDeleteBill: (Long) -> Unit,
    onMarkBillPaid: (RecurringBill, String) -> Unit,
    onPreviewBillReminder: (RecurringBill) -> Unit,
    onSaveBudget: (String, Long) -> Unit,
    onDeleteBudget: (String) -> Unit
) {
    var editingBill by remember { mutableStateOf<RecurringBill?>(null) }
    var showAddBill by remember { mutableStateOf(false) }
    var showBudgetDialog by remember { mutableStateOf(false) }
    var editingBudgetCatId by remember { mutableStateOf<String?>(null) }

    val today = LocalDate.now()
    val dateFmt = remember { DateTimeFormatter.ofPattern("yyyy-MM-dd") }
    val semantic = LedgerTheme.colors

    val monthlyFixedTotal = remember(bills) {
        bills.filter { it.enabled && it.cycle == BillCycle.MONTHLY }.sumOf { it.amountCents }
    }
    val yearlyFixedTotal = remember(bills) {
        bills.filter { it.enabled && it.cycle == BillCycle.YEARLY }.sumOf { it.amountCents }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("提醒与预算", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }

        // ---- 1. 固定账单 ----
        item {
            SurfaceCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("固定账单", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = "月 ${formatRM(monthlyFixedTotal)} · 年 ${formatRM(yearlyFixedTotal)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    PrimaryBtn("+ 新增", { showAddBill = true })
                }
            }
        }

        items(bills, key = { it.id }) { bill ->
            val status = remember(bill, today) { BillScheduleHelper.evaluate(bill, today) }
            val cat = Categories.byId(bill.categoryId)
            val cycleText = when (bill.cycle) {
                BillCycle.MONTHLY -> "每月 ${bill.dueDay} 日"
                BillCycle.YEARLY -> "每年 ${bill.dueMonth} 月 ${bill.dueDay} 日"
            }
            val dueBadgeColor = when {
                status.isPaidThisPeriod -> semantic.positive
                status.daysUntilDue < 0 -> semantic.danger
                status.daysUntilDue <= bill.remindDaysBefore -> semantic.warning
                else -> MaterialTheme.colorScheme.primary
            }
            val dueBadgeBg = when {
                status.isPaidThisPeriod -> semantic.positiveContainer
                status.daysUntilDue < 0 -> semantic.dangerContainer
                status.daysUntilDue <= bill.remindDaysBefore -> semantic.warningContainer
                else -> MaterialTheme.colorScheme.primaryContainer
            }
            val dueBadgeText = when {
                status.isPaidThisPeriod -> "已付 · 下期 ${status.nextDueDate.format(dateFmt)}"
                status.daysUntilDue < 0 -> "逾期 ${abs(status.daysUntilDue)} 天"
                status.daysUntilDue == 0L -> "今天到期"
                else -> "${status.daysUntilDue} 天后到期"
            }

            SurfaceCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { editingBill = bill },
                cornerRadius = 14.dp
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Text(cat.emoji, fontSize = 20.sp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(bill.name, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "$cycleText · 提前 ${bill.remindDaysBefore} 天提醒" + if (!bill.enabled) "（已暂停）" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            text = formatRM(bill.amountCents),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = dueBadgeBg
                        ) {
                            Text(
                                text = dueBadgeText,
                                color = dueBadgeColor,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SecondaryBtn("测试", { onPreviewBillReminder(bill) })
                            if (!status.isPaidThisPeriod) {
                                PrimaryBtn("已付", { onMarkBillPaid(bill, status.currentPeriodKey) })
                            }
                        }
                    }
                }
            }
        }

        // ---- 2. 月预算 ----
        item {
            Spacer(modifier = Modifier.height(4.dp))
            SurfaceCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 18.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("月预算", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (budgets.isEmpty()) "80% / 100% 自动提醒" else "已设 ${budgets.size} 项上限",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    PrimaryBtn("+ 预算", {
                        editingBudgetCatId = null
                        showBudgetDialog = true
                    })
                }
            }
        }

        item {
            SurfaceCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("日额度预留待付月费", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = reserveBillsInDailyBudget,
                        onCheckedChange = onToggleReserveBills
                    )
                }
            }
        }

        if (budgets.isEmpty()) {
            item {
                SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "暂无预算",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            val sortedBudgets = budgets.sortedBy { if (it.categoryId == BudgetLimit.TOTAL_BUDGET_ID) 0 else 1 }
            items(sortedBudgets, key = { it.categoryId }) { budget ->
                val isTotal = budget.categoryId == BudgetLimit.TOTAL_BUDGET_ID
                val spentCents = if (isTotal) {
                    thisMonth.expenseCents
                } else {
                    thisMonth.breakdowns.firstOrNull { it.category.id == budget.categoryId }?.totalCents ?: 0L
                }
                val label = if (isTotal) {
                    "💰 本月总消费预算"
                } else {
                    val cat = Categories.byId(budget.categoryId)
                    "${cat.emoji} ${cat.name}"
                }
                val ratio = if (budget.limitCents > 0L) spentCents.toFloat() / budget.limitCents.toFloat() else 0f
                val pct = (ratio * 100f).toInt()
                val barColor = when {
                    ratio >= 1.0f -> semantic.danger
                    ratio >= 0.8f -> semantic.warning
                    else -> MaterialTheme.colorScheme.primary
                }
                val remaining = budget.limitCents - spentCents

                SurfaceCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            editingBudgetCatId = budget.categoryId
                            showBudgetDialog = true
                        },
                    cornerRadius = 14.dp
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(label, fontWeight = FontWeight.Bold)
                            Text(
                                text = "${pct}%",
                                fontWeight = FontWeight.Bold,
                                color = barColor
                            )
                        }
                        LinearProgressIndicator(
                            progress = { ratio.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = barColor,
                            trackColor = barColor.copy(alpha = 0.16f)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "已用 ${formatRM(spentCents)} / ${formatRM(budget.limitCents)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (remaining >= 0) "剩余 ${formatRM(remaining)}" else "超支 ${formatRM(abs(remaining))}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                color = barColor
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    if (showAddBill) {
        RecurringBillEditorDialog(
            initial = null,
            onDismiss = { showAddBill = false },
            onSave = {
                onSaveBill(it)
                showAddBill = false
            },
            onDelete = null
        )
    }

    editingBill?.let { current ->
        RecurringBillEditorDialog(
            initial = current,
            onDismiss = { editingBill = null },
            onSave = {
                onSaveBill(it)
                editingBill = null
            },
            onDelete = {
                onDeleteBill(current.id)
                editingBill = null
            }
        )
    }

    if (showBudgetDialog) {
        BudgetEditorDialog(
            initialCategoryId = editingBudgetCatId,
            existingBudgets = budgets,
            onDismiss = { showBudgetDialog = false },
            onSave = { catId, limitCents ->
                onSaveBudget(catId, limitCents)
                showBudgetDialog = false
            },
            onDelete = { catId ->
                onDeleteBudget(catId)
                showBudgetDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecurringBillEditorDialog(
    initial: RecurringBill?,
    onDismiss: () -> Unit,
    onSave: (RecurringBill) -> Unit,
    onDelete: (() -> Unit)?
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var amountText by remember {
        mutableStateOf(if (initial != null) String.format(Locale.US, "%.2f", initial.amountCents / 100.0) else "")
    }
    var cycle by remember { mutableStateOf(initial?.cycle ?: BillCycle.MONTHLY) }
    var dueMonthText by remember { mutableStateOf((initial?.dueMonth ?: 1).toString()) }
    var dueDayText by remember { mutableStateOf((initial?.dueDay ?: 1).toString()) }
    var remindBeforeText by remember { mutableStateOf((initial?.remindDaysBefore ?: 3).toString()) }
    var categoryId by remember { mutableStateOf(initial?.categoryId ?: Categories.HOUSING.id) }
    var enabled by remember { mutableStateOf(initial?.enabled ?: true) }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    val semantic = LedgerTheme.colors

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (initial == null) "新增固定账单提醒" else "编辑固定账单")
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = null, tint = semantic.danger, modifier = Modifier.size(18.dp))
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
                if (initial == null) {
                    Text("快捷模板", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(onClick = {
                            name = "房租"; cycle = BillCycle.MONTHLY; dueDayText = "1"; remindBeforeText = "3"; categoryId = Categories.HOUSING.id
                        }) { Text("🏠 房租", fontSize = 12.sp) }
                        OutlinedButton(onClick = {
                            name = "Unifi 网费"; cycle = BillCycle.MONTHLY; dueDayText = "15"; remindBeforeText = "3"; categoryId = Categories.BILLS.id
                        }) { Text("💡 网费/水电", fontSize = 12.sp) }
                        OutlinedButton(onClick = {
                            name = "车险 & 路税"; cycle = BillCycle.YEARLY; dueMonthText = "6"; dueDayText = "1"; remindBeforeText = "14"; categoryId = Categories.TRANSPORT.id
                        }) { Text("🚗 车险年费", fontSize = 12.sp) }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("账单名称（如：房租、TNB、保险）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("预计金额 (RM)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BillCycle.entries.forEach { c ->
                        FilterChip(
                            selected = cycle == c,
                            onClick = { cycle = c },
                            label = { Text("${c.label}账单") }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (cycle == BillCycle.YEARLY) {
                        OutlinedTextField(
                            value = dueMonthText,
                            onValueChange = { dueMonthText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("月份") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = dueDayText,
                        onValueChange = { dueDayText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("到期日") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = remindBeforeText,
                        onValueChange = { remindBeforeText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("提前几天") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("记账分类", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Categories.expenseCategories.forEach { cat ->
                        FilterChip(
                            selected = categoryId == cat.id,
                            onClick = { categoryId = cat.id },
                            label = { Text("${cat.emoji} ${cat.name}", fontSize = 12.sp) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("启用到期提醒通知")
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("备注（如：银行账号/屋主）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = amountText.replace(",", "").toDoubleOrNull() ?: return@Button
                val cents = (amt * 100.0).roundToLong()
                if (cents <= 0L || name.trim().isEmpty()) return@Button
                val bill = RecurringBill(
                    id = initial?.id ?: 0L,
                    name = name.trim(),
                    amountCents = cents,
                    categoryId = categoryId,
                    cycle = cycle,
                    dueDay = (dueDayText.toIntOrNull() ?: 1).coerceIn(1, 31),
                    dueMonth = (dueMonthText.toIntOrNull() ?: 1).coerceIn(1, 12),
                    remindDaysBefore = (remindBeforeText.toIntOrNull() ?: 3).coerceIn(0, 30),
                    enabled = enabled,
                    lastPaidPeriod = initial?.lastPaidPeriod ?: "",
                    lastRemindedPeriod = initial?.lastRemindedPeriod ?: "",
                    note = note.trim()
                )
                onSave(bill)
            }) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BudgetEditorDialog(
    initialCategoryId: String?,
    existingBudgets: List<BudgetLimit>,
    onDismiss: () -> Unit,
    onSave: (String, Long) -> Unit,
    onDelete: (String) -> Unit
) {
    var selectedCatId by remember { mutableStateOf(initialCategoryId ?: BudgetLimit.TOTAL_BUDGET_ID) }
    val existing = existingBudgets.firstOrNull { it.categoryId == selectedCatId }
    var limitText by remember(selectedCatId) {
        mutableStateOf(existing?.let { String.format(Locale.US, "%.0f", it.limitCents / 100.0) } ?: "")
    }
    val semantic = LedgerTheme.colors

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("设置月度预算上限") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("选择预算对象", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(
                        selected = selectedCatId == BudgetLimit.TOTAL_BUDGET_ID,
                        onClick = { selectedCatId = BudgetLimit.TOTAL_BUDGET_ID },
                        label = { Text("💰 本月总消费", fontSize = 12.sp) }
                    )
                    Categories.expenseCategories.forEach { cat ->
                        FilterChip(
                            selected = selectedCatId == cat.id,
                            onClick = { selectedCatId = cat.id },
                            label = { Text("${cat.emoji} ${cat.name}", fontSize = 12.sp) }
                        )
                    }
                }

                OutlinedTextField(
                    value = limitText,
                    onValueChange = { limitText = it },
                    label = { Text("每月预算上限 (RM)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = limitText.replace(",", "").toDoubleOrNull() ?: return@Button
                val cents = (amt * 100.0).roundToLong()
                if (cents > 0L) onSave(selectedCatId, cents)
            }) { Text("保存") }
        },
        dismissButton = {
            Row {
                if (existing != null) {
                    TextButton(onClick = { onDelete(selectedCatId) }) {
                        Text("移除预算", color = semantic.danger)
                    }
                }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        }
    )
}

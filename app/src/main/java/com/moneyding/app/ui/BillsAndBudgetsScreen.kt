package com.moneyding.app.ui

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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moneyding.app.data.BillCycle
import com.moneyding.app.data.BillScheduleHelper
import com.moneyding.app.data.BudgetLimit
import com.moneyding.app.data.Categories
import com.moneyding.app.data.L10n
import com.moneyding.app.data.LocalAppLang
import com.moneyding.app.data.PeriodSummary
import com.moneyding.app.data.RecurringBill
import com.moneyding.app.data.formatRM
import com.moneyding.app.data.tr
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

    val lang = LocalAppLang.current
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
            Text(tr("Bills & Budget", "提醒与预算", "Bil & Bajet"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }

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
                        Text(tr("Recurring Bills", "固定账单", "Bil Berulang"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = tr(
                                "Mo ${formatRM(monthlyFixedTotal)} · Yr ${formatRM(yearlyFixedTotal)}",
                                "月 ${formatRM(monthlyFixedTotal)} · 年 ${formatRM(yearlyFixedTotal)}",
                                "Bln ${formatRM(monthlyFixedTotal)} · Thn ${formatRM(yearlyFixedTotal)}"
                            ),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    PrimaryBtn(tr("+ Add", "+ 新增", "+ Tambah"), { showAddBill = true })
                }
            }
        }

        items(bills, key = { it.id }) { bill ->
            val status = remember(bill, today) { BillScheduleHelper.evaluate(bill, today) }
            val cat = Categories.byId(bill.categoryId)
            val cycleText = when (bill.cycle) {
                BillCycle.MONTHLY -> tr("Day ${bill.dueDay}/mo", "每月 ${bill.dueDay} 日", "Hb ${bill.dueDay}/bln")
                BillCycle.YEARLY -> tr("${bill.dueMonth}/${bill.dueDay}/yr", "每年 ${bill.dueMonth} 月 ${bill.dueDay} 日", "${bill.dueDay}/${bill.dueMonth}/thn")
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
                status.isPaidThisPeriod -> tr("Paid · Next ${status.nextDueDate.format(dateFmt)}", "已付 · 下期 ${status.nextDueDate.format(dateFmt)}", "Dibayar · ${status.nextDueDate.format(dateFmt)}")
                status.daysUntilDue < 0 -> tr("Overdue ${abs(status.daysUntilDue)}d", "逾期 ${abs(status.daysUntilDue)} 天", "Lewat ${abs(status.daysUntilDue)}h")
                status.daysUntilDue == 0L -> tr("Due today", "今天到期", "Tamat hari ini")
                else -> tr("In ${status.daysUntilDue}d", "${status.daysUntilDue} 天后到期", "Dalam ${status.daysUntilDue}h")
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
                                    text = "$cycleText · ${tr("-${bill.remindDaysBefore}d", "提前 ${bill.remindDaysBefore} 天", "-${bill.remindDaysBefore}h")}" +
                                        if (!bill.enabled) tr(" (Paused)", "（暂停）", " (Jeda)") else "",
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
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = dueBadgeBg,
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            Text(
                                text = dueBadgeText,
                                color = dueBadgeColor,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SecondaryBtn(tr("Test", "测试", "Uji"), { onPreviewBillReminder(bill) })
                            if (!status.isPaidThisPeriod) {
                                PrimaryBtn(tr("Paid", "已付", "Bayar"), { onMarkBillPaid(bill, status.currentPeriodKey) })
                            }
                        }
                    }
                }
            }
        }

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
                        Text(tr("Monthly Budget", "月预算", "Bajet Bulanan"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (budgets.isEmpty()) {
                                tr("Alert at 80% / 100%", "80% / 100% 自动提醒", "Amaran 80% / 100%")
                            } else {
                                tr("${budgets.size} active limits", "已设 ${budgets.size} 项上限", "${budgets.size} had aktif")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    PrimaryBtn(tr("+ Budget", "+ 预算", "+ Bajet"), {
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
                    Text(
                        tr("Reserve unpaid bills in daily limit", "日额度预留待付月费", "Simpan bil dalam had harian"),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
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
                        text = tr("No budgets set", "暂无预算", "Tiada bajet"),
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
                    tr("💰 Monthly Total", "💰 本月总预算", "💰 Jumlah Bulanan")
                } else {
                    val cat = Categories.byId(budget.categoryId)
                    "${cat.emoji} ${L10n.categoryName(cat.id, lang)}"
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
                            Text(text = "$pct%", fontWeight = FontWeight.Bold, color = barColor)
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
                                text = "${formatRM(spentCents)} / ${formatRM(budget.limitCents)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (remaining >= 0) {
                                    tr("Left ${formatRM(remaining)}", "剩余 ${formatRM(remaining)}", "Baki ${formatRM(remaining)}")
                                } else {
                                    tr("Over ${formatRM(abs(remaining))}", "超支 ${formatRM(abs(remaining))}", "Lebih ${formatRM(abs(remaining))}")
                                },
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
    val lang = LocalAppLang.current

    LedgerDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initial == null) tr("New Bill", "新增账单", "Bil Baru") else tr("Edit Bill", "编辑账单", "Edit Bil"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            if (onDelete != null) {
                TextButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = null, tint = semantic.danger, modifier = Modifier.size(18.dp))
                    Text(tr("Delete", "删除", "Padam"), color = semantic.danger)
                }
            }
        },
        content = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(tr("Name", "名称", "Nama")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text(tr("Amount (RM)", "金额 (RM)", "Jumlah (RM)")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    BillCycle.entries.forEach { c ->
                        FilterChip(
                            selected = cycle == c,
                            onClick = { cycle = c },
                            label = { ChipText(L10n.cycleLabel(c, lang)) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (cycle == BillCycle.YEARLY) {
                        OutlinedTextField(
                            value = dueMonthText,
                            onValueChange = { dueMonthText = it.filter { ch -> ch.isDigit() } },
                            label = { Text(tr("Month", "月份", "Bulan")) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = dueDayText,
                        onValueChange = { dueDayText = it.filter { ch -> ch.isDigit() } },
                        label = { Text(tr("Day", "到期日", "Hari")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = remindBeforeText,
                        onValueChange = { remindBeforeText = it.filter { ch -> ch.isDigit() } },
                        label = { Text(tr("Remind -d", "提前天数", "Awal (h)")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(tr("Category", "分类", "Kategori"), style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Categories.expenseCategories.forEach { cat ->
                        FilterChip(
                            selected = categoryId == cat.id,
                            onClick = { categoryId = cat.id },
                            label = { Text("${cat.emoji} ${L10n.categoryName(cat.id, lang)}", fontSize = 12.sp) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(tr("Enable reminder", "启用提醒", "Aktifkan peringatan"))
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(tr("Note", "备注", "Nota")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        actions = {
            SecondaryBtn(tr("Cancel", "取消", "Batal"), onDismiss)
            PrimaryBtn(tr("Save", "保存", "Simpan"), {
                val amt = amountText.replace(",", "").toDoubleOrNull() ?: return@PrimaryBtn
                val cents = (amt * 100.0).roundToLong()
                if (cents <= 0L || name.trim().isEmpty()) return@PrimaryBtn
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
            })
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
    val lang = LocalAppLang.current

    LedgerDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                tr("Monthly Budget", "设置月预算", "Bajet Bulanan"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        content = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(
                        selected = selectedCatId == BudgetLimit.TOTAL_BUDGET_ID,
                        onClick = { selectedCatId = BudgetLimit.TOTAL_BUDGET_ID },
                        label = { Text(tr("💰 Total", "💰 总预算", "💰 Jumlah"), fontSize = 12.sp) }
                    )
                    Categories.expenseCategories.forEach { cat ->
                        FilterChip(
                            selected = selectedCatId == cat.id,
                            onClick = { selectedCatId = cat.id },
                            label = { Text("${cat.emoji} ${L10n.categoryName(cat.id, lang)}", fontSize = 12.sp) }
                        )
                    }
                }

                OutlinedTextField(
                    value = limitText,
                    onValueChange = { limitText = it },
                    label = { Text(tr("Limit (RM)", "上限 (RM)", "Had (RM)")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        actions = {
            if (existing != null) {
                TextButton(onClick = { onDelete(selectedCatId) }) {
                    Text(tr("Remove", "移除", "Buang"), color = semantic.danger)
                }
            }
            SecondaryBtn(tr("Cancel", "取消", "Batal"), onDismiss)
            PrimaryBtn(tr("Save", "保存", "Simpan"), {
                val amt = limitText.replace(",", "").toDoubleOrNull() ?: return@PrimaryBtn
                val cents = (amt * 100.0).roundToLong()
                if (cents > 0L) onSave(selectedCatId, cents)
            })
        }
    )
}

@Composable
fun MarkBillPaidDialog(
    bill: RecurringBill,
    periodKey: String,
    recentExpenses: List<com.moneyding.app.data.Transaction>,
    onDismiss: () -> Unit,
    onMarkPaidOnly: () -> Unit,
    onLinkTransaction: (com.moneyding.app.data.Transaction) -> Unit,
    onCreateNewExpense: () -> Unit
) {
    val lang = LocalAppLang.current
    val fmt = remember { java.text.SimpleDateFormat("MM-dd", Locale.US) }
    val candidates = remember(recentExpenses, bill) {
        recentExpenses.sortedWith(
            compareByDescending<com.moneyding.app.data.Transaction> {
                it.amountCents == bill.amountCents
            }.thenByDescending {
                it.merchant.contains(bill.name, ignoreCase = true) ||
                    bill.name.contains(it.merchant, ignoreCase = true)
            }.thenByDescending { it.timestamp }
        ).take(20)
    }
    var selectedTxId by remember { mutableStateOf<Long?>(null) }

    LedgerDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                tr("Mark Paid · ${bill.name}", "标记已付 · ${bill.name}", "Dibayar · ${bill.name}"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        },
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${formatRM(bill.amountCents)} · $periodKey",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = tr(
                        "Choose how to record this payment:",
                        "选择标记方式（不会自动重复记账）：",
                        "Pilih cara merekod bayaran ini:"
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (candidates.isNotEmpty()) {
                    Text(
                        text = tr("Link existing record (optional)", "可选：勾选关联已有账单", "Paut rekod sedia ada (pilihan)"),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    LazyColumn(
                        modifier = Modifier.height(210.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(candidates, key = { it.id }) { tx ->
                            val picked = selectedTxId == tx.id
                            val matchHint = tx.amountCents == bill.amountCents
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (picked) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                },
                                border = androidx.compose.foundation.BorderStroke(
                                    if (picked) 1.5.dp else 1.dp,
                                    if (picked) MaterialTheme.colorScheme.primary else LedgerTheme.colors.cardBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedTxId = if (picked) null else tx.id }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = tx.merchant,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${fmt.format(java.util.Date(tx.timestamp))} · ${L10n.categoryName(tx.categoryId, lang)}" +
                                                if (matchHint) tr(" · Same RM", " · 同金额", " · Sama RM") else "",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (matchHint) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = formatRM(tx.amountCents),
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                SecondaryBtn(
                    text = tr("Create new expense instead", "额外新建一笔支出账单", "Cipta rekod belanja baru"),
                    onClick = onCreateNewExpense,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        actions = {
            SecondaryBtn(tr("Cancel", "取消", "Batal"), onDismiss)
            if (selectedTxId != null) {
                val chosen = candidates.firstOrNull { it.id == selectedTxId }
                PrimaryBtn(tr("Link & Paid", "关联并已付", "Paut & Bayar"), {
                    if (chosen != null) onLinkTransaction(chosen) else onMarkPaidOnly()
                })
            } else {
                PrimaryBtn(tr("Paid Only", "仅标已付", "Tanda Bayar"), onMarkPaidOnly)
            }
        }
    )
}

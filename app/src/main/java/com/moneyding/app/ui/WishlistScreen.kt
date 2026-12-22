package com.moneyding.app.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moneyding.app.data.ImpulseSavingsSummary
import com.moneyding.app.data.L10n
import com.moneyding.app.data.LocalAppLang
import com.moneyding.app.data.WishlistItem
import com.moneyding.app.data.WishlistPriority
import com.moneyding.app.data.WishlistStatus
import com.moneyding.app.data.formatRM
import com.moneyding.app.data.tr
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToLong

@Composable
fun WishlistScreen(
    items: List<WishlistItem>,
    savings: ImpulseSavingsSummary,
    onSaveItem: (WishlistItem) -> Unit,
    onDeleteItem: (Long) -> Unit,
    onSkipAndSave: (WishlistItem) -> Unit,
    onRestoreToWant: (WishlistItem) -> Unit,
    onConfirmPurchase: (WishlistItem, Long, Long, Boolean) -> Unit
) {
    var filterTab by remember { mutableIntStateOf(0) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<WishlistItem?>(null) }
    var purchasingItem by remember { mutableStateOf<WishlistItem?>(null) }

    val semantic = LedgerTheme.colors
    val targetStatus = when (filterTab) {
        0 -> WishlistStatus.WANT
        1 -> WishlistStatus.SKIPPED_SAVED
        else -> WishlistStatus.BOUGHT
    }

    val visibleItems = remember(items, targetStatus) {
        items.filter { it.status == targetStatus }
            .sortedWith(compareByDescending<WishlistItem> { it.priority.level }.thenByDescending { it.updatedAt })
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
                Icon(Icons.Default.Add, contentDescription = tr("Add", "添加", "Tambah"))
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
            item {
                Text(tr("Wishlist", "清单", "Hajat"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }

            item {
                val gradient = Brush.linearGradient(listOf(semantic.heroStart, semantic.heroEnd))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(gradient)
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tr("Saved Pool", "省钱罐余额", "Tabung Jimat"),
                                color = semantic.heroMuted,
                                style = MaterialTheme.typography.labelLarge
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = tr("Skipped ${savings.skippedCount}", "已忍住 ${savings.skippedCount} 次", "Tahan ${savings.skippedCount}"),
                                    color = semantic.heroContent,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Text(
                            text = formatRM(savings.availableCents),
                            color = semantic.heroContent,
                            fontSize = 34.sp,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum")
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 2.dp),
                            color = Color.White.copy(alpha = 0.16f)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = tr("Saved ${formatRM(savings.totalSavedCents)}", "累计省下 ${formatRM(savings.totalSavedCents)}", "Jimat ${formatRM(savings.totalSavedCents)}"),
                                color = semantic.heroContent,
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = tr("Used ${formatRM(savings.totalUsedCents)}", "已用 ${formatRM(savings.totalUsedCents)}", "Guna ${formatRM(savings.totalUsedCents)}"),
                                color = semantic.heroMuted,
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = filterTab == 0,
                        onClick = { filterTab = 0 },
                        label = { ChipText(tr("Want (${savings.wantCount})", "想买 (${savings.wantCount})", "Mahu (${savings.wantCount})")) }
                    )
                    FilterChip(
                        selected = filterTab == 1,
                        onClick = { filterTab = 1 },
                        label = { ChipText(tr("Saved (${savings.skippedCount})", "已省下 (${savings.skippedCount})", "Jimat (${savings.skippedCount})")) }
                    )
                    FilterChip(
                        selected = filterTab == 2,
                        onClick = { filterTab = 2 },
                        label = { ChipText(tr("Bought (${savings.boughtCount})", "已买 (${savings.boughtCount})", "Dibeli (${savings.boughtCount})")) }
                    )
                }
            }

            if (visibleItems.isEmpty()) {
                item {
                    SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = when (filterTab) {
                                    0 -> tr("Empty wishlist", "暂无想买商品", "Senarai kosong")
                                    1 -> tr("No skipped items", "暂无省下记录", "Tiada rekod jimat")
                                    else -> tr("No bought items", "暂无购买记录", "Tiada rekod beli")
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(visibleItems, key = { it.id }) { item ->
                    WishlistItemCard(
                        item = item,
                        onEdit = { editingItem = item },
                        onSkipAndSave = { onSkipAndSave(item) },
                        onBuyClick = { purchasingItem = item },
                        onRestoreToWant = { onRestoreToWant(item) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(76.dp)) }
        }
    }

    if (showAddDialog) {
        WishlistEditorDialog(
            initial = null,
            onDismiss = { showAddDialog = false },
            onSave = {
                onSaveItem(it)
                showAddDialog = false
            },
            onDelete = null
        )
    }

    editingItem?.let { current ->
        WishlistEditorDialog(
            initial = current,
            onDismiss = { editingItem = null },
            onSave = {
                onSaveItem(it)
                editingItem = null
            },
            onDelete = {
                onDeleteItem(current.id)
                editingItem = null
            }
        )
    }

    purchasingItem?.let { current ->
        ConfirmPurchaseDialog(
            item = current,
            availableSavingsCents = savings.availableCents,
            onDismiss = { purchasingItem = null },
            onConfirm = { actualCents, usedSavingsCents, logExpense ->
                onConfirmPurchase(current, actualCents, usedSavingsCents, logExpense)
                purchasingItem = null
            }
        )
    }
}

@Composable
private fun WishlistItemCard(
    item: WishlistItem,
    onEdit: () -> Unit,
    onSkipAndSave: () -> Unit,
    onBuyClick: () -> Unit,
    onRestoreToWant: () -> Unit
) {
    val lang = LocalAppLang.current
    val semantic = LedgerTheme.colors
    val (prioColor, prioBg) = when (item.priority) {
        WishlistPriority.HIGH -> semantic.danger to semantic.dangerContainer
        WishlistPriority.MEDIUM -> semantic.warning to semantic.warningContainer
        WishlistPriority.LOW -> semantic.positive to semantic.positiveContainer
    }

    SurfaceCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit),
        cornerRadius = 16.dp
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(shape = RoundedCornerShape(6.dp), color = prioBg) {
                        Text(
                            text = L10n.priorityBadge(item.priority, lang),
                            color = prioColor,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatRM(item.refPriceCents),
                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = tr("Ref", "参考价", "Rujukan"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (item.brand.isNotBlank()) {
                Text(
                    text = "${tr("Brand", "牌子", "Jenama")}: ${item.brand}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (item.purpose.isNotBlank()) {
                Text(
                    text = "${tr("Use", "用处", "Guna")}: ${item.purpose}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (item.meaning.isNotBlank()) {
                Text(
                    text = "${tr("Why", "意义", "Sebab")}: ${item.meaning}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (item.status == WishlistStatus.BOUGHT && item.actualPriceCents > 0L) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        val diff = item.refPriceCents - item.actualPriceCents
                        val diffText = when {
                            diff > 0L -> tr(" (-${formatRM(diff)})", "（省 ${formatRM(diff)}）", " (-${formatRM(diff)})")
                            diff < 0L -> tr(" (+${formatRM(-diff)})", "（多 ${formatRM(-diff)}）", " (+${formatRM(-diff)})")
                            else -> ""
                        }
                        Text(
                            text = "${tr("Actual", "实付", "Sebenar")}: ${formatRM(item.actualPriceCents)}$diffText",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold
                        )
                        if (item.savingsUsedCents > 0L) {
                            Text(
                                text = tr(
                                    "Pool used: ${formatRM(item.savingsUsedCents)}",
                                    "省钱罐抵扣：${formatRM(item.savingsUsedCents)}",
                                    "Guna tabung: ${formatRM(item.savingsUsedCents)}"
                                ),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = semantic.positive
                            )
                        }
                    }
                }
            }

            when (item.status) {
                WishlistStatus.WANT -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PrimaryBtn(tr("Skip & Save", "不买了", "Tak Beli"), onSkipAndSave, Modifier.weight(1f))
                        SecondaryBtn(tr("Bought", "已买", "Dibeli"), onBuyClick, Modifier.weight(1f))
                    }
                }

                WishlistStatus.SKIPPED_SAVED -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(shape = RoundedCornerShape(8.dp), color = semantic.positiveContainer) {
                            Text(
                                text = "+${formatRM(item.refPriceCents)}",
                                color = semantic.positive,
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        SecondaryBtn(tr("Restore", "移回", "Kembali"), onRestoreToWant)
                    }
                }

                WishlistStatus.BOUGHT -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        SecondaryBtn(tr("Restore", "移回", "Kembali"), onRestoreToWant)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WishlistEditorDialog(
    initial: WishlistItem?,
    onDismiss: () -> Unit,
    onSave: (WishlistItem) -> Unit,
    onDelete: (() -> Unit)?
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var brand by remember { mutableStateOf(initial?.brand ?: "") }
    var priority by remember { mutableStateOf(initial?.priority ?: WishlistPriority.MEDIUM) }
    var refPriceText by remember {
        mutableStateOf(if (initial != null) String.format(Locale.US, "%.2f", initial.refPriceCents / 100.0) else "")
    }
    var actualPriceText by remember {
        mutableStateOf(
            if (initial != null && initial.actualPriceCents > 0L)
                String.format(Locale.US, "%.2f", initial.actualPriceCents / 100.0)
            else ""
        )
    }
    var purpose by remember { mutableStateOf(initial?.purpose ?: "") }
    var meaning by remember { mutableStateOf(initial?.meaning ?: "") }
    val semantic = LedgerTheme.colors
    val lang = LocalAppLang.current

    LedgerDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initial == null) tr("Add Item", "添加商品", "Tambah Item") else tr("Edit Item", "编辑商品", "Edit Item"),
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
                    label = { Text(tr("Name *", "名称 *", "Nama *")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(tr("Priority", "优先级", "Keutamaan"), style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    WishlistPriority.entries.forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { ChipText(L10n.priorityLabel(p, lang)) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = refPriceText,
                        onValueChange = { refPriceText = it },
                        label = { Text(tr("Ref RM *", "参考价 *", "Ruj RM *")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = actualPriceText,
                        onValueChange = { actualPriceText = it },
                        label = { Text(tr("Actual RM", "实付 RM", "Sebenar RM")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = brand,
                    onValueChange = { brand = it },
                    label = { Text(tr("Brand", "牌子", "Jenama")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = purpose,
                    onValueChange = { purpose = it },
                    label = { Text(tr("Purpose", "用处", "Kegunaan")) },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = meaning,
                    onValueChange = { meaning = it },
                    label = { Text(tr("Meaning / Why", "意义", "Sebab")) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        actions = {
            SecondaryBtn(tr("Cancel", "取消", "Batal"), onDismiss)
            PrimaryBtn(tr("Save", "保存", "Simpan"), {
                val ref = refPriceText.replace(",", "").toDoubleOrNull() ?: return@PrimaryBtn
                val refCents = (ref * 100.0).roundToLong()
                if (name.trim().isEmpty() || refCents <= 0L) return@PrimaryBtn
                val actualCents = actualPriceText.replace(",", "").toDoubleOrNull()
                    ?.let { (it * 100.0).roundToLong().coerceAtLeast(0L) } ?: 0L
                val item = WishlistItem(
                    id = initial?.id ?: 0L,
                    name = name.trim(),
                    brand = brand.trim(),
                    priority = priority,
                    refPriceCents = refCents,
                    actualPriceCents = actualCents,
                    purpose = purpose.trim(),
                    meaning = meaning.trim(),
                    status = initial?.status ?: WishlistStatus.WANT,
                    savingsUsedCents = initial?.savingsUsedCents ?: 0L,
                    createdAt = initial?.createdAt ?: System.currentTimeMillis()
                )
                onSave(item)
            })
        }
    )
}

@Composable
private fun ConfirmPurchaseDialog(
    item: WishlistItem,
    availableSavingsCents: Long,
    onDismiss: () -> Unit,
    onConfirm: (actualPriceCents: Long, savingsUsedCents: Long, recordAsExpense: Boolean) -> Unit
) {
    val defaultPrice = if (item.actualPriceCents > 0L) item.actualPriceCents else item.refPriceCents
    var actualPriceText by remember {
        mutableStateOf(String.format(Locale.US, "%.2f", defaultPrice / 100.0))
    }
    var useSavings by remember { mutableStateOf(availableSavingsCents > 0L) }
    val suggestedUse = min(availableSavingsCents, defaultPrice)
    var useSavingsText by remember {
        mutableStateOf(String.format(Locale.US, "%.2f", suggestedUse / 100.0))
    }
    var recordExpense by remember { mutableStateOf(true) }

    LedgerDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                tr("Purchase: ${item.name}", "购买：${item.name}", "Beli: ${item.name}"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        },
        content = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = tr(
                        "Ref ${formatRM(item.refPriceCents)} · Pool ${formatRM(availableSavingsCents)}",
                        "参考 ${formatRM(item.refPriceCents)} · 可用 ${formatRM(availableSavingsCents)}",
                        "Ruj ${formatRM(item.refPriceCents)} · Tabung ${formatRM(availableSavingsCents)}"
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = actualPriceText,
                    onValueChange = { actualPriceText = it },
                    label = { Text(tr("Actual Price (RM)", "实付价格 (RM)", "Harga Sebenar (RM)")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (availableSavingsCents > 0L) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { useSavings = !useSavings }
                    ) {
                        Checkbox(checked = useSavings, onCheckedChange = { useSavings = it })
                        Text(tr("Apply Saved Pool", "使用省钱罐抵扣", "Guna Tabung Jimat"), style = MaterialTheme.typography.bodySmall)
                    }
                    if (useSavings) {
                        OutlinedTextField(
                            value = useSavingsText,
                            onValueChange = { useSavingsText = it },
                            label = { Text(tr("Use RM (max ${formatRM(availableSavingsCents)})", "抵扣金额 (上限 ${formatRM(availableSavingsCents)})", "Guna RM (maks ${formatRM(availableSavingsCents)})")) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { recordExpense = !recordExpense }
                ) {
                    Checkbox(checked = recordExpense, onCheckedChange = { recordExpense = it })
                    Text(tr("Log as expense", "记入消费账单", "Rekod sebagai belanja"), style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        actions = {
            SecondaryBtn(tr("Cancel", "取消", "Batal"), onDismiss)
            PrimaryBtn(tr("Confirm", "确认", "Sahkan"), {
                val actualAmt = actualPriceText.replace(",", "").toDoubleOrNull() ?: return@PrimaryBtn
                val actualCents = (actualAmt * 100.0).roundToLong()
                if (actualCents <= 0L) return@PrimaryBtn
                val usedCents = if (useSavings && availableSavingsCents > 0L) {
                    val rawUse = useSavingsText.replace(",", "").toDoubleOrNull() ?: 0.0
                    (rawUse * 100.0).roundToLong().coerceIn(0L, min(availableSavingsCents, actualCents))
                } else {
                    0L
                }
                onConfirm(actualCents, usedCents, recordExpense)
            })
        }
    )
}

package com.moneyding.app.ui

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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moneyding.app.data.AppLanguage
import com.moneyding.app.data.AppSettings
import com.moneyding.app.data.L10n
import com.moneyding.app.data.LocalAppLang
import com.moneyding.app.data.MonitoredSources
import com.moneyding.app.data.NotificationLog
import com.moneyding.app.data.tr
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    logs: List<NotificationLog>,
    pendingReviewsCount: Int,
    rulesCount: Int,
    appLanguage: AppLanguage,
    themeMode: ThemeMode,
    themePreset: AppThemePreset,
    onChangeLanguage: (AppLanguage) -> Unit,
    onOpenRulesAndTester: () -> Unit,
    onOpenReviewQueue: () -> Unit,
    onChangeThemeMode: (ThemeMode) -> Unit,
    onChangeThemePreset: (AppThemePreset) -> Unit,
    onOpenListenerSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenAutoStartSettings: () -> Unit,
    onOpenOnboarding: () -> Unit,
    onTriggerWeeklyPreview: () -> Unit,
    onTriggerMonthlyPreview: () -> Unit,
    onImportCsv: () -> Unit,
    onExportCsv: () -> Unit,
    onExportJsonBackup: () -> Unit,
    onImportJsonBackup: () -> Unit,
    onClearLogs: () -> Unit
) {
    var notifyCapture by remember { mutableStateOf(settings.notifyOnAutoCapture) }
    var weeklyEnabled by remember { mutableStateOf(settings.weeklyReportEnabled) }
    var weeklyDow by remember { mutableIntStateOf(settings.weeklyReportDayOfWeek) }
    var monthlyEnabled by remember { mutableStateOf(settings.monthlyReportEnabled) }
    var ownerName by remember { mutableStateOf(settings.ownerFullName) }
    var showLogsDialog by remember { mutableStateOf(false) }

    val lang = LocalAppLang.current
    val semantic = LedgerTheme.colors

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(tr("Settings", "设置", "Tetapan"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }

        // 外观 + 语言
        item {
            SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(tr("Language", "语言", "Bahasa"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AppLanguage.entries.forEach { option ->
                            FilterChip(
                                selected = appLanguage == option,
                                onClick = { onChangeLanguage(option) },
                                label = { ChipText(option.label) }
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Text(tr("Appearance", "外观", "Penampilan"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = themeMode == mode,
                                onClick = { onChangeThemeMode(mode) },
                                label = { ChipText(mode.label(lang)) }
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppThemePreset.entries.chunked(2).forEach { rowPresets ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Max),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowPresets.forEach { preset ->
                                    val selected = themePreset == preset
                                    val borderColor = if (selected) MaterialTheme.colorScheme.primary else semantic.cardBorder
                                    val bgColor = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                    }
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .heightIn(min = 56.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(bgColor)
                                            .border(if (selected) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(12.dp))
                                            .clickable { onChangeThemePreset(preset) }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(preset.swatchLight)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(preset.swatchDark)
                                                .border(0.5.dp, semantic.cardBorder, CircleShape)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = preset.label(lang),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = preset.subtitle(lang),
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 数据与备份
        item {
            SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(tr("Data", "数据", "Data"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryBtn(tr("Import", "导入表格", "Import"), onImportCsv, Modifier.weight(1f))
                        SecondaryBtn(tr("Export CSV", "导出 CSV", "Eksport CSV"), onExportCsv, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryBtn(tr("Backup", "导出备份", "Sandaran"), onExportJsonBackup, Modifier.weight(1f))
                        SecondaryBtn(tr("Restore", "恢复备份", "Pulih"), onImportJsonBackup, Modifier.weight(1f))
                    }
                }
            }
        }

        // 通知来源
        item {
            SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(tr("Sources", "通知监听", "Sumber Notis"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    MonitoredSources.all.forEachIndexed { idx, src ->
                        var checked by remember { mutableStateOf(settings.isSourceEnabled(src)) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(src.name, style = MaterialTheme.typography.bodyMedium)
                            Switch(
                                checked = checked,
                                onCheckedChange = {
                                    checked = it
                                    settings.setSourceEnabled(src, it)
                                }
                            )
                        }
                        if (idx < MonitoredSources.all.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                    Text(
                        text = tr("My Name (Self-transfer)", "本人姓名（同名互转识别）", "Nama Sendiri (Pindahan Kendiri)"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = ownerName,
                        onValueChange = {
                            ownerName = it
                            settings.ownerFullName = it
                        },
                        placeholder = { Text(tr("e.g. TAN AH KOW", "如：TAN AH KOW（多人可用逗号分隔）", "cth. TAN AH KOW")) },
                        supportingText = {
                            Text(
                                tr(
                                    "Transfers matching your name count as Transfers (separate aliases with commas)",
                                    "转账对方匹配本人姓名时自动归类为转账/互转（支持逗号分隔别名）",
                                    "Pindahan ke nama sendiri dikira Pindahan (pisahkan alias dengan koma)"
                                ),
                                fontSize = 11.sp
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // 报告与提醒
        item {
            SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Reports", "报告与提醒", "Laporan"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(tr("Auto-log alert", "入账提醒", "Notis rekod"), style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = notifyCapture, onCheckedChange = {
                            notifyCapture = it
                            settings.notifyOnAutoCapture = it
                        })
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(tr("Weekly (20:00)", "每周报告（20:00）", "Mingguan (20:00)"), style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = weeklyEnabled, onCheckedChange = {
                            weeklyEnabled = it
                            settings.weeklyReportEnabled = it
                        })
                    }

                    if (weeklyEnabled) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            (1..7).forEach { dow ->
                                FilterChip(
                                    selected = weeklyDow == dow,
                                    onClick = {
                                        weeklyDow = dow
                                        settings.weeklyReportDayOfWeek = dow
                                    },
                                    label = { Text(L10n.dayShort(dow, lang), fontSize = 12.sp) }
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(tr("Monthly (1st)", "每月 1 号总结", "Bulanan (hb 1)"), style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = monthlyEnabled, onCheckedChange = {
                            monthlyEnabled = it
                            settings.monthlyReportEnabled = it
                        })
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryBtn(tr("Test Weekly", "预览周报", "Uji Mingguan"), onTriggerWeeklyPreview, Modifier.weight(1f))
                        SecondaryBtn(tr("Test Monthly", "预览月报", "Uji Bulanan"), onTriggerMonthlyPreview, Modifier.weight(1f))
                    }
                }
            }
        }

        // 工具与权限（含直达自启动）
        item {
            SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(tr("Permissions & Tools", "工具与权限", "Kebenaran & Alat"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    val isListenerBound = com.moneyding.app.service.BankNotificationListenerService.isBound
                    val ctx = androidx.compose.ui.platform.LocalContext.current
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isListenerBound) {
                                tr("Listener: Online", "监听状态：在线", "Status: Aktif")
                            } else {
                                tr("Listener: Offline (tap Reconnect)", "监听状态：未连接（点右侧重连）", "Status: Terputus")
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isListenerBound) semantic.positive else semantic.warning,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            com.moneyding.app.util.AutoStartHelper.ensureListenerBound(ctx, forceToggle = true)
                        }) {
                            Text(tr("Reconnect", "重连", "Sambung"), fontSize = 12.sp)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryBtn(tr("Notif Access", "通知权限", "Akses Notis"), onOpenListenerSettings, Modifier.weight(1f))
                        SecondaryBtn(tr("Autostart", "自启动管理", "Auto-mula"), onOpenAutoStartSettings, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryBtn(tr("Battery", "电池设置", "Bateri"), onOpenBatterySettings, Modifier.weight(1f))
                        SecondaryBtn(tr("Logs (${logs.size})", "捕获日志 (${logs.size})", "Log (${logs.size})"), { showLogsDialog = true }, Modifier.weight(1f))
                    }
                    SecondaryBtn(
                        tr("To Review ($pendingReviewsCount)", "待确认队列 ($pendingReviewsCount)", "Perlu Semakan ($pendingReviewsCount)"),
                        onOpenReviewQueue,
                        Modifier.fillMaxWidth()
                    )
                    SecondaryBtn(
                        tr("Rules & Tester ($rulesCount)", "分类规则与测试 ($rulesCount)", "Peraturan & Uji ($rulesCount)"),
                        onOpenRulesAndTester,
                        Modifier.fillMaxWidth()
                    )
                    SecondaryBtn(
                        tr("Setup Guide", "引导设置", "Panduan Mula"),
                        onOpenOnboarding,
                        Modifier.fillMaxWidth()
                    )
                }
            }
        }

        item {
            Text(
                text = tr("MoneyDing v1.2.10 · Offline", "MoneyDing v1.2.10 · 纯本地离线", "MoneyDing v1.2.10 · Luar talian"),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            )
        }
    }

    if (showLogsDialog) {
        val fmt = remember { SimpleDateFormat("MM-dd HH:mm:ss", Locale.US) }
        LedgerDialog(
            onDismissRequest = { showLogsDialog = false },
            title = {
                Text(
                    tr("Capture Logs", "捕获日志", "Log Tangkapan"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            content = {
                if (logs.isEmpty()) {
                    Text(tr("No logs yet", "暂无记录", "Tiada log"))
                } else {
                    LazyColumn(
                        modifier = Modifier.height(360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(logs, key = { it.id }) { log ->
                            Column {
                                Text(
                                    text = "${fmt.format(Date(log.timestamp))} · ${log.status}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (log.status.startsWith("已入账") || log.status.startsWith("Logged") || log.status == "Online") semantic.positive else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${log.title} | ${log.text}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                HorizontalDivider(modifier = Modifier.padding(top = 6.dp))
                            }
                        }
                    }
                }
            },
            actions = {
                if (logs.isNotEmpty()) {
                    TextButton(onClick = onClearLogs) {
                        Text(tr("Clear", "清空", "Padam"), color = semantic.danger)
                    }
                }
                PrimaryBtn(tr("Close", "关闭", "Tutup"), { showLogsDialog = false })
            }
        )
    }
}

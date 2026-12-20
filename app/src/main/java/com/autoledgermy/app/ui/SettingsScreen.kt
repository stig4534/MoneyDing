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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autoledgermy.app.data.AppSettings
import com.autoledgermy.app.data.MonitoredSources
import com.autoledgermy.app.data.NotificationLog
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    logs: List<NotificationLog>,
    rulesCount: Int,
    themeMode: ThemeMode,
    themePreset: AppThemePreset,
    onOpenRulesAndTester: () -> Unit,
    onChangeThemeMode: (ThemeMode) -> Unit,
    onChangeThemePreset: (AppThemePreset) -> Unit,
    onOpenListenerSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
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
    var showLogsDialog by remember { mutableStateOf(false) }

    val semantic = LedgerTheme.colors
    val dayLabels = listOf(1 to "一", 2 to "二", 3 to "三", 4 to "四", 5 to "五", 6 to "六", 7 to "日")

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("设置", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }

        // 外观
        item {
            SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("外观", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = themeMode == mode,
                                onClick = { onChangeThemeMode(mode) },
                                label = { Text(mode.label) }
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppThemePreset.entries.chunked(2).forEach { rowPresets ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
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
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(preset.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(preset.subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 数据与备份（4 个按钮完全等宽等高统一风格）
        item {
            SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("数据", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryBtn("导入表格", onImportCsv, Modifier.weight(1f))
                        SecondaryBtn("导出 CSV", onExportCsv, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryBtn("导出备份", onExportJsonBackup, Modifier.weight(1f))
                        SecondaryBtn("恢复备份", onImportJsonBackup, Modifier.weight(1f))
                    }
                }
            }
        }

        // 通知来源
        item {
            SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("通知监听", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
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
                }
            }
        }

        // 通知推送
        item {
            SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("报告与提醒", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("入账提醒", style = MaterialTheme.typography.bodyMedium)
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
                        Text("每周报告（20:00）", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = weeklyEnabled, onCheckedChange = {
                            weeklyEnabled = it
                            settings.weeklyReportEnabled = it
                        })
                    }

                    if (weeklyEnabled) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            dayLabels.forEach { (dow, label) ->
                                FilterChip(
                                    selected = weeklyDow == dow,
                                    onClick = {
                                        weeklyDow = dow
                                        settings.weeklyReportDayOfWeek = dow
                                    },
                                    label = { Text("周$label", fontSize = 12.sp) }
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
                        Text("每月 1 号总结", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = monthlyEnabled, onCheckedChange = {
                            monthlyEnabled = it
                            settings.monthlyReportEnabled = it
                        })
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryBtn("预览周报", onTriggerWeeklyPreview, Modifier.weight(1f))
                        SecondaryBtn("预览月报", onTriggerMonthlyPreview, Modifier.weight(1f))
                    }
                }
            }
        }

        // 更多工具（2x2 统一等宽等高）
        item {
            SurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("工具与权限", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryBtn("通知权限", onOpenListenerSettings, Modifier.weight(1f))
                        SecondaryBtn("电池设置", onOpenBatterySettings, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryBtn("分类规则 ($rulesCount)", onOpenRulesAndTester, Modifier.weight(1f))
                        SecondaryBtn("捕获日志 (${logs.size})", { showLogsDialog = true }, Modifier.weight(1f))
                    }
                }
            }
        }

        item {
            Text(
                text = "MoneyDing v1.0.0 · 纯本地离线",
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
        AlertDialog(
            onDismissRequest = { showLogsDialog = false },
            title = { Text("捕获日志") },
            text = {
                if (logs.isEmpty()) {
                    Text("暂无记录")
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
                                    color = if (log.status.startsWith("已入账")) semantic.positive else MaterialTheme.colorScheme.onSurfaceVariant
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
            confirmButton = {
                TextButton(onClick = { showLogsDialog = false }) { Text("关闭") }
            },
            dismissButton = {
                if (logs.isNotEmpty()) {
                    TextButton(onClick = onClearLogs) { Text("清空", color = semantic.danger) }
                }
            }
        )
    }
}

package com.moneyding.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.moneyding.app.data.AppLanguage
import com.moneyding.app.data.tr
import com.moneyding.app.util.AutoStartHelper

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    appLanguage: AppLanguage,
    listenerEnabled: Boolean,
    batteryOptimized: Boolean,
    autostartOpened: Boolean,
    onChangeLanguage: (AppLanguage) -> Unit,
    onOpenListenerSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenAutoStartSettings: () -> Unit,
    onFinish: () -> Unit
) {
    val semantic = LedgerTheme.colors
    val context = LocalContext.current
    val showAutoStart = AutoStartHelper.isAggressiveOem()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "MoneyDing",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = tr(
                    "Quick setup · 100% offline",
                    "简单几步，开启纯离线自动记账",
                    "Persediaan pantas · 100% luar talian"
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = tr("1. Language", "1. 选择语言", "1. Bahasa"),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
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
            }
        }

        SetupStepCard(
            stepTitle = tr("2. Notification Access", "2. 通知使用权", "2. Akses Notifikasi"),
            hint = tr(
                "Reads TNG & Maybank payment alerts on-device.\nIf blocked (\"App was denied access\"): tap App Info -> ⋮ -> Allow restricted settings, then retry.",
                "仅本地识别 TNG 与 Maybank 付款通知。\n若提示受限/拒绝访问：先点下方「应用信息」→ 右上角 ⋮ → 允许受限设置，再开启通知权限。",
                "Baca notis TNG & Maybank secara tempatan.\nJika disekat: tekan Info App -> ⋮ -> Benarkan tetapan terhad, kemudian cuba semula."
            ),
            done = listenerEnabled,
            actionLabel = if (listenerEnabled) tr("Done", "已开启", "Selesai") else tr("Open", "去开启", "Buka"),
            onClick = onOpenListenerSettings,
            positiveColor = semantic.positive,
            extraActionLabel = if (listenerEnabled) null else tr("App Info (⋮)", "应用信息 (⋮)", "Info App (⋮)"),
            onExtraClick = { AutoStartHelper.openAppDetailsSettings(context) }
        )

        SetupStepCard(
            stepTitle = tr("3. Battery Unrestricted", "3. 电池无限制", "3. Bateri Tanpa Had"),
            hint = tr(
                "Prevents the system from stopping auto-logging.",
                "防止系统休眠杀后台导致漏记。",
                "Elak sistem menutup auto-rekod di latar belakang."
            ),
            done = !batteryOptimized,
            actionLabel = if (!batteryOptimized) tr("Done", "已开启", "Selesai") else tr("Open", "去设置", "Buka"),
            onClick = onOpenBatterySettings,
            positiveColor = semantic.positive
        )

        if (showAutoStart) {
            SetupStepCard(
                stepTitle = tr("4. Autostart (Recommended)", "4. 自启动（推荐）", "4. Auto-mula (Disyorkan)"),
                hint = tr(
                    "Enable on Xiaomi/HyperOS, OPPO, Vivo, Huawei. Android cannot auto-read this toggle.",
                    "小米/HyperOS 等机型请手动开启（系统限制无法自动读取开关状态）。",
                    "Aktifkan pada Xiaomi/HyperOS, OPPO, Vivo, Huawei. Status tidak dapat dibaca automatik."
                ),
                done = autostartOpened,
                actionLabel = if (autostartOpened) tr("Opened", "已打开", "Dibuka") else tr("Open", "去开启", "Buka"),
                onClick = onOpenAutoStartSettings,
                positiveColor = semantic.positive
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        PrimaryBtn(
            text = tr("Start MoneyDing", "开始使用", "Mula MoneyDing"),
            onClick = onFinish,
            modifier = Modifier.fillMaxWidth()
        )
        TextButton(
            onClick = onFinish,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = tr("Skip for now", "稍后设置", "Langkau dulu"),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun SetupStepCard(
    stepTitle: String,
    hint: String,
    done: Boolean,
    actionLabel: String,
    onClick: () -> Unit,
    positiveColor: androidx.compose.ui.graphics.Color,
    extraActionLabel: String? = null,
    onExtraClick: (() -> Unit)? = null
) {
    SurfaceCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = if (done) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (done) positiveColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stepTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.width(8.dp))
                if (done) {
                    SecondaryBtn(actionLabel, onClick)
                } else {
                    PrimaryBtn(actionLabel, onClick)
                }
            }
            Text(
                text = hint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (extraActionLabel != null && onExtraClick != null) {
                SecondaryBtn(extraActionLabel, onExtraClick, Modifier.fillMaxWidth())
            }
        }
    }
}

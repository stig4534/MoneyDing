package com.moneyding.app.ui

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class ThemeMode(val key: String) {
    SYSTEM("SYSTEM"),
    LIGHT("LIGHT"),
    DARK("DARK");

    fun label(lang: com.moneyding.app.data.AppLanguage): String = when (this) {
        SYSTEM -> com.moneyding.app.data.trLang(lang, "System", "跟随系统", "Sistem")
        LIGHT -> com.moneyding.app.data.trLang(lang, "Light", "浅色", "Cerah")
        DARK -> com.moneyding.app.data.trLang(lang, "Dark", "深色", "Gelap")
    }

    companion object {
        fun fromKey(k: String): ThemeMode = entries.firstOrNull { it.key == k } ?: SYSTEM
    }
}

enum class AppThemePreset(
    val key: String,
    val swatchLight: Color,
    val swatchDark: Color
) {
    EMERALD("EMERALD", Color(0xFF0D6E6E), Color(0xFF2DD4BF)),
    WARM_CREAM("WARM_CREAM", Color(0xFFB45309), Color(0xFFF59E0B)),
    OLED_MINIMAL("OLED_MINIMAL", Color(0xFF18181B), Color(0xFF000000)),
    DYNAMIC("DYNAMIC", Color(0xFF4F46E5), Color(0xFF818CF8));

    fun label(lang: com.moneyding.app.data.AppLanguage): String = when (this) {
        EMERALD -> com.moneyding.app.data.trLang(lang, "Emerald", "翡翠", "Zamrud")
        WARM_CREAM -> com.moneyding.app.data.trLang(lang, "Warm", "暖纸", "Hangat")
        OLED_MINIMAL -> com.moneyding.app.data.trLang(lang, "OLED", "纯黑", "OLED")
        DYNAMIC -> com.moneyding.app.data.trLang(lang, "Dynamic", "动态", "Dinamik")
    }

    fun subtitle(lang: com.moneyding.app.data.AppLanguage): String = when (this) {
        EMERALD -> com.moneyding.app.data.trLang(lang, "Teal", "青绿", "Hijau")
        WARM_CREAM -> com.moneyding.app.data.trLang(lang, "Amber", "焦糖", "Karamel")
        OLED_MINIMAL -> com.moneyding.app.data.trLang(lang, "Black", "OLED", "Hitam")
        DYNAMIC -> com.moneyding.app.data.trLang(lang, "Wallpaper", "壁纸", "Tema")
    }

    companion object {
        fun fromKey(k: String): AppThemePreset = entries.firstOrNull { it.key == k } ?: EMERALD
    }
}

// Semantic Design Tokens (Layer 2) — 明暗双模式完全自适应，彻底消除硬编码色值
@Immutable
data class LedgerSemanticColors(
    val positive: Color,
    val positiveContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val cardBorder: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val heroContent: Color,
    val heroMuted: Color
)

private val LightSemanticBase = LedgerSemanticColors(
    positive = Color(0xFF15803D),
    positiveContainer = Color(0xFFDCFCE7),
    warning = Color(0xFFB45309),
    warningContainer = Color(0xFFFEF3C7),
    danger = Color(0xFFDC2626),
    dangerContainer = Color(0xFFFEE2E2),
    info = Color(0xFF0369A1),
    infoContainer = Color(0xFFE0F2FE),
    cardBorder = Color(0xFFE5EAEB),
    heroStart = Color(0xFF0D6E6E),
    heroEnd = Color(0xFF0F4C5C),
    heroContent = Color.White,
    heroMuted = Color.White.copy(alpha = 0.82f)
)

private val DarkSemanticBase = LedgerSemanticColors(
    positive = Color(0xFF4ADE80),
    positiveContainer = Color(0xFF052E16),
    warning = Color(0xFFFBBF24),
    warningContainer = Color(0xFF332208),
    danger = Color(0xFFF87171),
    dangerContainer = Color(0xFF3B1219),
    info = Color(0xFF38BDF8),
    infoContainer = Color(0xFF0C2A42),
    cardBorder = Color(0xFF232C37),
    heroStart = Color(0xFF115E59),
    heroEnd = Color(0xFF0F2937),
    heroContent = Color(0xFFF8FAFC),
    heroMuted = Color(0xFFCBD5E1)
)

val LocalLedgerColors = staticCompositionLocalOf { LightSemanticBase }

object LedgerTheme {
    val colors: LedgerSemanticColors
        @Composable get() = LocalLedgerColors.current
}

// ---- 3 套精调手绘色板（+ Android 12+ Material You 动态色板） ----
private val EmeraldLight = lightColorScheme(
    primary = Color(0xFF0D6E6E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCCFBF1),
    onPrimaryContainer = Color(0xFF0F4C5C),
    secondary = Color(0xFFD97706),
    onSecondary = Color.White,
    background = Color(0xFFF6F8F8),
    surface = Color.White,
    surfaceVariant = Color(0xFFEDF2F2),
    onSurface = Color(0xFF0F172A),
    onSurfaceVariant = Color(0xFF52606D),
    outlineVariant = Color(0xFFE2E8F0)
)

private val EmeraldDark = darkColorScheme(
    primary = Color(0xFF2DD4BF),
    onPrimary = Color(0xFF042F2E),
    primaryContainer = Color(0xFF115E59),
    onPrimaryContainer = Color(0xFFCCFBF1),
    secondary = Color(0xFFFBBF24),
    onSecondary = Color(0xFF451A03),
    background = Color(0xFF0B1117),
    surface = Color(0xFF131B24),
    surfaceVariant = Color(0xFF1B2532),
    onSurface = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF94A3B8),
    outlineVariant = Color(0xFF232F3E)
)

private val WarmCreamLight = lightColorScheme(
    primary = Color(0xFFB45309),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFEF3C7),
    onPrimaryContainer = Color(0xFF78350F),
    secondary = Color(0xFF15803D),
    onSecondary = Color.White,
    background = Color(0xFFFAF7F2),
    surface = Color(0xFFFFFEFC),
    surfaceVariant = Color(0xFFF3EDE2),
    onSurface = Color(0xFF292524),
    onSurfaceVariant = Color(0xFF6B5E53),
    outlineVariant = Color(0xFFE7DFD3)
)

private val WarmCreamDark = darkColorScheme(
    primary = Color(0xFFF59E0B),
    onPrimary = Color(0xFF2C1600),
    primaryContainer = Color(0xFF5C3309),
    onPrimaryContainer = Color(0xFFFEF3C7),
    secondary = Color(0xFF4ADE80),
    onSecondary = Color(0xFF052E16),
    background = Color(0xFF141210),
    surface = Color(0xFF1E1B18),
    surfaceVariant = Color(0xFF292420),
    onSurface = Color(0xFFF5F0EA),
    onSurfaceVariant = Color(0xFFA89F95),
    outlineVariant = Color(0xFF332D27)
)

private val OledLight = lightColorScheme(
    primary = Color(0xFF18181B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE4E4E7),
    onPrimaryContainer = Color(0xFF18181B),
    secondary = Color(0xFF0D9488),
    onSecondary = Color.White,
    background = Color(0xFFFAFAFA),
    surface = Color.White,
    surfaceVariant = Color(0xFFF4F4F5),
    onSurface = Color(0xFF09090B),
    onSurfaceVariant = Color(0xFF52525B),
    outlineVariant = Color(0xFFE4E4E7)
)

private val OledDark = darkColorScheme(
    primary = Color(0xFFF4F4F5),
    onPrimary = Color(0xFF09090B),
    primaryContainer = Color(0xFF27272A),
    onPrimaryContainer = Color(0xFFF4F4F5),
    secondary = Color(0xFF2DD4BF),
    onSecondary = Color(0xFF042F2E),
    background = Color(0xFF000000),
    surface = Color(0xFF0D0D0F),
    surfaceVariant = Color(0xFF18181B),
    onSurface = Color(0xFFFAFAFA),
    onSurfaceVariant = Color(0xFFA1A1AA),
    outlineVariant = Color(0xFF26262A)
)

@Composable
fun MoneyDingTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    themePreset: AppThemePreset = AppThemePreset.EMERALD,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val context = LocalContext.current
    val colorScheme = when (themePreset) {
        AppThemePreset.EMERALD -> if (isDark) EmeraldDark else EmeraldLight
        AppThemePreset.WARM_CREAM -> if (isDark) WarmCreamDark else WarmCreamLight
        AppThemePreset.OLED_MINIMAL -> if (isDark) OledDark else OledLight
        AppThemePreset.DYNAMIC -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                if (isDark) EmeraldDark else EmeraldLight
            }
        }
    }

    val semantic = when (themePreset) {
        AppThemePreset.EMERALD -> if (isDark) DarkSemanticBase else LightSemanticBase
        AppThemePreset.WARM_CREAM -> if (isDark) {
            DarkSemanticBase.copy(
                cardBorder = Color(0xFF332D27),
                heroStart = Color(0xFF78350F),
                heroEnd = Color(0xFF451A03)
            )
        } else {
            LightSemanticBase.copy(
                cardBorder = Color(0xFFEAE2D6),
                heroStart = Color(0xFFB45309),
                heroEnd = Color(0xFF92400E)
            )
        }
        AppThemePreset.OLED_MINIMAL -> if (isDark) {
            DarkSemanticBase.copy(
                cardBorder = Color(0xFF27272A),
                heroStart = Color(0xFF18181B),
                heroEnd = Color(0xFF09090B)
            )
        } else {
            LightSemanticBase.copy(
                cardBorder = Color(0xFFE4E4E7),
                heroStart = Color(0xFF18181B),
                heroEnd = Color(0xFF27272A)
            )
        }
        AppThemePreset.DYNAMIC -> {
            if (isDark) {
                DarkSemanticBase.copy(
                    cardBorder = colorScheme.outlineVariant,
                    heroStart = colorScheme.primaryContainer,
                    heroEnd = colorScheme.surfaceVariant,
                    heroContent = colorScheme.onPrimaryContainer,
                    heroMuted = colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                )
            } else {
                LightSemanticBase.copy(
                    cardBorder = colorScheme.outlineVariant,
                    heroStart = colorScheme.primary,
                    heroEnd = colorScheme.primary.copy(alpha = 0.85f),
                    heroContent = colorScheme.onPrimary,
                    heroMuted = colorScheme.onPrimary.copy(alpha = 0.82f)
                )
            }
        }
    }

    // 自动适配系统状态栏/导航栏明暗图标
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                @Suppress("DEPRECATION")
                window.statusBarColor = colorScheme.background.toArgb()
                @Suppress("DEPRECATION")
                window.navigationBarColor = colorScheme.surface.toArgb()
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !isDark
                controller.isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    CompositionLocalProvider(LocalLedgerColors provides semantic) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}

// Layer 3 Component Token: 统一极简描边卡片（Dieter Rams 少即是多，明暗/OLED 通吃）
@Composable
fun SurfaceCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    content: @Composable () -> Unit
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, LedgerTheme.colors.cardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        content()
    }
}

@Composable
fun PrimaryBtn(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(40.dp),
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
    ) {
        Text(
            text = text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@Composable
fun ChipText(text: String) {
    Text(
        text = text,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
fun SecondaryBtn(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(40.dp),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, LedgerTheme.colors.cardBorder),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
    ) {
        Text(
            text = text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelLarge
        )
    }
}

/** Unified MoneyDing dialog matching SurfaceCard tokens, hairline border, and IME keyboard avoidance. */
@Composable
fun LedgerDialog(
    onDismissRequest: () -> Unit,
    title: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
    actions: @Composable RowScope.() -> Unit
) {
    val semantic = LedgerTheme.colors
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .imePadding()
                .heightIn(max = 640.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.dp, semantic.cardBorder),
            tonalElevation = 0.dp,
            shadowElevation = 6.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    content = title
                )
                HorizontalDivider(color = semantic.cardBorder)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    content = content
                )
                HorizontalDivider(color = semantic.cardBorder)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions
                )
            }
        }
    }
}

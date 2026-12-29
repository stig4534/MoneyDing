package com.moneyding.app.data

import android.content.Context
import android.content.SharedPreferences

data class MonitoredSource(
    val id: String,
    val name: String,
    val packageNames: List<String>,
    val defaultEnabled: Boolean
)

object MonitoredSources {
    val TNG = MonitoredSource(
        id = "tng",
        name = "TNG eWallet",
        packageNames = listOf("my.com.tngdigital.ewallet"),
        defaultEnabled = true
    )
    val MAYBANK = MonitoredSource(
        id = "maybank",
        name = "Maybank MAE / M2U",
        packageNames = listOf("com.maybank2u.life", "com.maybank2u.m2umobile"),
        defaultEnabled = true
    )
    val CIMB = MonitoredSource(
        id = "cimb",
        name = "CIMB OCTO",
        packageNames = listOf("com.cimbmalaysia.octo", "my.com.cimb.cimbclicks"),
        defaultEnabled = false
    )
    val PBB = MonitoredSource(
        id = "pbb",
        name = "Public Bank",
        packageNames = listOf("com.publicbank.mypb", "com.pbb.pbengage"),
        defaultEnabled = false
    )
    val GXBANK = MonitoredSource(
        id = "gxbank",
        name = "GXBank / Grab",
        packageNames = listOf("my.com.gxbank.app", "com.grabtaxi.passenger"),
        defaultEnabled = false
    )
    val GOOGLE_WALLET = MonitoredSource(
        id = "google_wallet",
        name = "Google Wallet",
        packageNames = listOf("com.google.android.apps.walletnfcrel"),
        defaultEnabled = true
    )

    val all = listOf(TNG, MAYBANK, GOOGLE_WALLET, CIMB, PBB, GXBANK)

    fun sourceNameForPackage(pkg: String): String {
        return when {
            TNG.packageNames.contains(pkg) -> "TNG"
            MAYBANK.packageNames.contains(pkg) -> "Maybank"
            GOOGLE_WALLET.packageNames.contains(pkg) -> "Google Wallet"
            CIMB.packageNames.contains(pkg) -> "CIMB"
            PBB.packageNames.contains(pkg) -> "Public Bank"
            pkg == "my.com.gxbank.app" -> "GXBank"
            pkg == "com.grabtaxi.passenger" -> "Grab"
            else -> "Manual"
        }
    }
}

class AppSettings(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("moneyding_prefs", Context.MODE_PRIVATE)

    fun isSourceEnabled(source: MonitoredSource): Boolean =
        prefs.getBoolean("src_${source.id}", source.defaultEnabled)

    fun setSourceEnabled(source: MonitoredSource, enabled: Boolean) {
        prefs.edit().putBoolean("src_${source.id}", enabled).apply()
    }

    fun enabledPackageNames(): Set<String> =
        MonitoredSources.all
            .filter { isSourceEnabled(it) }
            .flatMap { it.packageNames }
            .toSet()

    var notifyOnAutoCapture: Boolean
        get() = prefs.getBoolean("notify_auto_capture", true)
        set(value) = prefs.edit().putBoolean("notify_auto_capture", value).apply()

    var weeklyReportEnabled: Boolean
        get() = prefs.getBoolean("weekly_report_enabled", true)
        set(value) = prefs.edit().putBoolean("weekly_report_enabled", value).apply()

    // 1 = Monday ... 7 = Sunday (default Sunday)
    var weeklyReportDayOfWeek: Int
        get() = prefs.getInt("weekly_report_dow", 7)
        set(value) = prefs.edit().putInt("weekly_report_dow", value.coerceIn(1, 7)).apply()

    var weeklyReportHour: Int
        get() = prefs.getInt("weekly_report_hour", 20)
        set(value) = prefs.edit().putInt("weekly_report_hour", value.coerceIn(0, 23)).apply()

    var monthlyReportEnabled: Boolean
        get() = prefs.getBoolean("monthly_report_enabled", true)
        set(value) = prefs.edit().putBoolean("monthly_report_enabled", value).apply()

    var lastWeeklyReportKey: String
        get() = prefs.getString("last_weekly_key", "") ?: ""
        set(value) = prefs.edit().putString("last_weekly_key", value).apply()

    var lastMonthlyReportKey: String
        get() = prefs.getString("last_monthly_key", "") ?: ""
        set(value) = prefs.edit().putString("last_monthly_key", value).apply()

    // ---- 外观与每日额度偏好 ----
    var themeMode: String
        get() = prefs.getString("theme_mode", "SYSTEM") ?: "SYSTEM" // SYSTEM / LIGHT / DARK
        set(value) = prefs.edit().putString("theme_mode", value).apply()

    var themePreset: String
        get() = prefs.getString("theme_preset", "EMERALD") ?: "EMERALD" // EMERALD / WARM_CREAM / OLED_MINIMAL / DYNAMIC
        set(value) = prefs.edit().putString("theme_preset", value).apply()

    var reserveBillsInDailyBudget: Boolean
        get() = prefs.getBoolean("reserve_bills_daily_budget", true)
        set(value) = prefs.edit().putBoolean("reserve_bills_daily_budget", value).apply()

    // EN (default) / ZH / MS
    var appLanguage: String
        get() = prefs.getString("app_language", AppLanguage.EN.code) ?: AppLanguage.EN.code
        set(value) = prefs.edit().putString("app_language", value).apply()

    var onboardingDone: Boolean
        get() = prefs.getBoolean("onboarding_done", false)
        set(value) = prefs.edit().putBoolean("onboarding_done", value).apply()

    // Android has no public API to read OEM autostart state, so track whether the user opened the screen
    var autostartOpened: Boolean
        get() = prefs.getBoolean("autostart_opened", false)
        set(value) = prefs.edit().putBoolean("autostart_opened", value).apply()

    // Comma-separated own name / aliases used to detect transfers between the user's own accounts
    var ownerFullName: String
        get() = prefs.getString("owner_full_name", "") ?: ""
        set(value) = prefs.edit().putString("owner_full_name", value.trim()).apply()
}

package com.moneyding.app.util

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import java.util.Locale

object AutoStartHelper {

    fun isAggressiveOem(): Boolean {
        val m = "${Build.MANUFACTURER} ${Build.BRAND}".lowercase(Locale.ROOT)
        return m.contains("xiaomi") || m.contains("poco") || m.contains("redmi") ||
            m.contains("oppo") || m.contains("realme") || m.contains("oneplus") ||
            m.contains("vivo") || m.contains("huawei") || m.contains("honor") ||
            m.contains("asus")
    }

    fun openAutoStartSettings(context: Context): Boolean {
        val intents = listOf(
            // Xiaomi / POCO / Redmi (HyperOS & MIUI)
            Intent().setComponent(
                ComponentName(
                    "com.miui.securitycenter",
                    "com.miui.permcenter.autostart.AutoStartManagementActivity"
                )
            ),
            Intent().setComponent(
                ComponentName(
                    "com.miui.securitycenter",
                    "com.miui.permcenter.permissions.PermissionsEditorActivity"
                )
            ).putExtra("extra_pkgname", context.packageName),
            // Huawei / Honor
            Intent().setComponent(
                ComponentName(
                    "com.huawei.systemmanager",
                    "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"
                )
            ),
            // OPPO / Realme / ColorOS
            Intent().setComponent(
                ComponentName(
                    "com.coloros.safecenter",
                    "com.coloros.safecenter.permission.startup.StartupAppListActivity"
                )
            ),
            Intent().setComponent(
                ComponentName(
                    "com.oplus.safecenter",
                    "com.oplus.safecenter.permission.startup.StartupAppListActivity"
                )
            ),
            // Vivo
            Intent().setComponent(
                ComponentName(
                    "com.vivo.permissionmanager",
                    "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"
                )
            ),
            // Asus
            Intent().setComponent(
                ComponentName(
                    "com.asus.mobilemanager",
                    "com.asus.mobilemanager.autostart.AutoStartActivity"
                )
            )
        )

        for (intent in intents) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val resolved = runCatching {
                intent.resolveActivity(context.packageManager) != null
            }.getOrDefault(false)
            if (resolved) {
                if (runCatching { context.startActivity(intent) }.isSuccess) {
                    return true
                }
            }
        }

        // Fallback to App Info page
        val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(fallback) }
        return false
    }

    fun openAppDetailsSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun isNotificationListenerEnabled(context: Context): Boolean {
        val cn = ComponentName(context, com.moneyding.app.service.BankNotificationListenerService::class.java)
        val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty()
        return flat.contains(cn.flattenToString()) || flat.contains(context.packageName)
    }

    /**
     * Force-rebinds the NotificationListenerService when OEMs (e.g. HyperOS/MIUI) silently leave it
     * in enabled-but-unbound state (hasBound=false), where requestRebind() alone is ignored.
     */
    fun ensureListenerBound(context: Context, forceToggle: Boolean = false) {
        if (!isNotificationListenerEnabled(context)) return
        val cn = ComponentName(context, com.moneyding.app.service.BankNotificationListenerService::class.java)
        val shouldToggle = forceToggle || !com.moneyding.app.service.BankNotificationListenerService.isBound
        runCatching {
            if (shouldToggle) {
                val pm = context.packageManager
                pm.setComponentEnabledSetting(
                    cn,
                    android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    android.content.pm.PackageManager.DONT_KILL_APP
                )
                pm.setComponentEnabledSetting(
                    cn,
                    android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    android.content.pm.PackageManager.DONT_KILL_APP
                )
            }
            android.service.notification.NotificationListenerService.requestRebind(cn)
        }
    }

    fun openNotificationListenerSettings(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun openBatteryUnrestrictedSettings(context: Context) {
        runCatching {
            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            runCatching {
                val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
        }
    }
}

package com.notifybridge.app.util

import android.Manifest
import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.notifybridge.app.service.NotifyListenerService
import java.util.Locale

data class PermissionStatus(
    val notificationListenerEnabled: Boolean,
    val postNotificationsGranted: Boolean,
    val ignoringBatteryOptimizations: Boolean,
    val receiveSmsGranted: Boolean = false,
)

data class RomKeepAliveTip(
    val brandName: String,
    val steps: List<String>,
    val otpUnmaskSteps: List<String> = emptyList(),
)

object PermissionHelper {

    fun getStatus(context: Context): PermissionStatus = PermissionStatus(
        notificationListenerEnabled = isNotificationListenerEnabled(context),
        postNotificationsGranted = isPostNotificationsGranted(context),
        ignoringBatteryOptimizations = isIgnoringBatteryOptimizations(context),
        receiveSmsGranted = isReceiveSmsGranted(context),
    )

    fun isReceiveSmsGranted(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECEIVE_SMS,
        ) == PackageManager.PERMISSION_GRANTED

    fun isNotificationListenerEnabled(context: Context): Boolean {
        val flat = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners",
        ) ?: return false

        val expectedComponent = ComponentName(context, NotifyListenerService::class.java)
        val expectedFull = expectedComponent.flattenToString()
        val expectedShort = expectedComponent.flattenToShortString()

        return flat.split(':').any { rawEntry ->
            val entry = rawEntry.trim()
            if (entry.isEmpty()) return@any false
            entry == expectedFull ||
                entry == expectedShort ||
                ComponentName.unflattenFromString(entry) == expectedComponent
        }
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val powerManager = context.getSystemService(PowerManager::class.java) ?: return false
        return powerManager.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun isPostNotificationsGranted(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun openNotificationListenerSettings(context: Context) {
        startActivitySafe(
            context,
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
            Intent(Settings.ACTION_SETTINGS),
        )
    }

    fun openBatteryOptimizationSettings(context: Context) {
        val requestIntent = Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${context.packageName}"),
        )
        val listIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        val detailsIntent = buildAppDetailsIntent(context)
        startActivitySafe(
            context,
            requestIntent,
            listIntent,
            detailsIntent,
            Intent(Settings.ACTION_SETTINGS),
        )
    }

    fun openAppDetailsSettings(context: Context) {
        startActivitySafe(
            context,
            buildAppDetailsIntent(context),
            Intent(Settings.ACTION_SETTINGS),
        )
    }

    fun openNotificationChannelSettings(context: Context, channelId: String) {
        val channelIntent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            putExtra(Settings.EXTRA_CHANNEL_ID, channelId)
        }
        val appNotifyIntent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
        startActivitySafe(
            context,
            channelIntent,
            appNotifyIntent,
            buildAppDetailsIntent(context),
            Intent(Settings.ACTION_SETTINGS),
        )
    }

    fun detectRomTip(): RomKeepAliveTip {
        val fingerprint = "${Build.MANUFACTURER} ${Build.BRAND}".lowercase(Locale.ROOT)
        return when {
            fingerprint.contains("xiaomi") ||
                fingerprint.contains("redmi") ||
                fingerprint.contains("poco") -> RomKeepAliveTip(
                brandName = "小米 / Redmi (HyperOS / MIUI)",
                steps = listOf(
                    "进入「应用详情 → 自启动」，开启本应用自启动权限。",
                    "进入「应用详情 → 省电策略」，设置为「无限制」。",
                    "在最近任务界面下拉或长按本应用卡片，点击「锁定」避免被一键清理。",
                    "在「安全中心 → 电池与性能」中关闭自动清理本应用。",
                ),
                otpUnmaskSteps = listOf(
                    "开启上方「短信直读防打码」后，务必再进「应用详情 → 权限管理 → 短信」，把「通知类短信 / 验证码短信」也改为允许（否则小米仍会拦截验证码短信）。",
                    "在系统「短信 → 设置」或「安全中心 → 隐私保护」中关闭「验证码安全保护」或将本应用加入白名单。",
                    "锁屏如显示「敏感内容已隐藏」，请在「系统设置 → 通知与控制中心 → 锁屏通知」开启显示通知详情。",
                ),
            )

            fingerprint.contains("huawei") ||
                fingerprint.contains("honor") -> RomKeepAliveTip(
                brandName = "华为 / 荣耀 (HarmonyOS / MagicOS)",
                steps = listOf(
                    "进入「设置 → 应用 → 应用启动管理」，找到本应用并关闭「自动管理」。",
                    "手动开启「允许自启动」「允许关联启动」「允许后台活动」三项。",
                    "进入「电池 → 电池优化」，将本应用设为「不允许」。",
                    "在最近任务界面下滑本应用卡片加锁，防止被清理。",
                ),
                otpUnmaskSteps = listOf(
                    "开启上方「短信直读防打码」并授予短信权限，即可直接读取未打码的原始短信全文。",
                    "在「信息 → 设置 → 高级」或「安全与隐私」中关闭「验证码安全保护」。",
                    "在「设置 → 通知 → 锁屏通知」中选择「显示所有通知内容」。",
                ),
            )

            fingerprint.contains("oppo") ||
                fingerprint.contains("oneplus") ||
                fingerprint.contains("realme") -> RomKeepAliveTip(
                brandName = "OPPO / 一加 / realme (ColorOS)",
                steps = listOf(
                    "进入「应用详情 → 耗电管理」，开启「允许完全后台行为」和「允许自启动」。",
                    "在「电池 → 更多设置 → 优化电池使用」中，将本应用设为「不优化」。",
                    "在最近任务界面点击本应用右上角菜单，选择「锁定」。",
                ),
                otpUnmaskSteps = listOf(
                    "开启上方「短信直读防打码」并授予短信权限，直接读取短信原文绕过通知栏星号。",
                    "在「设置 → 通知与状态栏 → 锁屏通知」关闭「隐藏敏感内容 / 智能防偷窥」。",
                    "Android 15 机型请在「应用详情 → 右上角菜单」开启「允许受限设置」。",
                ),
            )

            fingerprint.contains("vivo") ||
                fingerprint.contains("iqoo") -> RomKeepAliveTip(
                brandName = "vivo / iQOO (OriginOS)",
                steps = listOf(
                    "进入「应用详情 → 电池」，选择「允许后台高耗电」。",
                    "进入「i管家 → 应用管理 → 权限管理 → 自启动」，开启本应用。",
                    "在最近任务界面点击本应用右上角下拉加锁，避免后台被杀。",
                ),
                otpUnmaskSteps = listOf(
                    "开启上方「短信直读防打码」并授予短信权限，直接获取未打码的原始短信。",
                    "在「i管家 / 隐私设置」中关闭「验证码隐私保护」或放行本应用读取通知类短信。",
                    "在「通知与状态栏 → 锁屏显示」中关闭「隐藏敏感内容」。",
                ),
            )

            fingerprint.contains("samsung") -> RomKeepAliveTip(
                brandName = "三星 (One UI)",
                steps = listOf(
                    "进入「应用详情 → 电池」，选择「不受限制」。",
                    "进入「设置 → 常规管理 → 电池 → 后台使用限制」，将本应用加入「永不休眠的应用程序」。",
                    "在最近任务界面点击应用图标，选择「保持打开状态」。",
                ),
                otpUnmaskSteps = listOf(
                    "开启上方「短信直读防打码」并授予短信权限，绕过短信通知敏感脱敏。",
                    "Android 15+ 如遇 App 验证码被隐藏，请在「应用详情 → 右上角三点」开启「允许受限设置」。",
                ),
            )

            else -> RomKeepAliveTip(
                brandName = "原生 Android / 其他品牌",
                steps = listOf(
                    "在上方点击「忽略电池优化」，将本应用设为「不受限制 / 不优化」。",
                    "如系统提供自启动或后台运行管理，请将本应用加入白名单。",
                    "如出现通知监听断连，可回到「概览」点击「重连监听服务」。",
                ),
                otpUnmaskSteps = listOf(
                    "开启上方「短信直读防打码」并授予短信权限，可直接读取未打码的短信原文。",
                    "Android 15+ 若系统将敏感验证码通知替换成星号或提示语，请在「应用详情 → 右上角菜单」开启「允许受限设置」。",
                ),
            )
        }
    }

    private fun buildAppDetailsIntent(context: Context): Intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null),
    )

    private fun startActivitySafe(context: Context, vararg intents: Intent) {
        val addNewTask = context !is Activity
        for (intent in intents) {
            try {
                if (addNewTask) {
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                return
            } catch (_: Exception) {
                // Try the next fallback intent.
            }
        }
    }
}

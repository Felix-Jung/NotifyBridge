package com.notifybridge.app.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Telephony
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.notifybridge.app.NotifyBridgeApp
import com.notifybridge.app.core.model.NotificationEvent
import com.notifybridge.app.core.push.NotificationFilter
import com.notifybridge.app.receiver.SmsInterceptReceiver
import com.notifybridge.app.util.PermissionHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class NotifyListenerService : NotificationListenerService() {

    private val appNameCache = ConcurrentHashMap<String, String>()

    override fun onListenerConnected() {
        super.onListenerConnected()
        _isConnected.value = true
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        _isConnected.value = false
        requestRebindSafe(this)
    }

    override fun onDestroy() {
        _isConnected.value = false
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val item = sbn ?: return
        val notification = item.notification ?: return
        val sourcePackage = item.packageName ?: return

        // Avoid forwarding notifications posted by this app itself (prevents infinite loops).
        if (sourcePackage == packageName) return

        // Skip group summary placeholders to avoid duplicate alerts.
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val isOngoing =
            (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0 ||
                (notification.flags and Notification.FLAG_FOREGROUND_SERVICE) != 0

        val extras = notification.extras
        val title = firstNonBlank(
            extras,
            Notification.EXTRA_TITLE,
            Notification.EXTRA_TITLE_BIG,
            Notification.EXTRA_CONVERSATION_TITLE,
        )
        val body = firstNonBlank(
            extras,
            Notification.EXTRA_BIG_TEXT,
            Notification.EXTRA_TEXT,
            Notification.EXTRA_SUB_TEXT,
            Notification.EXTRA_SUMMARY_TEXT,
        ).ifEmpty {
            extractTextLines(extras)
        }.ifEmpty {
            notification.tickerText?.toString()?.trim().orEmpty()
        }

        if (title.isBlank() && body.isBlank()) return
        if (!NotifyBridgeApp.isInitialized) return

        // 当用户启用「短信直读防打码」且具备短信权限时，跳过短信 App 弹出的星号打码通知或重复通知，
        // 统一由 SmsInterceptReceiver 直接转发原始未打码全文。
        val currentSettings = NotifyBridgeApp.instance.repository.settings.value
        if (currentSettings.smsDirectForwardEnabled &&
            PermissionHelper.isReceiveSmsGranted(this) &&
            isSmsAppPackage(sourcePackage) &&
            (SmsInterceptReceiver.hasRecentDirectSms() || NotificationFilter.isMaskedNotification(title, body))
        ) {
            return
        }

        val event = NotificationEvent(
            id = UUID.randomUUID().toString(),
            packageName = sourcePackage,
            appName = resolveAppName(sourcePackage),
            title = title,
            body = body,
            timestamp = if (item.postTime > 0L) item.postTime else System.currentTimeMillis(),
            channelId = notification.channelId,
            isOngoing = isOngoing,
        )

        NotifyBridgeApp.instance.dispatcher.enqueue(event)
    }

    private fun firstNonBlank(extras: Bundle?, vararg keys: String): String {
        if (extras == null) return ""
        for (key in keys) {
            val value = extras.getCharSequence(key)?.toString()?.trim()
            if (!value.isNullOrEmpty()) {
                return value
            }
        }
        return ""
    }

    private fun extractTextLines(extras: Bundle?): String {
        val lines = extras?.getCharSequenceArray(Notification.EXTRA_TEXT_LINES) ?: return ""
        return lines.mapNotNull { it?.toString()?.trim()?.takeIf(String::isNotEmpty) }
            .joinToString("\n")
    }

    private fun isSmsAppPackage(pkg: String): Boolean {
        if (pkg in SmsInterceptReceiver.KNOWN_SMS_PACKAGES) return true
        val defaultSms = runCatching { Telephony.Sms.getDefaultSmsPackage(this) }.getOrNull()
        return !defaultSms.isNullOrBlank() && pkg == defaultSms
    }

    private fun resolveAppName(targetPackage: String): String {
        appNameCache[targetPackage]?.let { return it }
        val resolved = try {
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getApplicationInfo(
                    targetPackage,
                    PackageManager.ApplicationInfoFlags.of(0L),
                )
            } else {
                @Suppress("DEPRECATION")
                packageManager.getApplicationInfo(targetPackage, 0)
            }
            packageManager.getApplicationLabel(appInfo).toString().trim().ifEmpty { targetPackage }
        } catch (_: PackageManager.NameNotFoundException) {
            targetPackage
        } catch (_: Exception) {
            targetPackage
        }
        appNameCache[targetPackage] = resolved
        return resolved
    }

    companion object {
        private const val TAG = "NotifyListenerService"

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        fun requestRebindSafe(context: Context) {
            val componentName = ComponentName(
                context.applicationContext,
                NotifyListenerService::class.java,
            )
            try {
                NotificationListenerService.requestRebind(componentName)
            } catch (e: Exception) {
                Log.w(TAG, "requestRebind failed: ${e.message}")
            }
        }
    }
}

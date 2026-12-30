package com.notifybridge.app.receiver

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Telephony
import android.util.Log
import androidx.core.content.ContextCompat
import com.notifybridge.app.NotifyBridgeApp
import com.notifybridge.app.core.model.NotificationEvent
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * 短信直读防打码接收器：仅当用户在设置中主动开启「短信直读防打码」并授予短信权限时生效。
 * 直接从系统 SMS PDU 读取原始未打码的短信全文，绕过国产 ROM 通知栏把验证码替换成星号（******）的问题。
 */
class SmsInterceptReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        if (!NotifyBridgeApp.isInitialized) return

        val settings = NotifyBridgeApp.instance.repository.settings.value
        if (!settings.forwardingEnabled || !settings.smsDirectForwardEnabled) return

        val hasSmsPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECEIVE_SMS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasSmsPermission) return

        val messages = runCatching {
            Telephony.Sms.Intents.getMessagesFromIntent(intent)
        }.getOrNull()
        if (messages.isNullOrEmpty()) return

        // 按发件号码合并多段长短信（multipart SMS）
        val grouped = LinkedHashMap<String, StringBuilder>()
        var latestTimestamp = 0L
        for (sms in messages) {
            val sender = sms.displayOriginatingAddress?.trim().orEmpty().ifEmpty { "短信" }
            val bodyPart = sms.displayMessageBody.orEmpty()
            grouped.getOrPut(sender) { StringBuilder() }.append(bodyPart)
            if (sms.timestampMillis > latestTimestamp) {
                latestTimestamp = sms.timestampMillis
            }
        }

        val smsPackage = runCatching { Telephony.Sms.getDefaultSmsPackage(context) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: "com.android.mms"
        val now = System.currentTimeMillis()
        val eventTime = if (latestTimestamp > 0L && kotlin.math.abs(now - latestTimestamp) < 120_000L) {
            latestTimestamp
        } else {
            now
        }

        for ((sender, bodyBuilder) in grouped) {
            val fullBody = bodyBuilder.toString().trim()
            if (fullBody.isEmpty()) continue
            recordRecentDirectSms(now)

            val event = NotificationEvent(
                id = "sms-${UUID.randomUUID()}",
                packageName = smsPackage,
                appName = "短信",
                title = sender,
                body = fullBody,
                timestamp = eventTime,
                isOngoing = false,
            )
            Log.d(TAG, "Forwarding direct SMS from $sender (len=${fullBody.length})")
            NotifyBridgeApp.instance.dispatcher.enqueue(event)
        }
    }

    companion object {
        private const val TAG = "SmsInterceptReceiver"
        private const val RECENT_SUPPRESS_WINDOW_MS = 12_000L
        private val recentDirectTimestamps = ConcurrentHashMap.newKeySet<Long>()

        fun recordRecentDirectSms(timestampMs: Long = System.currentTimeMillis()) {
            recentDirectTimestamps.add(timestampMs)
            recentDirectTimestamps.removeIf { timestampMs - it > RECENT_SUPPRESS_WINDOW_MS }
        }

        /** 判断刚刚是否已通过短信直读收到了短信，用于抑制系统通知栏随后弹出的星号打码重复通知。 */
        fun hasRecentDirectSms(nowMs: Long = System.currentTimeMillis()): Boolean {
            recentDirectTimestamps.removeIf { nowMs - it > RECENT_SUPPRESS_WINDOW_MS }
            return recentDirectTimestamps.isNotEmpty()
        }

        val KNOWN_SMS_PACKAGES: Set<String> = setOf(
            "com.android.mms",
            "com.google.android.apps.messaging",
            "com.samsung.android.messaging",
            "com.huawei.message",
            "com.hihonor.mms",
            "com.coloros.mms",
            "com.oplus.mms",
            "com.oneplus.mms",
            "com.vivo.message",
            "com.meizu.mms",
            "com.sonyericsson.conversations",
        )
    }
}

package com.notifybridge.app.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.notifybridge.app.MainActivity
import com.notifybridge.app.R
import com.notifybridge.app.core.util.OtpExtractor
import com.notifybridge.app.core.util.RelayMessage
import com.notifybridge.app.receiver.CopyOtpReceiver
import java.util.concurrent.atomic.AtomicInteger

object ReceivedNotificationPoster {

    private const val TAG = "ReceivedNotifyPoster"
    const val CHANNEL_ID = "notify_bridge_received"
    private const val CHANNEL_NAME = "跨设备收到的通知"
    private const val CHANNEL_DESC = "显示通过安卓跨网互传解密收到的实时通知"

    private val nextNotificationId = AtomicInteger(3000)

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = CHANNEL_DESC
            enableVibration(true)
            setShowBadge(true)
        }
        manager.createNotificationChannel(channel)
    }

    fun formatTitle(message: RelayMessage): String {
        val deviceLabel = message.device.trim()
        val appLabel = message.app.trim()
        val rawTitle = message.title.trim()
        val baseTitle = when {
            appLabel.isEmpty() -> rawTitle.ifBlank { "跨设备通知" }
            rawTitle.isEmpty() -> appLabel
            rawTitle.contains(appLabel, ignoreCase = true) -> rawTitle
            else -> "$appLabel · $rawTitle"
        }
        val code = message.code?.trim()?.takeIf { it.isNotEmpty() }
        val coreTitle = if (code != null) {
            OtpExtractor.formatBarkTitle(baseTitle, appLabel, code)
        } else {
            baseTitle
        }
        return if (deviceLabel.isNotEmpty()) {
            "[$deviceLabel] $coreTitle"
        } else {
            coreTitle
        }
    }

    fun post(context: Context, message: RelayMessage): Boolean {
        val appContext = context.applicationContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            Log.w(TAG, "POST_NOTIFICATIONS not granted, cannot show received notification")
            return false
        }

        ensureChannel(appContext)
        val manager = appContext.getSystemService(NotificationManager::class.java) ?: return false

        val notificationId = nextNotificationId.incrementAndGet()
        val title = formatTitle(message)
        val body = message.body.trim().ifEmpty { "（无正文内容）" }
        val groupKey = "nb_received_${message.device.trim().ifEmpty { "default" }}"

        val openIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            appContext,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setShowWhen(true)
            .setWhen(if (message.ts > 0L) message.ts else System.currentTimeMillis())
            .setGroup(groupKey)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)

        val code = message.code?.trim()?.takeIf { it.isNotEmpty() }
        if (code != null) {
            val copyIntent = Intent(appContext, CopyOtpReceiver::class.java).apply {
                putExtra(CopyOtpReceiver.EXTRA_OTP_CODE, code)
            }
            val copyPendingIntent = PendingIntent.getBroadcast(
                appContext,
                notificationId * 10 + 1,
                copyIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(
                0,
                "复制验证码 $code",
                copyPendingIntent,
            )
        }

        return try {
            manager.notify(notificationId, builder.build())
            true
        } catch (e: Exception) {
            Log.w(TAG, "notify failed: ${e.message}")
            false
        }
    }
}

package com.notifybridge.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.notifybridge.app.MainActivity
import com.notifybridge.app.NotifyBridgeApp
import com.notifybridge.app.R

class KeepAliveService : Service() {

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val hideNotification = if (intent != null && intent.hasExtra(EXTRA_HIDE_NOTIFICATION)) {
            intent.getBooleanExtra(EXTRA_HIDE_NOTIFICATION, false)
        } else if (NotifyBridgeApp.isInitialized) {
            NotifyBridgeApp.instance.repository.settings.value.hideKeepAliveNotification
        } else {
            false
        }
        ensureNotificationChannel(this, hideNotification)
        val notification = buildNotification(hideNotification)

        val started = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            true
        } catch (e: Exception) {
            Log.w(TAG, "startForeground failed: ${e.message}")
            false
        }

        if (!started) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun buildNotification(hideNotification: Boolean): Notification {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val channelId = activeChannelId(hideNotification)
        val builder = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(NOTIFICATION_TITLE)
            .setContentText(
                if (hideNotification) NOTIFICATION_TEXT_HIDDEN else NOTIFICATION_TEXT,
            )
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setPriority(
                if (hideNotification) NotificationCompat.PRIORITY_MIN else NotificationCompat.PRIORITY_LOW,
            )
            .setVisibility(
                if (hideNotification) NotificationCompat.VISIBILITY_SECRET else NotificationCompat.VISIBILITY_PRIVATE,
            )
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
        if (hideNotification) {
            builder.setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_DEFERRED)
        }
        return builder.build()
    }

    companion object {
        private const val TAG = "KeepAliveService"
        const val CHANNEL_ID = "notify_bridge_keepalive"
        const val CHANNEL_ID_HIDDEN = "notify_bridge_keepalive_hidden"
        const val EXTRA_HIDE_NOTIFICATION = "hide_notification"
        const val NOTIFICATION_ID = 1001

        private const val CHANNEL_NAME = "后台保活服务"
        private const val CHANNEL_DESC = "维持通知监听服务稳定运行，确保通知实时流转"
        private const val CHANNEL_NAME_HIDDEN = "后台保活服务（静默隐藏）"
        private const val CHANNEL_DESC_HIDDEN = "隐藏状态栏图标与锁屏提示；在系统设置中关闭此渠道可彻底隐藏通知栏条目"
        private const val NOTIFICATION_TITLE = "通知流转正在运行"
        private const val NOTIFICATION_TEXT = "实时流转与接收跨设备通知"
        private const val NOTIFICATION_TEXT_HIDDEN = "后台服务运行中"

        fun activeChannelId(hidden: Boolean): String =
            if (hidden) CHANNEL_ID_HIDDEN else CHANNEL_ID

        fun start(context: Context, hideNotification: Boolean = false) {
            val appContext = context.applicationContext
            ensureNotificationChannel(appContext, hideNotification)
            val intent = Intent(appContext, KeepAliveService::class.java).apply {
                putExtra(EXTRA_HIDE_NOTIFICATION, hideNotification)
            }
            try {
                ContextCompat.startForegroundService(appContext, intent)
            } catch (e: Exception) {
                Log.w(TAG, "startForegroundService failed: ${e.message}")
            }
        }

        fun stop(context: Context) {
            val appContext = context.applicationContext
            try {
                appContext.stopService(Intent(appContext, KeepAliveService::class.java))
            } catch (e: Exception) {
                Log.w(TAG, "stopService failed: ${e.message}")
            }
        }

        fun ensureNotificationChannel(context: Context, hideNotification: Boolean = false) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            val channel = if (hideNotification) {
                NotificationChannel(
                    CHANNEL_ID_HIDDEN,
                    CHANNEL_NAME_HIDDEN,
                    NotificationManager.IMPORTANCE_MIN,
                ).apply {
                    description = CHANNEL_DESC_HIDDEN
                    lockscreenVisibility = Notification.VISIBILITY_SECRET
                    setShowBadge(false)
                    enableLights(false)
                    enableVibration(false)
                }
            } else {
                NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = CHANNEL_DESC
                    setShowBadge(false)
                    enableLights(false)
                    enableVibration(false)
                }
            }
            manager.createNotificationChannel(channel)
        }
    }
}

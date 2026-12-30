package com.notifybridge.app

import android.app.Application
import android.os.PowerManager
import com.notifybridge.app.core.push.NotificationFilter
import com.notifybridge.app.core.push.PushChannelRegistry
import com.notifybridge.app.core.push.PushDispatcher
import com.notifybridge.app.core.storage.AppRepository
import com.notifybridge.app.service.KeepAliveService
import com.notifybridge.app.service.ReceivedNotificationPoster
import com.notifybridge.app.service.RelayReceiverManager
import com.notifybridge.app.service.WakeLockDeliveryGuard
import com.notifybridge.app.util.DeviceInfoHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class NotifyBridgeApp : Application() {

    val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var httpClient: OkHttpClient
        private set

    lateinit var repository: AppRepository
        private set

    lateinit var channelRegistry: PushChannelRegistry
        private set

    lateinit var notificationFilter: NotificationFilter
        private set

    lateinit var dispatcher: PushDispatcher
        private set

    lateinit var relayReceiver: RelayReceiverManager
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this

        httpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()

        repository = AppRepository(this)
        channelRegistry = PushChannelRegistry()
        notificationFilter = NotificationFilter()
        dispatcher = PushDispatcher(
            repository = repository,
            registry = channelRegistry,
            filter = notificationFilter,
            httpClient = httpClient,
            scope = appScope,
            deliveryGuard = WakeLockDeliveryGuard(this),
            deviceNameProvider = {
                DeviceInfoHelper.resolveDeviceName(repository.settings.value.deviceName, this)
            },
            isScreenOnProvider = {
                val pm = getSystemService(PowerManager::class.java)
                pm?.isInteractive == true
            },
        )
        dispatcher.start()

        ReceivedNotificationPoster.ensureChannel(this)
        relayReceiver = RelayReceiverManager(
            baseHttpClient = httpClient,
            scope = appScope,
            onMessage = { message ->
                ReceivedNotificationPoster.post(this, message)
            },
        )

        val currentSettings = repository.settings.value
        KeepAliveService.ensureNotificationChannel(this, currentSettings.hideKeepAliveNotification)
        if (currentSettings.keepAliveEnabled || currentSettings.receiveEnabled) {
            KeepAliveService.start(this, currentSettings.hideKeepAliveNotification)
        }
        relayReceiver.sync(currentSettings)
    }

    companion object {
        lateinit var instance: NotifyBridgeApp
            private set

        val isInitialized: Boolean
            get() = ::instance.isInitialized
    }
}

package com.notifybridge.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.notifybridge.app.NotifyBridgeApp
import com.notifybridge.app.service.KeepAliveService
import com.notifybridge.app.service.NotifyListenerService

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }

        if (NotifyBridgeApp.isInitialized) {
            val settings = NotifyBridgeApp.instance.repository.settings.value
            if (settings.keepAliveEnabled || settings.receiveEnabled) {
                KeepAliveService.start(context, settings.hideKeepAliveNotification)
            }
            NotifyBridgeApp.instance.relayReceiver.sync(settings)
        }
        NotifyListenerService.requestRebindSafe(context)
    }
}

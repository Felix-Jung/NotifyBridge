package com.notifybridge.app.service

import android.content.Context
import android.os.PowerManager
import com.notifybridge.app.core.push.DeliveryGuard

/** Holds a partial wake lock while pushes are in flight, so screen-off deliveries are not suspended. */
class WakeLockDeliveryGuard(context: Context) : DeliveryGuard {

    private val wakeLock = context.applicationContext
        .getSystemService(PowerManager::class.java)
        .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "NotifyBridge:delivery")
        .apply { setReferenceCounted(false) }

    private var active = 0

    @Synchronized
    override fun begin() {
        active++
        wakeLock.acquire(MAX_HOLD_MS)
    }

    @Synchronized
    override fun end() {
        active = (active - 1).coerceAtLeast(0)
        if (active == 0 && wakeLock.isHeld) wakeLock.release()
    }

    private companion object {
        const val MAX_HOLD_MS = 90_000L
    }
}

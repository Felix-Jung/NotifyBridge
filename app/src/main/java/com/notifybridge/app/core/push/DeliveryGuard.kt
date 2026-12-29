package com.notifybridge.app.core.push

/** Brackets each in-flight delivery so the platform can keep the device awake until it finishes. */
interface DeliveryGuard {
    fun begin()
    fun end()

    object None : DeliveryGuard {
        override fun begin() = Unit
        override fun end() = Unit
    }
}

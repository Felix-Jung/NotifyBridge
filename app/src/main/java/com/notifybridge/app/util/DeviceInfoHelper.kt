package com.notifybridge.app.util

import android.content.Context
import android.os.Build
import android.provider.Settings

object DeviceInfoHelper {

    fun defaultDeviceName(context: Context): String {
        val globalName = runCatching {
            Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)
        }.getOrNull()?.trim()
        if (!globalName.isNullOrEmpty() && !globalName.equals("unknown", ignoreCase = true)) {
            return globalName
        }

        val manufacturer = Build.MANUFACTURER?.trim().orEmpty()
        val model = Build.MODEL?.trim().orEmpty()
        return when {
            model.isEmpty() && manufacturer.isEmpty() -> "Android 设备"
            model.isEmpty() -> manufacturer.replaceFirstChar { it.uppercase() }
            manufacturer.isEmpty() -> model
            model.startsWith(manufacturer, ignoreCase = true) -> model
            else -> "${manufacturer.replaceFirstChar { it.uppercase() }} $model"
        }
    }

    fun resolveDeviceName(configuredName: String, context: Context): String {
        return configuredName.trim().ifEmpty { defaultDeviceName(context) }
    }
}

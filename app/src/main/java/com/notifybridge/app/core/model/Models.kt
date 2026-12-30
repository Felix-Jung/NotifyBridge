package com.notifybridge.app.core.model

import com.notifybridge.app.core.util.DEFAULT_RELAY_SERVER_URL
import kotlinx.serialization.Serializable

@Serializable
enum class ChannelType(val displayName: String) {
    BARK("Bark"),
    ANDROID_RELAY("安卓互传"),
    WEBHOOK("Webhook"),
}

@Serializable
enum class FilterMode(val displayName: String) {
    ALL("全部应用"),
    ALLOWLIST("仅允许以下应用"),
    BLOCKLIST("排除以下应用"),
}

@Serializable
enum class ThemeMode(val displayName: String) {
    SYSTEM("跟随系统"),
    LIGHT("浅色瓷白"),
    DARK("深色曜石"),
}

@Serializable
enum class BarkGroupMode(val displayName: String) {
    DEVICE("按设备分组"),
    APP("按应用分组"),
    NONE("不分组"),
}

@Serializable
data class NotificationEvent(
    val id: String,
    val packageName: String,
    val appName: String,
    val title: String,
    val body: String,
    val timestamp: Long = System.currentTimeMillis(),
    val channelId: String? = null,
    val isOngoing: Boolean = false,
    val otpCode: String? = null,
    val deviceName: String = "",
)

@Serializable
data class BarkConfig(
    val serverUrl: String = "https://api.day.app",
    val deviceKey: String = "",
    val sound: String = "",
    val groupByApp: Boolean = true,
    val groupMode: BarkGroupMode? = null,
    val showAppNameInTitle: Boolean = true,
    val showDeviceNameInTitle: Boolean = true,
    val iconUrl: String = "",
    val level: String = "active",
    val isArchive: Boolean = true,
    val otpAutoExtract: Boolean = true,
    val otpAutoCopy: Boolean = true,
    val otpElevateTimeSensitive: Boolean = true,
    val encryptionEnabled: Boolean = false,
    val encryptionAlgorithm: String = "AES-128-CBC",
    val encryptionKey: String = "",
    val encryptionIv: String = "",
) {
    fun effectiveGroupMode(): BarkGroupMode =
        groupMode ?: if (groupByApp) BarkGroupMode.DEVICE else BarkGroupMode.NONE
}

@Serializable
data class AndroidRelayConfig(
    val serverUrl: String = DEFAULT_RELAY_SERVER_URL,
    val topic: String = "",
    val secretKey: String = "",
    val showDeviceNameInTitle: Boolean = true,
    val showAppNameInTitle: Boolean = true,
    val otpAutoExtract: Boolean = true,
)

@Serializable
data class WebhookConfig(
    val url: String = "",
    val method: String = "POST",
    val headersJson: String = """{"Content-Type":"application/json; charset=utf-8"}""",
    val bodyTemplate: String = """{"device":"{{device}}","app":"{{app}}","package":"{{package}}","title":"{{title}}","body":"{{body}}","timestamp":{{timestamp}},"timestampIso":"{{timestampIso}}","eventId":"{{eventId}}"}""",
)

@Serializable
data class ChannelConfig(
    val id: String,
    val name: String,
    val type: ChannelType,
    val enabled: Boolean = true,
    val packageFilterMode: FilterMode = FilterMode.ALL,
    val filteredPackages: Set<String> = emptySet(),
    val bark: BarkConfig? = null,
    val relay: AndroidRelayConfig? = null,
    val webhook: WebhookConfig? = null,
)

@Serializable
data class AppSettings(
    val forwardingEnabled: Boolean = true,
    val onlyWhenScreenOff: Boolean = false,
    val ignoreOngoing: Boolean = true,
    val smsDirectForwardEnabled: Boolean = false,
    val dedupeWindowSeconds: Int = 3,
    val globalFilterMode: FilterMode = FilterMode.BLOCKLIST,
    val globalFilteredPackages: Set<String> = setOf("com.android.systemui", "com.notifybridge.app"),
    val keywordBlacklist: List<String> = emptyList(),
    val maxRetryCount: Int = 3,
    val maxEventAgeSeconds: Int = 180,
    val keepAliveEnabled: Boolean = true,
    val hideKeepAliveNotification: Boolean = false,
    val maxLogEntries: Int = 200,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val deviceName: String = "",
    val receiveEnabled: Boolean = false,
    val receiveServerUrl: String = DEFAULT_RELAY_SERVER_URL,
    val receiveTopic: String = "",
    val receiveSecretKey: String = "",
    val autoCheckUpdate: Boolean = true,
    val lastUpdateCheckMillis: Long = 0L,
    val ignoredUpdateTag: String = "",
)

@Serializable
data class DeliveryLog(
    val id: String,
    val eventId: String,
    val channelId: String,
    val channelName: String,
    val channelType: ChannelType,
    val appName: String,
    val title: String,
    val bodyPreview: String,
    val timestamp: Long,
    val success: Boolean,
    val statusCode: Int? = null,
    val errorMessage: String? = null,
    val latencyMs: Long = 0L,
    val attempt: Int = 1,
)

@Serializable
data class ExportConfig(
    val version: Int = 1,
    val settings: AppSettings = AppSettings(),
    val channels: List<ChannelConfig> = emptyList(),
)

data class PushResult(
    val success: Boolean,
    val statusCode: Int? = null,
    val errorMessage: String? = null,
    val latencyMs: Long = 0L,
    val retryable: Boolean = false,
)

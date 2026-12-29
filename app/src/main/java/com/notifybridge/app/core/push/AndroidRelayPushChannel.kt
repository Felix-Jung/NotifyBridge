package com.notifybridge.app.core.push

import com.notifybridge.app.core.model.AndroidRelayConfig
import com.notifybridge.app.core.model.ChannelConfig
import com.notifybridge.app.core.model.ChannelType
import com.notifybridge.app.core.model.NotificationEvent
import com.notifybridge.app.core.model.PushResult
import com.notifybridge.app.core.util.OtpExtractor
import com.notifybridge.app.core.util.RelayCrypto
import com.notifybridge.app.core.util.RelayMessage
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.UUID

/**
 * 安卓跨网互传发送通道：将通知打包并用 AES-256-GCM 端到端加密后，POST 到兼容 ntfy 的云中继主题。
 * 接收端安卓机通过同一配对码建立 WebSocket 监听、本地解密并弹出系统原生通知。
 */
class AndroidRelayPushChannel(
    val config: ChannelConfig,
    private val httpClient: OkHttpClient,
) : PushChannel {

    override val id: String get() = config.id
    override val name: String get() = config.name
    override val type: ChannelType get() = ChannelType.ANDROID_RELAY

    override fun matchesPackage(packageName: String): Boolean =
        config.packageFilterMode.matches(packageName, config.filteredPackages)

    override suspend fun test(deviceName: String): PushResult {
        val testEvent = NotificationEvent(
            id = "test-${UUID.randomUUID()}",
            packageName = "com.notifybridge.app",
            appName = "通知流转",
            title = "安卓互传测试",
            body = "如果另一台安卓机收到了这条通知，说明「${config.name}」端到端加密互传已连通。",
            deviceName = deviceName,
        )
        return send(testEvent)
    }

    override suspend fun send(event: NotificationEvent): PushResult {
        val relay = config.relay
            ?: return PushResult(success = false, errorMessage = "安卓互传配置为空", retryable = false)

        val endpointUrl = buildPublishUrl(relay).getOrElse { error ->
            return PushResult(
                success = false,
                errorMessage = error.message ?: "中继地址或主题无效",
                retryable = false,
            )
        }

        val extractedCode = if (relay.otpAutoExtract) {
            event.otpCode?.takeIf { it.isNotBlank() } ?: OtpExtractor.extract(event.title, event.body)
        } else {
            null
        }

        val relayMessage = RelayMessage(
            id = event.id,
            device = if (relay.showDeviceNameInTitle) event.deviceName.trim() else "",
            app = if (relay.showAppNameInTitle) event.appName.trim() else "",
            pkg = event.packageName,
            title = event.title.trim(),
            body = event.body,
            code = extractedCode,
            ts = event.timestamp,
        )

        val envelopeJson = RelayCrypto.encryptMessage(relayMessage, relay.secretKey).getOrElse { error ->
            return PushResult(
                success = false,
                errorMessage = "加密失败：${error.message ?: "密钥无效"}",
                retryable = false,
            )
        }

        val request = Request.Builder()
            .url(endpointUrl)
            .post(envelopeJson.toRequestBody(TEXT_PLAIN_MEDIA_TYPE))
            .header("Accept", "application/json")
            .build()

        val startNanos = System.nanoTime()
        return try {
            val snapshot = httpClient.executeSnapshot(request)
            val latencyMs = (System.nanoTime() - startNanos) / 1_000_000L
            if (snapshot.code in 200..299) {
                PushResult(
                    success = true,
                    statusCode = snapshot.code,
                    latencyMs = latencyMs,
                    retryable = false,
                )
            } else {
                val errorMsg = snapshot.body.trim().take(200).ifBlank { null }
                    ?: snapshot.message.ifBlank { "HTTP ${snapshot.code}" }
                PushResult(
                    success = false,
                    statusCode = snapshot.code,
                    errorMessage = errorMsg,
                    latencyMs = latencyMs,
                    retryable = isRetryableHttpStatus(snapshot.code),
                )
            }
        } catch (e: IOException) {
            val latencyMs = (System.nanoTime() - startNanos) / 1_000_000L
            PushResult(
                success = false,
                errorMessage = e.message ?: "网络连接失败",
                latencyMs = latencyMs,
                retryable = true,
            )
        } catch (e: Exception) {
            val latencyMs = (System.nanoTime() - startNanos) / 1_000_000L
            PushResult(
                success = false,
                errorMessage = e.message ?: "安卓互传发送异常",
                latencyMs = latencyMs,
                retryable = false,
            )
        }
    }

    companion object {
        private val TEXT_PLAIN_MEDIA_TYPE = "text/plain; charset=utf-8".toMediaType()

        fun buildPublishUrl(relay: AndroidRelayConfig): Result<String> = runCatching {
            val baseUrl = RelayCrypto.normalizeServerUrl(relay.serverUrl)
                ?: error("中继服务器地址无效：${relay.serverUrl}")
            val topic = relay.topic.trim()
            require(RelayCrypto.isValidTopic(topic)) { "频道 Topic 无效（需 6–64 位字母、数字、- 或 _）" }
            "$baseUrl/$topic"
        }
    }
}

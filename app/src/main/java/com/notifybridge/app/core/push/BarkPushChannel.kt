package com.notifybridge.app.core.push

import com.notifybridge.app.core.model.BarkConfig
import com.notifybridge.app.core.model.BarkGroupMode
import com.notifybridge.app.core.model.ChannelConfig
import com.notifybridge.app.core.model.ChannelType
import com.notifybridge.app.core.model.NotificationEvent
import com.notifybridge.app.core.model.PushResult
import com.notifybridge.app.core.util.BarkCrypto
import com.notifybridge.app.core.util.OtpExtractor
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.UUID

class BarkPushChannel(
    val config: ChannelConfig,
    private val httpClient: OkHttpClient,
) : PushChannel {

    override val id: String get() = config.id
    override val name: String get() = config.name
    override val type: ChannelType get() = ChannelType.BARK

    override fun matchesPackage(packageName: String): Boolean =
        config.packageFilterMode.matches(packageName, config.filteredPackages)

    override suspend fun test(deviceName: String): PushResult {
        val testEvent = NotificationEvent(
            id = "test-${UUID.randomUUID()}",
            packageName = "com.notifybridge.app",
            appName = "通知流转",
            title = "Bark 通道测试",
            body = "如果您在 iPhone 上收到这条消息，说明「${config.name}」配置成功。",
            deviceName = deviceName,
        )
        return send(testEvent)
    }

    override suspend fun send(event: NotificationEvent): PushResult {
        val bark = config.bark
            ?: return PushResult(success = false, errorMessage = "Bark 配置为空", retryable = false)

        val deviceKey = bark.deviceKey.trim()
        if (deviceKey.isEmpty()) {
            return PushResult(success = false, errorMessage = "Bark Device Key 不能为空", retryable = false)
        }

        val normalizedBaseUrl = normalizeServerUrl(bark.serverUrl)
            ?: return PushResult(
                success = false,
                errorMessage = "Bark 服务器地址无效：${bark.serverUrl}",
                retryable = false,
            )

        val endpointUrl = "$normalizedBaseUrl/push"
        val requestJson = buildRequestBodyJson(bark, deviceKey, event).getOrElse { error ->
            return PushResult(
                success = false,
                errorMessage = error.message ?: "构建 Bark 请求失败",
                retryable = false,
            )
        }

        val request = Request.Builder()
            .url(endpointUrl)
            .post(requestJson.toRequestBody(JSON_MEDIA_TYPE))
            .header("Accept", "application/json")
            .build()

        val startNanos = System.nanoTime()
        return try {
            val snapshot = httpClient.executeSnapshot(request)
            val latencyMs = (System.nanoTime() - startNanos) / 1_000_000L
            parseBarkResponse(snapshot, latencyMs)
        } catch (e: IOException) {
            val latencyMs = (System.nanoTime() - startNanos) / 1_000_000L
            PushResult(
                success = false,
                errorMessage = e.message ?: "网络请求失败",
                latencyMs = latencyMs,
                retryable = true,
            )
        } catch (e: Exception) {
            val latencyMs = (System.nanoTime() - startNanos) / 1_000_000L
            PushResult(
                success = false,
                errorMessage = e.message ?: "Bark 推送异常",
                latencyMs = latencyMs,
                retryable = false,
            )
        }
    }

    private fun buildRequestBodyJson(
        bark: BarkConfig,
        deviceKey: String,
        event: NotificationEvent,
    ): Result<String> = runCatching {
        val extractedCode = if (bark.otpAutoExtract) {
            event.otpCode?.takeIf { it.isNotBlank() } ?: OtpExtractor.extract(event.title, event.body)
        } else {
            null
        }
        val deviceLabel = event.deviceName.trim()
        val appLabel = event.appName.trim()
        val rawTitle = event.title.trim()
        val baseTitle = when {
            !bark.showAppNameInTitle || appLabel.isEmpty() -> rawTitle.ifBlank { appLabel }
            rawTitle.isEmpty() -> appLabel
            rawTitle.contains(appLabel, ignoreCase = true) -> rawTitle
            else -> "$appLabel · $rawTitle"
        }
        val coreTitle = if (extractedCode != null) {
            OtpExtractor.formatBarkTitle(baseTitle, appLabel, extractedCode)
        } else {
            baseTitle
        }
        val effectiveTitle = if (bark.showDeviceNameInTitle && deviceLabel.isNotEmpty()) {
            if (coreTitle.isBlank()) "[$deviceLabel]" else "[$deviceLabel] $coreTitle"
        } else {
            coreTitle
        }
        val effectiveBody = if (extractedCode != null) {
            OtpExtractor.formatBarkBody(event.body, extractedCode)
        } else {
            event.body
        }
        val rawLevel = bark.level.trim()
        val effectiveLevel = if (
            extractedCode != null &&
            bark.otpElevateTimeSensitive &&
            (rawLevel.isBlank() || rawLevel == "active" || rawLevel == "passive")
        ) {
            "timeSensitive"
        } else {
            rawLevel
        }
        val groupValue = when (bark.effectiveGroupMode()) {
            BarkGroupMode.DEVICE -> deviceLabel.ifBlank { appLabel }
            BarkGroupMode.APP -> appLabel
            BarkGroupMode.NONE -> ""
        }

        val payloadJson = buildJsonObject {
            put("title", effectiveTitle)
            put("body", effectiveBody)
            if (groupValue.isNotBlank()) {
                put("group", groupValue)
            }
            if (bark.sound.isNotBlank()) {
                put("sound", bark.sound.trim())
            }
            if (bark.iconUrl.isNotBlank()) {
                put("icon", bark.iconUrl.trim())
            }
            if (effectiveLevel.isNotBlank()) {
                put("level", effectiveLevel)
            }
            if (extractedCode != null) {
                put("copy", extractedCode)
                if (bark.otpAutoCopy) {
                    put("autoCopy", "1")
                }
            }
            // Must be a string: bark-server only lowercases string params, and the iOS app reads strings.
            put("isArchive", if (bark.isArchive) "1" else "0")
        }

        if (bark.encryptionEnabled) {
            val encrypted = BarkCrypto.encrypt(
                plaintext = payloadJson.toString(),
                algorithm = bark.encryptionAlgorithm,
                key = bark.encryptionKey,
                iv = BarkCrypto.randomIv(bark.encryptionAlgorithm),
            ).getOrThrow()

            buildJsonObject {
                put("device_key", deviceKey)
                put("ciphertext", encrypted.ciphertextBase64)
                put("iv", encrypted.ivValue)
            }.toString()
        } else {
            buildJsonObject {
                put("device_key", deviceKey)
                for ((k, v) in payloadJson) {
                    put(k, v)
                }
            }.toString()
        }
    }

    private fun parseBarkResponse(snapshot: HttpResponseSnapshot, latencyMs: Long): PushResult {
        val bodyText = snapshot.body.trim()
        val jsonObj = if (bodyText.startsWith("{")) {
            runCatching { jsonParser.parseToJsonElement(bodyText) as? JsonObject }.getOrNull()
        } else {
            null
        }
        val barkCode = (jsonObj?.get("code") as? JsonPrimitive)?.intOrNull
        val barkMessage = (jsonObj?.get("message") as? JsonPrimitive)?.contentOrNull

        if (snapshot.code in 200..299) {
            if (barkCode == null || barkCode == 200) {
                return PushResult(
                    success = true,
                    statusCode = snapshot.code,
                    latencyMs = latencyMs,
                    retryable = false,
                )
            }
            return PushResult(
                success = false,
                statusCode = barkCode,
                errorMessage = barkMessage?.ifBlank { null } ?: "Bark 返回错误码 $barkCode",
                latencyMs = latencyMs,
                retryable = isRetryableHttpStatus(barkCode),
            )
        }

        val errorMsg = barkMessage?.ifBlank { null }
            ?: bodyText.take(200).ifBlank { null }
            ?: snapshot.message.ifBlank { "HTTP ${snapshot.code}" }

        return PushResult(
            success = false,
            statusCode = snapshot.code,
            errorMessage = errorMsg,
            latencyMs = latencyMs,
            retryable = isRetryableHttpStatus(snapshot.code),
        )
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private val jsonParser = Json { ignoreUnknownKeys = true }

        fun normalizeServerUrl(rawUrl: String): String? {
            val trimmed = rawUrl.trim().trimEnd('/')
            if (trimmed.isEmpty()) return null
            val httpUrl = trimmed.toHttpUrlOrNull() ?: return null
            if (httpUrl.scheme != "http" && httpUrl.scheme != "https") return null
            return trimmed
        }
    }
}

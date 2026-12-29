package com.notifybridge.app.core.push

import com.notifybridge.app.core.model.ChannelConfig
import com.notifybridge.app.core.model.ChannelType
import com.notifybridge.app.core.model.NotificationEvent
import com.notifybridge.app.core.model.PushResult
import com.notifybridge.app.core.util.TemplateRenderer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.UUID

class WebhookPushChannel(
    val config: ChannelConfig,
    private val httpClient: OkHttpClient,
) : PushChannel {

    override val id: String get() = config.id
    override val name: String get() = config.name
    override val type: ChannelType get() = ChannelType.WEBHOOK

    override fun matchesPackage(packageName: String): Boolean =
        config.packageFilterMode.matches(packageName, config.filteredPackages)

    override suspend fun test(deviceName: String): PushResult {
        val testEvent = NotificationEvent(
            id = "test-${UUID.randomUUID()}",
            packageName = "com.notifybridge.app",
            appName = "通知流转",
            title = "Webhook 通道测试",
            body = "如果您收到这条消息，说明「${config.name}」Webhook 配置成功。",
            deviceName = deviceName,
        )
        return send(testEvent)
    }

    override suspend fun send(event: NotificationEvent): PushResult {
        val webhook = config.webhook
            ?: return PushResult(success = false, errorMessage = "Webhook 配置为空", retryable = false)

        val url = webhook.url.trim()
        val parsedUrl = url.toHttpUrlOrNull()
        if (parsedUrl == null || (parsedUrl.scheme != "http" && parsedUrl.scheme != "https")) {
            return PushResult(
                success = false,
                errorMessage = "Webhook URL 无效：$url",
                retryable = false,
            )
        }

        val method = webhook.method.trim().uppercase().ifEmpty { "POST" }
        if (method != "POST" && method != "PUT") {
            return PushResult(
                success = false,
                errorMessage = "不支持的请求方法：$method（仅支持 POST / PUT）",
                retryable = false,
            )
        }

        val headers = TemplateRenderer.parseHeadersJson(webhook.headersJson).getOrElse { error ->
            return PushResult(
                success = false,
                errorMessage = "Headers JSON 解析失败：${error.message}",
                retryable = false,
            )
        }

        val contentTypeHeader = headers.entries.firstOrNull { it.key.equals("Content-Type", ignoreCase = true) }?.value
        val mediaType = contentTypeHeader?.toMediaTypeOrNull() ?: DEFAULT_JSON_MEDIA_TYPE

        val variables = TemplateRenderer.buildVariables(event)
        val renderedBody = TemplateRenderer.renderJsonTemplate(webhook.bodyTemplate, variables)
        val requestBody = renderedBody.toRequestBody(mediaType)

        val requestBuilder = Request.Builder()
            .url(parsedUrl)
            .method(method, requestBody)

        headers.forEach { (key, value) ->
            requestBuilder.header(key, value)
        }
        if (contentTypeHeader == null) {
            requestBuilder.header("Content-Type", DEFAULT_CONTENT_TYPE)
        }

        val startNanos = System.nanoTime()
        return try {
            val snapshot = httpClient.executeSnapshot(requestBuilder.build())
            val latencyMs = (System.nanoTime() - startNanos) / 1_000_000L
            val businessError = if (snapshot.code in 200..299) {
                webhookBusinessError(parsedUrl.host, snapshot.body)
            } else {
                null
            }
            if (businessError != null) {
                PushResult(
                    success = false,
                    statusCode = snapshot.code,
                    errorMessage = businessError,
                    latencyMs = latencyMs,
                    retryable = false,
                )
            } else if (snapshot.code in 200..299) {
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
                errorMessage = e.message ?: "网络请求失败",
                latencyMs = latencyMs,
                retryable = true,
            )
        } catch (e: Exception) {
            val latencyMs = (System.nanoTime() - startNanos) / 1_000_000L
            PushResult(
                success = false,
                errorMessage = e.message ?: "Webhook 推送异常",
                latencyMs = latencyMs,
                retryable = false,
            )
        }
    }

    companion object {
        private const val DEFAULT_CONTENT_TYPE = "application/json; charset=utf-8"
        private val DEFAULT_JSON_MEDIA_TYPE = DEFAULT_CONTENT_TYPE.toMediaType()
    }
}

/** Feishu, DingTalk and WeCom bots answer HTTP 200 even when rejecting a message; the real result is in the body. */
internal fun webhookBusinessError(host: String, body: String): String? {
    fun isHost(domain: String) = host == domain || host.endsWith(".$domain")
    val (codeKey, messageKey) = when {
        isHost("feishu.cn") || isHost("larksuite.com") -> "code" to "msg"
        isHost("dingtalk.com") || isHost("qyapi.weixin.qq.com") -> "errcode" to "errmsg"
        else -> return null
    }
    val json = runCatching { Json.parseToJsonElement(body) as? JsonObject }.getOrNull() ?: return null
    val code = (json[codeKey] as? JsonPrimitive)?.intOrNull ?: return null
    if (code == 0) return null
    val message = (json[messageKey] as? JsonPrimitive)?.contentOrNull.orEmpty()
    return "机器人拒绝了消息（$code）：$message".take(300)
}

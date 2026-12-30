package com.notifybridge.app.core.push

import android.util.Log
import com.notifybridge.app.core.model.AppSettings
import com.notifybridge.app.core.model.ChannelConfig
import com.notifybridge.app.core.model.DeliveryLog
import com.notifybridge.app.core.model.NotificationEvent
import com.notifybridge.app.core.model.PushResult
import com.notifybridge.app.core.storage.AppRepository
import com.notifybridge.app.core.util.OtpExtractor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

class PushDispatcher(
    private val repository: AppRepository,
    private val registry: PushChannelRegistry,
    private val filter: NotificationFilter,
    private val httpClient: OkHttpClient,
    private val scope: CoroutineScope,
    private val nowProvider: () -> Long = System::currentTimeMillis,
    private val baseRetryDelayMs: Long = 1500L,
    private val deliveryGuard: DeliveryGuard = DeliveryGuard.None,
    private val deviceNameProvider: () -> String = { "" },
    private val isScreenOnProvider: () -> Boolean = { false },
) {
    private val started = AtomicBoolean(false)
    private val eventChannel = Channel<NotificationEvent>(
        capacity = 256,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    fun start() {
        if (!started.compareAndSet(false, true)) return
        scope.launch {
            for (event in eventChannel) {
                val settings = repository.settings.value
                val decision = filter.shouldForward(event, settings, isScreenOn = isScreenOnProvider())
                if (decision is FilterDecision.Drop) {
                    continue
                }
                val matchingChannels = resolveMatchingChannels(event.packageName)
                if (matchingChannels.isEmpty()) {
                    continue
                }
                deliveryGuard.begin()
                launch {
                    try {
                        dispatchToChannels(event, matchingChannels, settings, settings.maxRetryCount)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        // A failing child would cancel this loop and silently stop all forwarding.
                        Log.e(TAG, "dispatch failed", e)
                    } finally {
                        deliveryGuard.end()
                    }
                }
            }
        }
    }

    fun enqueue(event: NotificationEvent): Boolean = eventChannel.trySend(event).isSuccess

    /** Manual test send: goes to every enabled channel regardless of its app filter. */
    suspend fun sendImmediate(event: NotificationEvent): List<DeliveryLog> {
        val settings = repository.settings.value
        val matchingChannels = resolveMatchingChannels(packageName = null)
        if (matchingChannels.isEmpty()) return emptyList()
        return dispatchToChannels(event, matchingChannels, settings, maxRetries = 0)
    }

    suspend fun testChannel(config: ChannelConfig): PushResult {
        val channel = runCatching { registry.create(config, httpClient) }.getOrElse { error ->
            return PushResult(
                success = false,
                errorMessage = error.message ?: "无法创建推送通道",
                retryable = false,
            )
        }
        return channel.test(deviceName = deviceNameProvider().trim())
    }

    private fun resolveMatchingChannels(packageName: String?): List<PushChannel> {
        return repository.channels.value
            .asSequence()
            .filter { it.enabled }
            .mapNotNull { config ->
                runCatching { registry.create(config, httpClient) }.getOrNull()
            }
            .filter { packageName == null || it.matchesPackage(packageName) }
            .toList()
    }

    private suspend fun dispatchToChannels(
        event: NotificationEvent,
        channels: List<PushChannel>,
        settings: AppSettings,
        maxRetries: Int,
    ): List<DeliveryLog> = coroutineScope {
        val resolvedDeviceName = event.deviceName.trim().ifEmpty { deviceNameProvider().trim() }
        val resolvedOtp = event.otpCode ?: OtpExtractor.extract(event.title, event.body)
        val enrichedEvent = event.copy(
            otpCode = resolvedOtp,
            deviceName = resolvedDeviceName,
        )
        channels.map { channel ->
            async {
                deliverWithRetry(channel, enrichedEvent, settings, maxRetries.coerceAtLeast(0))
            }
        }.awaitAll()
    }

    private suspend fun deliverWithRetry(
        channel: PushChannel,
        event: NotificationEvent,
        settings: AppSettings,
        maxRetries: Int,
    ): DeliveryLog {
        val maxAttempts = maxRetries + 1
        var attempt = 1
        var lastResult = PushResult(success = false, errorMessage = "未执行发送")

        while (attempt <= maxAttempts) {
            lastResult = try {
                channel.send(event)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                PushResult(success = false, errorMessage = "通道配置或发送异常：${e.message ?: e.javaClass.simpleName}")
            }
            if (lastResult.success || !lastResult.retryable || attempt >= maxAttempts) {
                break
            }

            if (isEventExpired(event, settings)) {
                lastResult = lastResult.copy(
                    errorMessage = "${lastResult.errorMessage ?: "发送失败"}（通知已过期，放弃重试）",
                    retryable = false,
                )
                break
            }

            val backoffMs = baseRetryDelayMs * (1L shl (attempt - 1).coerceAtMost(10))
            delay(backoffMs)

            if (isEventExpired(event, settings)) {
                lastResult = lastResult.copy(
                    errorMessage = "${lastResult.errorMessage ?: "发送失败"}（重试前通知已过期）",
                    retryable = false,
                )
                break
            }

            attempt++
        }

        val log = DeliveryLog(
            id = UUID.randomUUID().toString(),
            eventId = event.id,
            channelId = channel.id,
            channelName = channel.name,
            channelType = channel.type,
            appName = event.appName,
            title = event.title,
            bodyPreview = event.body.replace('\n', ' ').trim().take(120),
            timestamp = nowProvider(),
            success = lastResult.success,
            statusCode = lastResult.statusCode,
            errorMessage = lastResult.errorMessage,
            latencyMs = lastResult.latencyMs,
            attempt = attempt,
        )
        repository.appendLog(log)
        return log
    }

    private fun isEventExpired(event: NotificationEvent, settings: AppSettings): Boolean {
        if (settings.maxEventAgeSeconds <= 0) return false
        return nowProvider() - event.timestamp > settings.maxEventAgeSeconds * 1000L
    }

    private companion object {
        const val TAG = "PushDispatcher"
    }
}

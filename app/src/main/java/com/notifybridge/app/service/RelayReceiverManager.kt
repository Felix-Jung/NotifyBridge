package com.notifybridge.app.service

import android.util.Log
import com.notifybridge.app.core.model.AppSettings
import com.notifybridge.app.core.util.RelayCrypto
import com.notifybridge.app.core.util.RelayMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

enum class ReceiveStatus(val displayName: String) {
    STOPPED("未开启"),
    CONNECTING("连接中"),
    CONNECTED("接收在线"),
    RECONNECTING("重连中"),
}

data class ReceiveSnapshot(
    val status: ReceiveStatus = ReceiveStatus.STOPPED,
    val detail: String = "关闭状态，不占用后台网络连接",
    val receivedCount: Int = 0,
    val lastReceivedTitle: String? = null,
)

/**
 * 接收端云中继管理器：维护兼容 ntfy 协议的 WebSocket 长连接，
 * 收到密文帧后本地 AES-256-GCM 解密、去重并交给回调弹出系统原生通知。
 */
class RelayReceiverManager(
    baseHttpClient: OkHttpClient,
    private val scope: CoroutineScope,
    private val onMessage: (RelayMessage) -> Unit,
) {
    private val wsClient: OkHttpClient = baseHttpClient.newBuilder()
        .pingInterval(25, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    private val lock = Any()
    private val generation = AtomicLong(0L)
    private val seenMessageIds = LinkedHashSet<String>()

    private var activeSocket: WebSocket? = null
    private var reconnectJob: Job? = null
    private var currentConfig: TargetConfig? = null
    private var lastEventId: String? = null
    private var retryAttempt: Int = 0

    private val _snapshot = MutableStateFlow(ReceiveSnapshot())
    val snapshot: StateFlow<ReceiveSnapshot> = _snapshot.asStateFlow()

    private data class TargetConfig(
        val serverUrl: String,
        val topic: String,
        val secretKey: String,
    )

    fun sync(settings: AppSettings) {
        if (!settings.receiveEnabled) {
            stop("关闭状态，不占用后台网络连接")
            return
        }

        val normalizedUrl = RelayCrypto.normalizeServerUrl(settings.receiveServerUrl)
        val cleanTopic = settings.receiveTopic.trim()
        val keyError = RelayCrypto.validateKey(settings.receiveSecretKey)

        if (normalizedUrl == null || !RelayCrypto.isValidTopic(cleanTopic) || keyError != null) {
            stop(keyError ?: "接收配对参数不完整，请先生成配对码")
            return
        }

        val nextConfig = TargetConfig(normalizedUrl, cleanTopic, settings.receiveSecretKey)
        synchronized(lock) {
            val status = _snapshot.value.status
            if (currentConfig == nextConfig && (status == ReceiveStatus.CONNECTED || status == ReceiveStatus.CONNECTING)) {
                return
            }
            if (currentConfig?.topic != nextConfig.topic || currentConfig?.serverUrl != nextConfig.serverUrl) {
                lastEventId = null
            }
            currentConfig = nextConfig
            retryAttempt = 0
            connectLocked(nextConfig, since = lastEventId)
        }
    }

    fun reconnectNow(settings: AppSettings) {
        synchronized(lock) {
            activeSocket?.cancel()
            activeSocket = null
            reconnectJob?.cancel()
            reconnectJob = null
            retryAttempt = 0
        }
        sync(settings)
    }

    fun stop(reason: String = "已停止接收") {
        synchronized(lock) {
            generation.incrementAndGet()
            reconnectJob?.cancel()
            reconnectJob = null
            activeSocket?.close(1000, "stopped")
            activeSocket = null
            currentConfig = null
            retryAttempt = 0
            _snapshot.value = _snapshot.value.copy(
                status = ReceiveStatus.STOPPED,
                detail = reason,
            )
        }
    }

    private fun connectLocked(target: TargetConfig, since: String?) {
        reconnectJob?.cancel()
        reconnectJob = null
        activeSocket?.cancel()
        activeSocket = null

        val wsUrl = RelayCrypto.buildWebSocketUrl(target.serverUrl, target.topic, since)
        if (wsUrl == null) {
            _snapshot.value = _snapshot.value.copy(
                status = ReceiveStatus.STOPPED,
                detail = "中继 WebSocket 地址无效",
            )
            return
        }

        val myGen = generation.incrementAndGet()
        _snapshot.value = _snapshot.value.copy(
            status = if (retryAttempt == 0) ReceiveStatus.CONNECTING else ReceiveStatus.RECONNECTING,
            detail = if (retryAttempt == 0) "正在连接中继服务器…" else "正在第 ${retryAttempt} 次重连…",
        )

        val request = Request.Builder().url(wsUrl).build()
        activeSocket = wsClient.newWebSocket(
            request,
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    synchronized(lock) {
                        if (generation.get() != myGen) return
                        retryAttempt = 0
                        _snapshot.value = _snapshot.value.copy(
                            status = ReceiveStatus.CONNECTED,
                            detail = "已连接至 ${target.serverUrl}，实时等待通知",
                        )
                    }
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    if (generation.get() != myGen) return
                    handleRawFrame(text, target.secretKey)
                }

                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                    webSocket.close(1000, null)
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    scheduleReconnect(myGen, target, reason.ifBlank { "连接已断开（$code）" })
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    val detail = t.message?.take(80) ?: response?.message ?: "网络连接中断"
                    Log.w(TAG, "WebSocket failure: $detail")
                    scheduleReconnect(myGen, target, detail)
                }
            },
        )
    }

    private fun scheduleReconnect(expectedGen: Long, target: TargetConfig, reason: String) {
        synchronized(lock) {
            if (generation.get() != expectedGen || currentConfig != target) return
            activeSocket = null
            retryAttempt++
            val delaySec = (1L shl (retryAttempt - 1).coerceAtMost(4)) * 2L
            val cappedSec = delaySec.coerceAtMost(30L)
            _snapshot.value = _snapshot.value.copy(
                status = ReceiveStatus.RECONNECTING,
                detail = "$reason，${cappedSec} 秒后自动重连",
            )
            reconnectJob?.cancel()
            reconnectJob = scope.launch {
                delay(cappedSec * 1000L)
                synchronized(lock) {
                    if (generation.get() != expectedGen || currentConfig != target) return@launch
                    connectLocked(target, since = lastEventId ?: "30s")
                }
            }
        }
    }

    internal fun handleRawFrame(rawText: String, secretKey: String) {
        val jsonObj = runCatching { jsonParser.parseToJsonElement(rawText) as? JsonObject }.getOrNull() ?: return
        val eventType = (jsonObj["event"] as? JsonPrimitive)?.contentOrNull ?: return
        if (eventType != "message") return

        val frameId = (jsonObj["id"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
        if (frameId != null) {
            synchronized(lock) {
                lastEventId = frameId
            }
        }

        val payloadText = (jsonObj["message"] as? JsonPrimitive)?.contentOrNull ?: return
        val decoded = RelayCrypto.decryptMessage(payloadText, secretKey).getOrNull() ?: return

        val isDuplicate = synchronized(lock) {
            if (seenMessageIds.contains(decoded.id)) {
                true
            } else {
                seenMessageIds.add(decoded.id)
                if (seenMessageIds.size > MAX_SEEN_IDS) {
                    val iterator = seenMessageIds.iterator()
                    if (iterator.hasNext()) {
                        iterator.next()
                        iterator.remove()
                    }
                }
                false
            }
        }
        if (isDuplicate) return

        val displayTitle = ReceivedNotificationPoster.formatTitle(decoded)
        _snapshot.value = _snapshot.value.copy(
            receivedCount = _snapshot.value.receivedCount + 1,
            lastReceivedTitle = displayTitle,
        )
        runCatching { onMessage(decoded) }
            .onFailure { Log.w(TAG, "onMessage callback error: ${it.message}") }
    }

    companion object {
        private const val TAG = "RelayReceiverManager"
        private const val MAX_SEEN_IDS = 256
        private val jsonParser = Json { ignoreUnknownKeys = true }
    }
}

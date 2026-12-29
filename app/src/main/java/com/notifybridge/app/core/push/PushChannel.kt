package com.notifybridge.app.core.push

import com.notifybridge.app.core.model.ChannelType
import com.notifybridge.app.core.model.FilterMode
import com.notifybridge.app.core.model.NotificationEvent
import com.notifybridge.app.core.model.PushResult
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

interface PushChannel {
    val id: String
    val name: String
    val type: ChannelType

    suspend fun send(event: NotificationEvent): PushResult

    suspend fun test(deviceName: String = ""): PushResult

    fun matchesPackage(packageName: String): Boolean
}

fun FilterMode.matches(packageName: String, packages: Set<String>): Boolean = when (this) {
    FilterMode.ALL -> true
    FilterMode.ALLOWLIST -> packageName in packages
    FilterMode.BLOCKLIST -> packageName !in packages
}

internal data class HttpResponseSnapshot(
    val code: Int,
    val message: String,
    val body: String,
)

internal suspend fun OkHttpClient.executeSnapshot(request: Request): HttpResponseSnapshot =
    suspendCancellableCoroutine { continuation ->
        val call = newCall(request)
        continuation.invokeOnCancellation {
            try {
                call.cancel()
            } catch (_: Throwable) {
            }
        }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isCancelled) return
                continuation.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                try {
                    val snapshot = response.use { res ->
                        HttpResponseSnapshot(
                            code = res.code,
                            message = res.message,
                            body = res.body?.string().orEmpty(),
                        )
                    }
                    if (!continuation.isCancelled) {
                        continuation.resume(snapshot)
                    }
                } catch (e: IOException) {
                    if (!continuation.isCancelled) {
                        continuation.resumeWithException(e)
                    }
                } catch (t: Throwable) {
                    if (!continuation.isCancelled) {
                        continuation.resumeWithException(t)
                    }
                }
            }
        })
    }

internal fun isRetryableHttpStatus(statusCode: Int): Boolean =
    statusCode == 429 || statusCode in 500..599

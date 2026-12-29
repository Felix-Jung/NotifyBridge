package com.notifybridge.app.core

import com.notifybridge.app.core.model.ChannelConfig
import com.notifybridge.app.core.model.ChannelType
import com.notifybridge.app.core.model.NotificationEvent
import com.notifybridge.app.core.model.WebhookConfig
import com.notifybridge.app.core.push.WebhookPushChannel
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

class WebhookPushChannelTest {

    private lateinit var server: MockWebServer
    private lateinit var httpClient: OkHttpClient

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        httpClient = OkHttpClient.Builder().build()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun send_postWithCustomHeadersAndEscapedBody_succeeds() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(201).setBody("created"))
        val config = ChannelConfig(
            id = "wh-1",
            name = "我的 Webhook",
            type = ChannelType.WEBHOOK,
            webhook = WebhookConfig(
                url = server.url("/hook").toString(),
                method = "POST",
                headersJson = """{"X-Token":"secret-123"}""",
            ),
        )
        val event = NotificationEvent(
            id = "evt-99",
            packageName = "com.tencent.mm",
            appName = "微信",
            title = "包含\"引号\"",
            body = "第一行\n第二行",
            timestamp = 1735349107000L,
        )

        val result = WebhookPushChannel(config, httpClient).send(event)
        assertTrue(result.success)
        assertEquals(201, result.statusCode)
        assertFalse(result.retryable)

        val recorded = server.takeRequest(5, TimeUnit.SECONDS)!!
        assertEquals("POST", recorded.method)
        assertEquals("/hook", recorded.path)
        assertEquals("secret-123", recorded.getHeader("X-Token"))
        assertTrue(recorded.getHeader("Content-Type")?.contains("application/json") == true)

        val json = Json.parseToJsonElement(recorded.body.readUtf8()).jsonObject
        assertEquals("微信", json["app"]?.jsonPrimitive?.content)
        assertEquals("包含\"引号\"", json["title"]?.jsonPrimitive?.content)
        assertEquals("第一行\n第二行", json["body"]?.jsonPrimitive?.content)
        assertEquals(1735349107000L, json["timestamp"]?.jsonPrimitive?.long)
    }

    @Test
    fun send_putMethod_andRetryClassification() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(204))
        val putConfig = ChannelConfig(
            id = "wh-2",
            name = "PUT Hook",
            type = ChannelType.WEBHOOK,
            webhook = WebhookConfig(
                url = server.url("/update").toString(),
                method = "PUT",
                headersJson = """{"Content-Type":"application/json"}""",
                bodyTemplate = """{"title":"{{title}}"}""",
            ),
        )
        val channel = WebhookPushChannel(putConfig, httpClient)
        val event = NotificationEvent(id = "e1", packageName = "a", appName = "A", title = "T", body = "B")

        assertTrue(channel.send(event).success)
        assertEquals("PUT", server.takeRequest(5, TimeUnit.SECONDS)!!.method)

        server.enqueue(MockResponse().setResponseCode(502).setBody("bad gateway"))
        val res502 = channel.send(event)
        assertFalse(res502.success)
        assertTrue(res502.retryable)

        server.enqueue(MockResponse().setResponseCode(404).setBody("not found"))
        val res404 = channel.send(event)
        assertFalse(res404.success)
        assertFalse(res404.retryable)
    }

    @Test
    fun send_invalidMethodOrHeaders_failsWithoutNetworkCall() = runBlocking {
        val badMethod = ChannelConfig(
            id = "wh-bad-method",
            name = "Bad Method",
            type = ChannelType.WEBHOOK,
            webhook = WebhookConfig(url = server.url("/hook").toString(), method = "DELETE"),
        )
        val methodRes = WebhookPushChannel(badMethod, httpClient).send(
            NotificationEvent(id = "e1", packageName = "a", appName = "A", title = "T", body = "B"),
        )
        assertFalse(methodRes.success)
        assertFalse(methodRes.retryable)

        val badHeaders = badMethod.copy(
            webhook = WebhookConfig(url = server.url("/hook").toString(), method = "POST", headersJson = "{broken"),
        )
        val headerRes = WebhookPushChannel(badHeaders, httpClient).send(
            NotificationEvent(id = "e2", packageName = "a", appName = "A", title = "T", body = "B"),
        )
        assertFalse(headerRes.success)
        assertFalse(headerRes.retryable)
        assertEquals(0, server.requestCount)
    }
}

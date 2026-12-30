package com.notifybridge.app.core

import com.notifybridge.app.core.model.AndroidRelayConfig
import com.notifybridge.app.core.model.ChannelConfig
import com.notifybridge.app.core.model.ChannelType
import com.notifybridge.app.core.model.NotificationEvent
import com.notifybridge.app.core.push.AndroidRelayPushChannel
import com.notifybridge.app.core.util.RelayCrypto
import com.notifybridge.app.core.util.RelayMessage
import com.notifybridge.app.core.util.TemplateRenderer
import com.notifybridge.app.core.util.WebhookPresets
import com.notifybridge.app.service.ReceivedNotificationPoster
import com.notifybridge.app.service.RelayReceiverManager
import com.notifybridge.app.util.QrCodeHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

class AndroidRelayTest {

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
    fun pairingCode_roundTripAndValidation() {
        val generated = RelayCrypto.generatePairingConfig("https://ntfy.example.com/sub/")
        assertEquals("https://ntfy.example.com/sub", generated.serverUrl)
        assertTrue(RelayCrypto.isValidTopic(generated.topic))
        assertEquals(null, RelayCrypto.validateKey(generated.secretKey))

        val code = RelayCrypto.encodePairingCode(
            generated.serverUrl,
            generated.topic,
            generated.secretKey,
            deviceName = "主力小米14",
        ).getOrThrow()
        assertTrue(code.startsWith(RelayCrypto.PAIRING_PREFIX))

        val decoded = RelayCrypto.decodePairingCode(code).getOrThrow()
        assertEquals(generated.copy(deviceName = "主力小米14"), decoded)

        // End-to-end QR matrix encode -> pixel render -> ZXing QR decode round-trip
        val matrix = QrCodeHelper.encodeQrMatrix(code, sizePx = 420)!!
        val pixels = IntArray(matrix.width * matrix.height) { idx ->
            val x = idx % matrix.width
            val y = idx / matrix.width
            if (matrix[x, y]) 0xFF0F172A.toInt() else 0xFFFFFFFF.toInt()
        }
        val scannedText = QrCodeHelper.decodeQrFromPixels(pixels, matrix.width, matrix.height)
        assertEquals(code, scannedText)
        assertEquals("主力小米14", RelayCrypto.decodePairingCode(scannedText!!).getOrThrow().deviceName)

        assertEquals(
            "wss://ntfy.example.com/sub/${generated.topic}/ws?since=abc123",
            RelayCrypto.buildWebSocketUrl(generated.serverUrl, generated.topic, "abc123"),
        )
        assertEquals(
            "ws://127.0.0.1:8080/${generated.topic}/ws",
            RelayCrypto.buildWebSocketUrl("http://127.0.0.1:8080/", generated.topic, null),
        )

        assertTrue(RelayCrypto.decodePairingCode("INVALID:abc").isFailure)
        assertTrue(RelayCrypto.encodePairingCode("ftp://bad", generated.topic, generated.secretKey).isFailure)
        assertTrue(RelayCrypto.encodePairingCode("https://ntfy.sh", "bad", generated.secretKey).isFailure)
        assertTrue(RelayCrypto.encodePairingCode("https://ntfy.sh", generated.topic, "short").isFailure)
    }

    @Test
    fun relayCrypto_encryptsWithFreshIvAndRejectsWrongKey() {
        val key = RelayCrypto.generateSecretKey()
        val wrongKey = RelayCrypto.generateSecretKey()
        val msg = RelayMessage(
            id = "m-1",
            device = "备用机-移动",
            app = "短信",
            pkg = "com.android.mms",
            title = "银行提醒",
            body = "您的验证码是 482910",
            code = "482910",
            ts = 1735400000000L,
        )

        val env1 = RelayCrypto.encryptMessage(msg, key).getOrThrow()
        val env2 = RelayCrypto.encryptMessage(msg, key).getOrThrow()
        assertNotEquals("fresh IV should produce different ciphertexts", env1, env2)
        assertFalse(env1.contains("482910"))
        assertFalse(env1.contains("备用机"))

        val decrypted = RelayCrypto.decryptMessage(env1, key).getOrThrow()
        assertEquals(msg, decrypted)
        assertTrue(RelayCrypto.decryptMessage(env1, wrongKey).isFailure)
    }

    @Test
    fun androidRelayChannel_postsEncryptedEnvelopeAndReceiverDecryptsAndDeduplicates() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"id":"ntfy-evt-1"}"""))
        val pairing = RelayCrypto.generatePairingConfig(server.url("/relay/").toString())

        val config = ChannelConfig(
            id = "relay-1",
            name = "主力安卓机",
            type = ChannelType.ANDROID_RELAY,
            relay = AndroidRelayConfig(
                serverUrl = pairing.serverUrl,
                topic = pairing.topic,
                secretKey = pairing.secretKey,
            ),
        )
        val event = NotificationEvent(
            id = "evt-otp-99",
            packageName = "com.android.mms",
            appName = "短信",
            title = "阿里云",
            body = "验证码 918273，5分钟内有效",
            deviceName = "备用机-移动",
        )

        val result = AndroidRelayPushChannel(config, httpClient).send(event)
        assertTrue(result.success)
        assertEquals(200, result.statusCode)

        val recorded = server.takeRequest(5, TimeUnit.SECONDS)!!
        assertEquals("POST", recorded.method)
        assertEquals("/relay/${pairing.topic}", recorded.path)
        val rawEnvelope = recorded.body.readUtf8()
        assertFalse(rawEnvelope.contains("918273"))

        // Feed the exact encrypted body into RelayReceiverManager as an ntfy WebSocket frame
        val received = mutableListOf<RelayMessage>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val manager = RelayReceiverManager(httpClient, scope) { received.add(it) }

            val keepaliveFrame = """{"id":"k1","time":1735400000,"event":"keepalive","topic":"${pairing.topic}"}"""
            manager.handleRawFrame(keepaliveFrame, pairing.secretKey)
            assertEquals(0, received.size)

            val ntfyFrame = buildJsonObject {
                put("id", "ntfy-frame-1")
                put("time", 1735400001L)
                put("event", "message")
                put("topic", pairing.topic)
                put("message", rawEnvelope)
            }.toString()

            manager.handleRawFrame(ntfyFrame, pairing.secretKey)
            // Duplicate frame on reconnect must be deduplicated
            manager.handleRawFrame(ntfyFrame, pairing.secretKey)
            // Wrong key must be ignored without throwing
            manager.handleRawFrame(ntfyFrame, RelayCrypto.generateSecretKey())

            assertEquals(1, received.size)
            val got = received.single()
            assertEquals("evt-otp-99", got.id)
            assertEquals("备用机-移动", got.device)
            assertEquals("短信", got.app)
            assertEquals("918273", got.code)
            assertEquals(
                "[备用机-移动] 验证码 918273 · 短信 · 阿里云",
                ReceivedNotificationPoster.formatTitle(got),
            )
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun webhookPresets_allRenderToValidPlatformJson() {
        val event = NotificationEvent(
            id = "evt-preset",
            packageName = "com.tencent.mm",
            appName = "微信",
            title = "张三说\"你好\"",
            body = "第一行\n验证码 123456",
            timestamp = 1735400000000L,
            deviceName = "备用机-移动",
        )
        val vars = TemplateRenderer.buildVariables(event)

        WebhookPresets.all.forEach { preset ->
            val rendered = TemplateRenderer.renderJsonTemplate(preset.bodyTemplate, vars)
            val obj = Json.parseToJsonElement(rendered).jsonObject
            when (preset.id) {
                "feishu" -> {
                    assertEquals("text", obj["msg_type"]?.jsonPrimitive?.content)
                    val text = obj["content"]!!.jsonObject["text"]!!.jsonPrimitive.content
                    assertTrue(text.contains("[备用机-移动] 微信 · 张三说\"你好\""))
                }
                "dingtalk", "wecom" -> {
                    assertEquals("text", obj["msgtype"]?.jsonPrimitive?.content)
                    val content = obj["text"]!!.jsonObject["content"]!!.jsonPrimitive.content
                    assertTrue(content.contains("[备用机-移动] 微信 · 张三说\"你好\""))
                }
                "ntfy" -> {
                    assertTrue(obj["title"]!!.jsonPrimitive.content.contains("[备用机-移动]"))
                    assertEquals(event.body, obj["message"]!!.jsonPrimitive.content)
                }
                "generic" -> {
                    assertEquals("备用机-移动", obj["device"]!!.jsonPrimitive.content)
                    assertEquals("微信", obj["app"]!!.jsonPrimitive.content)
                }
            }
        }
    }
}

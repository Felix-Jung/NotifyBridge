package com.notifybridge.app.core

import com.notifybridge.app.core.model.BarkConfig
import com.notifybridge.app.core.model.BarkGroupMode
import com.notifybridge.app.core.model.ChannelConfig
import com.notifybridge.app.core.model.ChannelType
import com.notifybridge.app.core.model.NotificationEvent
import com.notifybridge.app.core.push.BarkPushChannel
import com.notifybridge.app.core.util.BarkCrypto
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

class BarkPushChannelTest {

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
    fun send_plaintext_postsToNormalizedSubpathPushEndpoint() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"code":200,"message":"success"}"""))
        val baseUrl = server.url("/bark/").toString()

        val config = ChannelConfig(
            id = "bark-1",
            name = "我的 iPhone",
            type = ChannelType.BARK,
            bark = BarkConfig(
                serverUrl = baseUrl,
                deviceKey = "my-device-key",
                sound = "bell",
                groupByApp = true,
                level = "timeSensitive",
                isArchive = true,
            ),
        )
        val event = NotificationEvent(
            id = "e1",
            packageName = "com.tencent.mm",
            appName = "微信",
            title = "老板",
            body = "开会",
            deviceName = "备用机-移动",
        )

        val result = BarkPushChannel(config, httpClient).send(event)
        assertTrue(result.success)
        assertEquals(200, result.statusCode)
        assertFalse(result.retryable)

        val recorded = server.takeRequest(5, TimeUnit.SECONDS)!!
        assertEquals("POST", recorded.method)
        assertEquals("/bark/push", recorded.path)

        val bodyJson = Json.parseToJsonElement(recorded.body.readUtf8()).jsonObject
        assertEquals("my-device-key", bodyJson["device_key"]?.jsonPrimitive?.content)
        assertEquals("[备用机-移动] 微信 · 老板", bodyJson["title"]?.jsonPrimitive?.content)
        assertEquals("开会", bodyJson["body"]?.jsonPrimitive?.content)
        assertEquals("备用机-移动", bodyJson["group"]?.jsonPrimitive?.content)
        assertEquals("bell", bodyJson["sound"]?.jsonPrimitive?.content)
        assertEquals("timeSensitive", bodyJson["level"]?.jsonPrimitive?.content)
        assertEquals("1", bodyJson["isArchive"]?.jsonPrimitive?.content)
        assertTrue(bodyJson["isArchive"]!!.jsonPrimitive.isString)
    }

    @Test
    fun send_groupModesAndHideDeviceName_respectConfiguration() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"code":200,"message":"success"}"""))
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"code":200,"message":"success"}"""))

        val event = NotificationEvent(
            id = "e-mode",
            packageName = "com.tencent.mm",
            appName = "微信",
            title = "张三",
            body = "晚上吃饭吗",
            deviceName = "工作机",
        )

        val appGroupConfig = ChannelConfig(
            id = "bark-app-group",
            name = "按应用",
            type = ChannelType.BARK,
            bark = BarkConfig(
                serverUrl = server.url("/").toString(),
                deviceKey = "k1",
                groupMode = BarkGroupMode.APP,
                showDeviceNameInTitle = false,
            ),
        )
        assertTrue(BarkPushChannel(appGroupConfig, httpClient).send(event).success)
        val firstJson = Json.parseToJsonElement(server.takeRequest(5, TimeUnit.SECONDS)!!.body.readUtf8()).jsonObject
        assertEquals("微信 · 张三", firstJson["title"]?.jsonPrimitive?.content)
        assertEquals("微信", firstJson["group"]?.jsonPrimitive?.content)

        val noGroupConfig = ChannelConfig(
            id = "bark-no-group",
            name = "不分组",
            type = ChannelType.BARK,
            bark = BarkConfig(
                serverUrl = server.url("/").toString(),
                deviceKey = "k2",
                groupMode = BarkGroupMode.NONE,
                showDeviceNameInTitle = true,
            ),
        )
        assertTrue(BarkPushChannel(noGroupConfig, httpClient).send(event).success)
        val secondJson = Json.parseToJsonElement(server.takeRequest(5, TimeUnit.SECONDS)!!.body.readUtf8()).jsonObject
        assertEquals("[工作机] 微信 · 张三", secondJson["title"]?.jsonPrimitive?.content)
        assertNull(secondJson["group"])
    }

    @Test
    fun send_encrypted_sendsCiphertextAndIvWithoutPlaintextFields() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"code":200,"message":"success"}"""))
        val key = "1234567890123456"
        val iv = "abcdefghijkl"

        val config = ChannelConfig(
            id = "bark-enc",
            name = "加密通道",
            type = ChannelType.BARK,
            bark = BarkConfig(
                serverUrl = server.url("/").toString(),
                deviceKey = "enc-key",
                groupByApp = true,
                encryptionEnabled = true,
                encryptionAlgorithm = "AES-128-GCM",
                encryptionKey = key,
                encryptionIv = iv,
            ),
        )
        val event = NotificationEvent(
            id = "e2",
            packageName = "com.android.mms",
            appName = "短信",
            title = "银行提醒",
            body = "验证码 654321",
            deviceName = "Xiaomi 14",
        )

        val result = BarkPushChannel(config, httpClient).send(event)
        assertTrue(result.success)

        val recorded = server.takeRequest(5, TimeUnit.SECONDS)!!
        val bodyJson = Json.parseToJsonElement(recorded.body.readUtf8()).jsonObject
        assertEquals("enc-key", bodyJson["device_key"]?.jsonPrimitive?.content)
        val sentIv = bodyJson["iv"]!!.jsonPrimitive.content
        assertEquals(12, sentIv.length)
        assertNotEquals("each push needs a fresh IV", iv, sentIv)
        assertNull(bodyJson["title"])
        assertNull(bodyJson["body"])

        val ciphertext = bodyJson["ciphertext"]?.jsonPrimitive?.content!!
        val decrypted = BarkCrypto.decrypt(ciphertext, "AES-128-GCM", key, sentIv).getOrThrow()
        val innerJson = Json.parseToJsonElement(decrypted).jsonObject
        assertEquals("[Xiaomi 14] 验证码 654321 · 短信 · 银行提醒", innerJson["title"]?.jsonPrimitive?.content)
        assertEquals("验证码 654321", innerJson["body"]?.jsonPrimitive?.content)
        assertEquals("654321", innerJson["copy"]?.jsonPrimitive?.content)
        assertEquals("1", innerJson["autoCopy"]?.jsonPrimitive?.content)
        assertEquals("timeSensitive", innerJson["level"]?.jsonPrimitive?.content)
        assertEquals("Xiaomi 14", innerJson["group"]?.jsonPrimitive?.content)
    }

    @Test
    fun send_otpAutoExtractDisabled_doesNotAddCopyOrModifyTitle() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"code":200,"message":"success"}"""))
        val config = ChannelConfig(
            id = "bark-no-otp",
            name = "原始转发",
            type = ChannelType.BARK,
            bark = BarkConfig(
                serverUrl = server.url("/").toString(),
                deviceKey = "plain-key",
                otpAutoExtract = false,
            ),
        )
        val event = NotificationEvent(
            id = "e-no-otp",
            packageName = "com.android.mms",
            appName = "短信",
            title = "阿里云",
            body = "验证码 482910，5分钟内有效",
        )

        val result = BarkPushChannel(config, httpClient).send(event)
        assertTrue(result.success)
        val recorded = server.takeRequest(5, TimeUnit.SECONDS)!!
        val bodyJson = Json.parseToJsonElement(recorded.body.readUtf8()).jsonObject
        assertEquals("短信 · 阿里云", bodyJson["title"]?.jsonPrimitive?.content)
        assertNull(bodyJson["copy"])
        assertNull(bodyJson["autoCopy"])
        assertEquals("active", bodyJson["level"]?.jsonPrimitive?.content)
    }

    @Test
    fun send_retryableAndNonRetryableHttpErrors() = runBlocking {
        val config = ChannelConfig(
            id = "bark-err",
            name = "测试通道",
            type = ChannelType.BARK,
            bark = BarkConfig(serverUrl = server.url("/").toString(), deviceKey = "key"),
        )
        val channel = BarkPushChannel(config, httpClient)
        val event = NotificationEvent(id = "e3", packageName = "a", appName = "A", title = "T", body = "B")

        server.enqueue(MockResponse().setResponseCode(503).setBody("service unavailable"))
        val res503 = channel.send(event)
        assertFalse(res503.success)
        assertEquals(503, res503.statusCode)
        assertTrue(res503.retryable)

        server.enqueue(MockResponse().setResponseCode(429).setBody("rate limit"))
        val res429 = channel.send(event)
        assertFalse(res429.success)
        assertTrue(res429.retryable)

        server.enqueue(MockResponse().setResponseCode(400).setBody("""{"code":400,"message":"device key invalid"}"""))
        val res400 = channel.send(event)
        assertFalse(res400.success)
        assertFalse(res400.retryable)
        assertEquals("device key invalid", res400.errorMessage)
    }
}

package com.notifybridge.app.core

import com.notifybridge.app.core.model.AppSettings
import com.notifybridge.app.core.model.NotificationEvent
import com.notifybridge.app.core.push.FilterDecision
import com.notifybridge.app.core.push.NotificationFilter
import com.notifybridge.app.core.util.UpdateChecker
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class UpdateAndFilterTest {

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
    fun updateChecker_semverComparison() {
        assertTrue(UpdateChecker.isNewerVersion("v1.2.0", "1.1.0"))
        assertTrue(UpdateChecker.isNewerVersion("v1.1.1", "1.1.0"))
        assertTrue(UpdateChecker.isNewerVersion("2.0.0", "1.9.9"))
        assertTrue(UpdateChecker.isNewerVersion("v1.2.0", "1.2.0-beta.1"))

        assertFalse(UpdateChecker.isNewerVersion("v1.1.0", "1.1.0"))
        assertFalse(UpdateChecker.isNewerVersion("v1.0.9", "1.1.0"))
        assertFalse(UpdateChecker.isNewerVersion("v1.2.0-beta.1", "1.2.0"))
        assertFalse(UpdateChecker.isNewerVersion("invalid", "1.1.0"))
    }

    @Test
    fun updateChecker_fetchesAndParsesGitHubReleaseAsset() = runBlocking {
        val releaseJson = """
            {
              "tag_name": "v1.2.0",
              "name": "NotifyBridge v1.2.0",
              "body": "新增自动更新、仅息屏流转与短信直读防打码",
              "html_url": "https://github.com/Felix-Jung/NotifyBridge/releases/tag/v1.2.0",
              "assets": [
                {
                  "name": "NotifyBridge-v1.2.0-release.apk.sha256",
                  "size": 96,
                  "browser_download_url": "https://example.com/app.sha256"
                },
                {
                  "name": "NotifyBridge-v1.2.0-release.apk",
                  "size": 2150000,
                  "browser_download_url": "https://example.com/NotifyBridge-v1.2.0-release.apk"
                }
              ]
            }
        """.trimIndent()

        server.enqueue(MockResponse().setResponseCode(200).setBody(releaseJson))
        val newer = UpdateChecker.checkLatestRelease(
            httpClient = httpClient,
            currentVersion = "1.1.0",
            apiUrl = server.url("/releases/latest").toString(),
        ).getOrThrow()
        assertNotNull(newer)
        assertEquals("v1.2.0", newer!!.tagName)
        assertEquals("NotifyBridge-v1.2.0-release.apk", newer.apkFileName)
        assertEquals("https://example.com/NotifyBridge-v1.2.0-release.apk", newer.apkDownloadUrl)
        assertEquals(2150000L, newer.apkSizeBytes)

        server.enqueue(MockResponse().setResponseCode(200).setBody(releaseJson))
        val upToDate = UpdateChecker.checkLatestRelease(
            httpClient = httpClient,
            currentVersion = "1.2.0",
            apiUrl = server.url("/releases/latest").toString(),
        ).getOrThrow()
        assertNull(upToDate)
    }

    @Test
    fun notificationFilter_onlyWhenScreenOff_blocksWhileInteractiveAndAllowsWhenOff() {
        val now = 1_735_400_000_000L
        val filter = NotificationFilter(nowProvider = { now })
        val event = NotificationEvent(
            id = "e-screen",
            packageName = "com.tencent.mm",
            appName = "微信",
            title = "张三",
            body = "在吗",
            timestamp = now,
        )

        val screenOffOnly = AppSettings(onlyWhenScreenOff = true, dedupeWindowSeconds = 0)
        assertTrue(filter.shouldForward(event, screenOffOnly, isScreenOn = true) is FilterDecision.Drop)
        assertEquals(FilterDecision.Allow, filter.shouldForward(event, screenOffOnly, isScreenOn = false))

        val alwaysForward = AppSettings(onlyWhenScreenOff = false, dedupeWindowSeconds = 0)
        assertEquals(FilterDecision.Allow, filter.shouldForward(event, alwaysForward, isScreenOn = true))
    }

    @Test
    fun notificationFilter_detectsMaskedOtpNotifications() {
        assertTrue(NotificationFilter.isMaskedNotification("短信", "您的验证码是 ******"))
        assertTrue(NotificationFilter.isMaskedNotification("短信", "验证码 ••••••"))
        assertTrue(NotificationFilter.isMaskedNotification("银行", "Sensitive notification content hidden"))
        assertTrue(NotificationFilter.isMaskedNotification("通知", "敏感内容已隐藏"))
        assertFalse(NotificationFilter.isMaskedNotification("短信", "您的验证码是 482910，5分钟内有效"))
    }
}

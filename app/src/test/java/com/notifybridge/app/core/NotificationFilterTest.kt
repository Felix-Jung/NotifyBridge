package com.notifybridge.app.core

import com.notifybridge.app.core.model.AppSettings
import com.notifybridge.app.core.model.FilterMode
import com.notifybridge.app.core.model.NotificationEvent
import com.notifybridge.app.core.push.FilterDecision
import com.notifybridge.app.core.push.NotificationFilter
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationFilterTest {

    private fun sampleEvent(
        id: String = "1",
        pkg: String = "com.tencent.mm",
        title: String = "新消息",
        body: String = "晚上吃什么",
        timestamp: Long = 10_000L,
        isOngoing: Boolean = false,
    ) = NotificationEvent(
        id = id,
        packageName = pkg,
        appName = "微信",
        title = title,
        body = body,
        timestamp = timestamp,
        isOngoing = isOngoing,
    )

    @Test
    fun shouldForward_dropsWhenForwardingDisabled() {
        val filter = NotificationFilter { 10_000L }
        val decision = filter.shouldForward(sampleEvent(), AppSettings(forwardingEnabled = false))
        assertTrue(decision is FilterDecision.Drop)
    }

    @Test
    fun shouldForward_dropsOngoingWhenEnabled() {
        val filter = NotificationFilter { 10_000L }
        val settings = AppSettings(ignoreOngoing = true)
        assertTrue(filter.shouldForward(sampleEvent(isOngoing = true), settings) is FilterDecision.Drop)
        assertTrue(filter.shouldForward(sampleEvent(isOngoing = true), settings.copy(ignoreOngoing = false)) is FilterDecision.Allow)
    }

    @Test
    fun shouldForward_dropsStaleEvents() {
        val filter = NotificationFilter { 200_000L }
        val settings = AppSettings(maxEventAgeSeconds = 60)
        assertTrue(filter.shouldForward(sampleEvent(timestamp = 100_000L), settings) is FilterDecision.Drop)
        assertTrue(filter.shouldForward(sampleEvent(timestamp = 150_000L), settings) is FilterDecision.Allow)
    }

    @Test
    fun shouldForward_respectsGlobalFilterModes() {
        val filter = NotificationFilter { 10_000L }
        val allowlist = AppSettings(
            globalFilterMode = FilterMode.ALLOWLIST,
            globalFilteredPackages = setOf("com.tencent.mm"),
            dedupeWindowSeconds = 0,
        )
        assertTrue(filter.shouldForward(sampleEvent(pkg = "com.tencent.mm"), allowlist) is FilterDecision.Allow)
        assertTrue(filter.shouldForward(sampleEvent(pkg = "com.example.other"), allowlist) is FilterDecision.Drop)

        val blocklist = AppSettings(
            globalFilterMode = FilterMode.BLOCKLIST,
            globalFilteredPackages = setOf("com.android.systemui"),
            dedupeWindowSeconds = 0,
        )
        assertTrue(filter.shouldForward(sampleEvent(pkg = "com.android.systemui"), blocklist) is FilterDecision.Drop)
        assertTrue(filter.shouldForward(sampleEvent(pkg = "com.tencent.mm"), blocklist) is FilterDecision.Allow)
    }

    @Test
    fun shouldForward_matchesKeywordBlacklistCaseInsensitive() {
        val filter = NotificationFilter { 10_000L }
        val settings = AppSettings(keywordBlacklist = listOf("promo", "营销"), dedupeWindowSeconds = 0)
        assertTrue(filter.shouldForward(sampleEvent(title = "Special PROMO", body = "discount"), settings) is FilterDecision.Drop)
        assertTrue(filter.shouldForward(sampleEvent(title = "通知", body = "这是一条营销短信"), settings) is FilterDecision.Drop)
        assertTrue(filter.shouldForward(sampleEvent(title = "验证码", body = "您的登录码是 8888"), settings) is FilterDecision.Allow)
    }

    @Test
    fun shouldForward_dedupesWithinWindowAndAllowsAfterExpiry() {
        var now = 10_000L
        val filter = NotificationFilter { now }
        val settings = AppSettings(dedupeWindowSeconds = 3, maxEventAgeSeconds = 180)

        assertTrue(filter.shouldForward(sampleEvent(id = "1", timestamp = now), settings) is FilterDecision.Allow)

        now = 12_500L
        assertTrue(filter.shouldForward(sampleEvent(id = "2", timestamp = now), settings) is FilterDecision.Drop)

        now = 13_000L
        assertTrue(filter.shouldForward(sampleEvent(id = "3", timestamp = now), settings) is FilterDecision.Allow)
    }
}

package com.notifybridge.app.core

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import com.notifybridge.app.core.model.ChannelConfig
import com.notifybridge.app.core.model.ChannelType
import com.notifybridge.app.core.model.FilterMode
import com.notifybridge.app.core.model.NotificationEvent
import com.notifybridge.app.core.model.WebhookConfig
import com.notifybridge.app.core.push.NotificationFilter
import com.notifybridge.app.core.push.PushChannelRegistry
import com.notifybridge.app.core.push.PushDispatcher
import com.notifybridge.app.core.storage.AppRepository
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit

class PushDispatcherTest {

    private lateinit var server: MockWebServer
    private lateinit var scope: CoroutineScope
    private lateinit var repository: AppRepository
    private lateinit var dispatcher: PushDispatcher
    private val uncaught = CopyOnWriteArrayList<Throwable>()

    @Before
    fun setUp() {
        server = MockWebServer().apply { start() }
        uncaught.clear()
        scope = CoroutineScope(
            SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, e -> uncaught.add(e) },
        )
        repository = AppRepository(FakeContext())
        dispatcher = PushDispatcher(
            repository = repository,
            registry = PushChannelRegistry(),
            filter = NotificationFilter(),
            httpClient = OkHttpClient(),
            scope = scope,
            baseRetryDelayMs = 1L,
            deviceNameProvider = { "测试备用机" },
        )
    }

    @After
    fun tearDown() {
        scope.cancel()
        server.shutdown()
    }

    @Test
    fun channelThrowingUnexpectedly_isLoggedAndDoesNotStopLaterForwarding() {
        // OkHttp rejects non-ASCII header values with IllegalArgumentException.
        repository.saveChannel(webhook("bad", headersJson = """{"X-Name":"我的手机"}"""))
        dispatcher.start()
        dispatcher.enqueue(event("first"))
        waitUntil { uncaught.isNotEmpty() || repository.logs.value.isNotEmpty() }

        repository.deleteChannel("bad")
        repository.saveChannel(webhook("good"))
        server.enqueue(MockResponse().setResponseCode(200))
        dispatcher.enqueue(event("second"))

        assertNotNull("forwarding loop died", server.takeRequest(5, TimeUnit.SECONDS))
        assertTrue("uncaught: $uncaught", uncaught.isEmpty())
        waitUntil { repository.logs.value.any { it.title == "second" } }
        assertFalse(repository.logs.value.first { it.title == "first" }.success)
    }

    @Test
    fun sendImmediate_testNotificationIgnoresPackageAllowlist() = runBlocking {
        repository.saveChannel(
            webhook("only-wechat").copy(
                packageFilterMode = FilterMode.ALLOWLIST,
                filteredPackages = setOf("com.tencent.mm"),
            ),
        )
        server.enqueue(MockResponse().setResponseCode(200))
        assertEquals(1, dispatcher.sendImmediate(event("test")).size)
        val recorded = server.takeRequest(5, TimeUnit.SECONDS)!!
        assertTrue(recorded.body.readUtf8().contains(""""device":"测试备用机""""))
    }

    private fun webhook(id: String, headersJson: String = "{}") = ChannelConfig(
        id = id,
        name = id,
        type = ChannelType.WEBHOOK,
        webhook = WebhookConfig(url = server.url("/hook").toString(), headersJson = headersJson),
    )

    private fun event(title: String) = NotificationEvent(
        id = title,
        packageName = "com.example.app",
        appName = "Example",
        title = title,
        body = "body",
    )

    private fun waitUntil(condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000
        while (!condition() && System.currentTimeMillis() < deadline) Thread.sleep(10)
        assertTrue("timed out", condition())
    }
}

private class FakeContext : ContextWrapper(null) {
    private val prefs = FakePrefs()
    override fun getApplicationContext(): Context = this
    override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences = prefs
}

private class FakePrefs : SharedPreferences {
    private val map = java.util.concurrent.ConcurrentHashMap<String, String>()
    override fun getAll(): MutableMap<String, *> = map
    override fun getString(key: String, defValue: String?): String? = map[key] ?: defValue
    override fun getStringSet(key: String?, defValues: MutableSet<String>?) = defValues
    override fun getInt(key: String?, defValue: Int) = defValue
    override fun getLong(key: String?, defValue: Long) = defValue
    override fun getFloat(key: String?, defValue: Float) = defValue
    override fun getBoolean(key: String?, defValue: Boolean) = defValue
    override fun contains(key: String): Boolean = map.containsKey(key)
    override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
    override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
    override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
        override fun putString(key: String, value: String?) = apply { if (value == null) map.remove(key) else map[key] = value }
        override fun putStringSet(key: String?, values: MutableSet<String>?) = this
        override fun putInt(key: String?, value: Int) = this
        override fun putLong(key: String?, value: Long) = this
        override fun putFloat(key: String?, value: Float) = this
        override fun putBoolean(key: String?, value: Boolean) = this
        override fun remove(key: String) = apply { map.remove(key) }
        override fun clear() = apply { map.clear() }
        override fun commit() = true
        override fun apply() = Unit
    }
}

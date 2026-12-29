package com.notifybridge.app.core.push

import com.notifybridge.app.core.model.ChannelConfig
import com.notifybridge.app.core.model.ChannelType
import okhttp3.OkHttpClient
import java.util.concurrent.ConcurrentHashMap

typealias ChannelFactory = (ChannelConfig, OkHttpClient) -> PushChannel

class PushChannelRegistry {

    private val factories = ConcurrentHashMap<ChannelType, ChannelFactory>()

    init {
        register(ChannelType.BARK) { config, client -> BarkPushChannel(config, client) }
        register(ChannelType.ANDROID_RELAY) { config, client -> AndroidRelayPushChannel(config, client) }
        register(ChannelType.WEBHOOK) { config, client -> WebhookPushChannel(config, client) }
    }

    fun register(type: ChannelType, factory: ChannelFactory) {
        factories[type] = factory
    }

    fun create(config: ChannelConfig, httpClient: OkHttpClient): PushChannel {
        val factory = factories[config.type]
            ?: error("未注册的推送通道类型：${config.type}")
        return factory(config, httpClient)
    }
}

package com.notifybridge.app.core.storage

import android.content.Context
import android.content.SharedPreferences
import com.notifybridge.app.core.model.AppSettings
import com.notifybridge.app.core.model.ChannelConfig
import com.notifybridge.app.core.model.DeliveryLog
import com.notifybridge.app.core.model.ExportConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class AppRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val lock = Any()

    private val compactJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    private val prettyJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _channels = MutableStateFlow(loadChannels())
    val channels: StateFlow<List<ChannelConfig>> = _channels.asStateFlow()

    private val _logs = MutableStateFlow(loadLogs())
    val logs: StateFlow<List<DeliveryLog>> = _logs.asStateFlow()

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        synchronized(lock) {
            val updated = transform(_settings.value)
            _settings.value = updated
            prefs.edit().putString(KEY_SETTINGS, compactJson.encodeToString(updated)).apply()

            val maxLogs = updated.maxLogEntries.coerceIn(1, MAX_ALLOWED_LOG_ENTRIES)
            if (_logs.value.size > maxLogs) {
                val trimmed = _logs.value.take(maxLogs)
                _logs.value = trimmed
                prefs.edit().putString(KEY_LOGS, compactJson.encodeToString(trimmed)).apply()
            }
        }
    }

    fun saveChannel(channel: ChannelConfig) {
        synchronized(lock) {
            val current = _channels.value.toMutableList()
            val existingIndex = current.indexOfFirst { it.id == channel.id }
            if (existingIndex >= 0) {
                current[existingIndex] = channel
            } else {
                current.add(channel)
            }
            _channels.value = current
            prefs.edit().putString(KEY_CHANNELS, compactJson.encodeToString(current)).apply()
        }
    }

    fun deleteChannel(channelId: String) {
        synchronized(lock) {
            val updated = _channels.value.filterNot { it.id == channelId }
            _channels.value = updated
            prefs.edit().putString(KEY_CHANNELS, compactJson.encodeToString(updated)).apply()
        }
    }

    fun toggleChannel(channelId: String, enabled: Boolean) {
        synchronized(lock) {
            val updated = _channels.value.map { channel ->
                if (channel.id == channelId) channel.copy(enabled = enabled) else channel
            }
            _channels.value = updated
            prefs.edit().putString(KEY_CHANNELS, compactJson.encodeToString(updated)).apply()
        }
    }

    fun appendLog(log: DeliveryLog) {
        synchronized(lock) {
            val maxLogs = _settings.value.maxLogEntries.coerceIn(1, MAX_ALLOWED_LOG_ENTRIES)
            val updated = buildList(capacity = minOf(_logs.value.size + 1, maxLogs)) {
                add(log)
                for (existing in _logs.value) {
                    if (size >= maxLogs) break
                    add(existing)
                }
            }
            _logs.value = updated
            prefs.edit().putString(KEY_LOGS, compactJson.encodeToString(updated)).apply()
        }
    }

    fun clearLogs() {
        synchronized(lock) {
            _logs.value = emptyList()
            prefs.edit().putString(KEY_LOGS, compactJson.encodeToString(emptyList<DeliveryLog>())).apply()
        }
    }

    fun exportConfigJson(): String {
        val snapshot = synchronized(lock) {
            ExportConfig(
                version = CURRENT_EXPORT_VERSION,
                settings = _settings.value,
                channels = _channels.value,
            )
        }
        return prettyJson.encodeToString(snapshot)
    }

    fun importConfigJson(jsonText: String): Result<ExportConfig> = runCatching {
        val trimmed = jsonText.trim()
        require(trimmed.isNotEmpty()) { "配置内容不能为空" }

        val parsed = compactJson.decodeFromString<ExportConfig>(trimmed)
        require(parsed.version >= 1) { "不支持的配置版本号：${parsed.version}" }

        val sanitizedChannels = parsed.channels
            .filter { it.id.isNotBlank() && it.name.isNotBlank() }
            .distinctBy { it.id }

        val sanitized = parsed.copy(channels = sanitizedChannels)
        synchronized(lock) {
            _settings.value = sanitized.settings
            _channels.value = sanitized.channels
            prefs.edit()
                .putString(KEY_SETTINGS, compactJson.encodeToString(sanitized.settings))
                .putString(KEY_CHANNELS, compactJson.encodeToString(sanitized.channels))
                .apply()
        }
        sanitized
    }

    private fun loadSettings(): AppSettings {
        val raw = prefs.getString(KEY_SETTINGS, null) ?: return AppSettings()
        return runCatching { compactJson.decodeFromString<AppSettings>(raw) }
            .getOrDefault(AppSettings())
    }

    private fun loadChannels(): List<ChannelConfig> {
        val raw = prefs.getString(KEY_CHANNELS, null) ?: return emptyList()
        return runCatching { compactJson.decodeFromString<List<ChannelConfig>>(raw) }
            .getOrDefault(emptyList())
    }

    private fun loadLogs(): List<DeliveryLog> {
        val raw = prefs.getString(KEY_LOGS, null) ?: return emptyList()
        return runCatching { compactJson.decodeFromString<List<DeliveryLog>>(raw) }
            .getOrDefault(emptyList())
    }

    companion object {
        const val PREFS_NAME = "notify_bridge_prefs"
        private const val KEY_SETTINGS = "settings_json"
        private const val KEY_CHANNELS = "channels_json"
        private const val KEY_LOGS = "logs_json"
        private const val CURRENT_EXPORT_VERSION = 1
        private const val MAX_ALLOWED_LOG_ENTRIES = 2000
    }
}

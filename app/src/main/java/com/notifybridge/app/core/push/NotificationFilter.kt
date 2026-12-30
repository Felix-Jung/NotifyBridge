package com.notifybridge.app.core.push

import com.notifybridge.app.core.model.AppSettings
import com.notifybridge.app.core.model.NotificationEvent

sealed interface FilterDecision {
    data object Allow : FilterDecision
    data class Drop(val reason: String) : FilterDecision
}

class NotificationFilter(
    private val nowProvider: () -> Long = System::currentTimeMillis,
) {
    private val lock = Any()
    private val recentSignatures = LinkedHashMap<String, Long>()

    fun shouldForward(
        event: NotificationEvent,
        settings: AppSettings,
        isScreenOn: Boolean = false,
    ): FilterDecision {
        if (!settings.forwardingEnabled) {
            return FilterDecision.Drop("总转发开关已关闭")
        }

        if (settings.onlyWhenScreenOff && isScreenOn) {
            return FilterDecision.Drop("当前处于亮屏状态，已按「仅息屏时流转」跳过")
        }

        if (settings.ignoreOngoing && event.isOngoing) {
            return FilterDecision.Drop("已忽略常驻通知")
        }

        val now = nowProvider()
        if (settings.maxEventAgeSeconds > 0) {
            val maxAgeMs = settings.maxEventAgeSeconds * 1000L
            if (now - event.timestamp > maxAgeMs) {
                return FilterDecision.Drop("通知已超过最大允许延迟（${settings.maxEventAgeSeconds}s）")
            }
        }

        if (!settings.globalFilterMode.matches(event.packageName, settings.globalFilteredPackages)) {
            return FilterDecision.Drop("已被全局应用规则过滤：${event.packageName}")
        }

        if (settings.keywordBlacklist.isNotEmpty()) {
            val combinedText = "${event.title}\n${event.body}"
            val matchedKeyword = settings.keywordBlacklist
                .map { it.trim() }
                .firstOrNull { keyword ->
                    keyword.isNotEmpty() && combinedText.contains(keyword, ignoreCase = true)
                }
            if (matchedKeyword != null) {
                return FilterDecision.Drop("命中关键词黑名单：$matchedKeyword")
            }
        }

        if (settings.dedupeWindowSeconds > 0) {
            val windowMs = settings.dedupeWindowSeconds * 1000L
            val signature = "${event.packageName}|${event.title}|${event.body}"
            synchronized(lock) {
                val iterator = recentSignatures.entries.iterator()
                while (iterator.hasNext()) {
                    val entry = iterator.next()
                    if (now - entry.value >= windowMs) {
                        iterator.remove()
                    }
                }
                val lastSeen = recentSignatures[signature]
                if (lastSeen != null && now - lastSeen < windowMs) {
                    return FilterDecision.Drop("去重时间窗内重复通知（${settings.dedupeWindowSeconds}s）")
                }
                recentSignatures[signature] = now
            }
        }

        return FilterDecision.Allow
    }

    fun clearHistory() {
        synchronized(lock) {
            recentSignatures.clear()
        }
    }

    companion object {
        private val MASKED_PLACEHOLDER_REGEX = Regex(
            """(?i)(\*{4,}|•{4,}|●{4,}|敏感通知|敏感内容|内容已隐藏|验证码已隐藏|sensitive\s+notification|contents?\s+hidden)""",
        )

        /** 检测通知文本是否被国产 ROM 或 Android 15 脱敏打码成星号/占位提示。 */
        fun isMaskedNotification(title: String, body: String): Boolean {
            val combined = "$title\n$body"
            return MASKED_PLACEHOLDER_REGEX.containsMatchIn(combined)
        }
    }
}

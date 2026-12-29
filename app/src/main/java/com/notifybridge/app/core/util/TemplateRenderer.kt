package com.notifybridge.app.core.util

import com.notifybridge.app.core.model.NotificationEvent
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.time.Instant

object TemplateRenderer {

    private val PLACEHOLDER_REGEX = Regex("""\{\{([a-zA-Z0-9_]+)\}\}""")
    private val JSON_NUMBER_REGEX = Regex("""-?(?:0|[1-9]\d*)(?:\.\d+)?(?:[eE][+-]?\d+)?""")

    private val jsonParser = Json {
        ignoreUnknownKeys = true
    }

    fun buildVariables(event: NotificationEvent): Map<String, String> {
        val code = event.otpCode?.takeIf { it.isNotBlank() }
            ?: OtpExtractor.extract(event.title, event.body).orEmpty()
        return mapOf(
            "device" to event.deviceName,
            "app" to event.appName,
            "package" to event.packageName,
            "title" to event.title,
            "body" to event.body,
            "code" to code,
            "timestamp" to event.timestamp.toString(),
            "timestampIso" to Instant.ofEpochMilli(event.timestamp).toString(),
            "eventId" to event.id,
        )
    }

    /**
     * 渲染 JSON 模板中的 `{{variable}}` 占位符：
     * - 位于 JSON 字符串引号内时，自动按 JSON 字符串规则转义特殊字符与控制字符；
     * - 位于引号外且值为合法数字（如 `{{timestamp}}`）时，直接输出数字不加额外引号。
     * 未在 [variables] 中出现的占位符保持原样。
     */
    fun renderJsonTemplate(template: String, variables: Map<String, String>): String {
        if (template.isEmpty() || variables.isEmpty()) return template

        val result = StringBuilder(template.length + 64)
        var inString = false
        var escaped = false
        var i = 0

        while (i < template.length) {
            val c = template[i]

            if (c == '{' && i + 1 < template.length && template[i + 1] == '{') {
                val match = PLACEHOLDER_REGEX.matchAt(template, i)
                if (match != null) {
                    val key = match.groupValues[1]
                    val value = variables[key]
                    if (value != null) {
                        if (inString) {
                            result.append(escapeJsonString(value))
                        } else if (JSON_NUMBER_REGEX.matches(value)) {
                            result.append(value)
                        } else {
                            result.append(escapeJsonString(value))
                        }
                        i = match.range.last + 1
                        escaped = false
                        continue
                    }
                }
            }

            result.append(c)
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (c == '\\') {
                    escaped = true
                } else if (c == '"') {
                    inString = false
                }
            } else if (c == '"') {
                inString = true
                escaped = false
            }
            i++
        }

        return result.toString()
    }

    fun escapeJsonString(value: String): String {
        val sb = StringBuilder(value.length + 8)
        for (ch in value) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> {
                    if (ch.code < 0x20) {
                        sb.append("\\u")
                        sb.append(ch.code.toString(16).padStart(4, '0'))
                    } else {
                        sb.append(ch)
                    }
                }
            }
        }
        return sb.toString()
    }

    fun parseHeadersJson(headersJson: String): Result<Map<String, String>> = runCatching {
        val trimmed = headersJson.trim()
        if (trimmed.isEmpty()) return@runCatching emptyMap()

        val element = jsonParser.parseToJsonElement(trimmed)
        require(element is JsonObject) { "Headers JSON 必须是对象格式，例如 {\"Authorization\":\"Bearer xxx\"}" }

        val headers = LinkedHashMap<String, String>(element.size)
        for ((key, value) in element) {
            require(key.isNotBlank()) { "请求头名称不能为空" }
            require(value is JsonPrimitive) { "请求头 \"$key\" 的值必须是字符串或基础类型" }
            headers[key] = value.content
        }
        headers
    }
}

package com.notifybridge.app.core.util

import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.util.Base64

const val DEFAULT_RELAY_SERVER_URL = "https://ntfy.sh"

@Serializable
data class RelayPairingPayload(
    val s: String = DEFAULT_RELAY_SERVER_URL,
    val t: String,
    val k: String,
    val n: String = "",
)

@Serializable
data class RelayMessage(
    val id: String,
    val device: String = "",
    val app: String = "",
    val pkg: String = "",
    val title: String = "",
    val body: String = "",
    val code: String? = null,
    val ts: Long = System.currentTimeMillis(),
)

@Serializable
data class RelayEnvelope(
    val v: Int = 1,
    val iv: String,
    val ct: String,
)

data class RelayPairingConfig(
    val serverUrl: String,
    val topic: String,
    val secretKey: String,
    val deviceName: String = "",
)

/**
 * 安卓跨网互传（收发一体）加密与配对码工具。
 *
 * 中继服务器仅中转 AES-256-GCM 密文信封 [RelayEnvelope]，看不到通知标题、正文、应用名或验证码。
 */
object RelayCrypto {

    const val PAIRING_PREFIX = "NB1:"
    private const val ALGORITHM = "AES-256-GCM"
    private const val KEY_LENGTH = 32
    private const val TOPIC_RANDOM_LENGTH = 24
    private const val ALPHANUM = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
    private const val TOPIC_ALPHABET = "abcdefghijklmnopqrstuvwxyz0123456789"

    private val secureRandom = SecureRandom()
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun generateTopic(): String {
        val body = CharArray(TOPIC_RANDOM_LENGTH) { TOPIC_ALPHABET[secureRandom.nextInt(TOPIC_ALPHABET.length)] }
        return "nb-${String(body)}"
    }

    fun generateSecretKey(): String {
        return String(CharArray(KEY_LENGTH) { ALPHANUM[secureRandom.nextInt(ALPHANUM.length)] })
    }

    fun generatePairingConfig(serverUrl: String = DEFAULT_RELAY_SERVER_URL): RelayPairingConfig {
        val normalized = normalizeServerUrl(serverUrl) ?: DEFAULT_RELAY_SERVER_URL
        return RelayPairingConfig(
            serverUrl = normalized,
            topic = generateTopic(),
            secretKey = generateSecretKey(),
        )
    }

    fun normalizeServerUrl(rawUrl: String): String? {
        val trimmed = rawUrl.trim().trimEnd('/')
        if (trimmed.isEmpty()) return null
        val parsed = trimmed.toHttpUrlOrNull() ?: return null
        if (parsed.scheme != "http" && parsed.scheme != "https") return null
        return trimmed
    }

    fun buildWebSocketUrl(serverUrl: String, topic: String, since: String? = null): String? {
        val normalized = normalizeServerUrl(serverUrl) ?: return null
        val cleanTopic = topic.trim()
        if (!isValidTopic(cleanTopic)) return null
        val wsBase = when {
            normalized.startsWith("https://", ignoreCase = true) -> "wss://" + normalized.substring(8)
            normalized.startsWith("http://", ignoreCase = true) -> "ws://" + normalized.substring(7)
            else -> return null
        }
        val query = since?.trim()?.takeIf { it.isNotEmpty() }?.let { "?since=$it" }.orEmpty()
        return "$wsBase/$cleanTopic/ws$query"
    }

    fun isValidTopic(topic: String): Boolean {
        val trimmed = topic.trim()
        return trimmed.length in 6..64 && trimmed.all { it.isLetterOrDigit() || it == '-' || it == '_' }
    }

    fun validateKey(secretKey: String): String? {
        val bytes = secretKey.toByteArray(StandardCharsets.UTF_8)
        if (bytes.size != KEY_LENGTH) {
            return "加密密钥长度必须为 $KEY_LENGTH 字节（当前 ${bytes.size} 字节）"
        }
        return null
    }

    fun encodePairingCode(
        serverUrl: String,
        topic: String,
        secretKey: String,
        deviceName: String = "",
    ): Result<String> = runCatching {
        val normalized = normalizeServerUrl(serverUrl)
            ?: error("中继服务器地址无效：$serverUrl")
        val cleanTopic = topic.trim()
        require(isValidTopic(cleanTopic)) { "频道 Topic 格式无效（需 6–64 位字母、数字、- 或 _）" }
        validateKey(secretKey)?.let { error(it) }

        val payloadJson = json.encodeToString(
            RelayPairingPayload(
                s = normalized,
                t = cleanTopic,
                k = secretKey,
                n = deviceName.trim().take(32),
            ),
        )
        val encoded = Base64.getUrlEncoder()
            .withoutPadding()
            .encodeToString(payloadJson.toByteArray(StandardCharsets.UTF_8))
        "$PAIRING_PREFIX$encoded"
    }

    fun decodePairingCode(rawCode: String): Result<RelayPairingConfig> = runCatching {
        val trimmed = rawCode.trim()
        require(trimmed.startsWith(PAIRING_PREFIX, ignoreCase = true)) {
            "配对码格式不正确，应以 $PAIRING_PREFIX 开头"
        }
        val body = trimmed.substring(PAIRING_PREFIX.length).trim()
        require(body.isNotEmpty()) { "配对码内容为空" }

        val decodedBytes = Base64.getUrlDecoder().decode(body)
        val payload = json.decodeFromString<RelayPairingPayload>(String(decodedBytes, StandardCharsets.UTF_8))

        val normalized = normalizeServerUrl(payload.s)
            ?: error("配对码中的中继地址无效：${payload.s}")
        val cleanTopic = payload.t.trim()
        require(isValidTopic(cleanTopic)) { "配对码中的频道 Topic 无效" }
        validateKey(payload.k)?.let { error(it) }

        RelayPairingConfig(
            serverUrl = normalized,
            topic = cleanTopic,
            secretKey = payload.k,
            deviceName = payload.n.trim(),
        )
    }

    fun encryptMessage(message: RelayMessage, secretKey: String): Result<String> = runCatching {
        validateKey(secretKey)?.let { error(it) }
        val plaintext = json.encodeToString(message)
        val iv = BarkCrypto.randomIv(ALGORITHM)
        val encrypted = BarkCrypto.encrypt(
            plaintext = plaintext,
            algorithm = ALGORITHM,
            key = secretKey,
            iv = iv,
        ).getOrThrow()

        json.encodeToString(
            RelayEnvelope(
                v = 1,
                iv = encrypted.ivValue,
                ct = encrypted.ciphertextBase64,
            ),
        )
    }

    fun decryptMessage(envelopeJson: String, secretKey: String): Result<RelayMessage> = runCatching {
        validateKey(secretKey)?.let { error(it) }
        val envelope = json.decodeFromString<RelayEnvelope>(envelopeJson.trim())
        require(envelope.v == 1) { "不支持的加密信封版本：${envelope.v}" }
        val plaintext = BarkCrypto.decrypt(
            ciphertextBase64 = envelope.ct,
            algorithm = ALGORITHM,
            key = secretKey,
            iv = envelope.iv,
        ).getOrThrow()
        json.decodeFromString<RelayMessage>(plaintext)
    }
}

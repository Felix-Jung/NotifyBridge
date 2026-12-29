package com.notifybridge.app.core.util

import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Bark 官方推送加密工具。
 *
 * 支持算法：AES-128-CBC、AES-192-CBC、AES-256-CBC、AES-128-GCM、AES-256-GCM。
 *
 * 说明：Bark iOS 端在解密时会按 UTF-8 原始字节读取请求体里的 `iv` 字段，
 * 因此在向 Bark 发送 JSON 时应使用 [EncryptedPayload.ivValue]（即用户配置的原始 IV 字符串），
 * 而不是 [EncryptedPayload.ivBase64]。
 */
object BarkCrypto {

    private const val GCM_TAG_LENGTH_BITS = 128
    private const val IV_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
    private val secureRandom = SecureRandom()

    private data class AlgorithmSpec(
        val transformation: String,
        val keySizeBytes: Int,
        val ivSizeBytes: Int,
        val isGcm: Boolean,
    )

    private val SUPPORTED_SPECS: Map<String, AlgorithmSpec> = mapOf(
        "AES-128-CBC" to AlgorithmSpec("AES/CBC/PKCS5Padding", keySizeBytes = 16, ivSizeBytes = 16, isGcm = false),
        "AES-192-CBC" to AlgorithmSpec("AES/CBC/PKCS5Padding", keySizeBytes = 24, ivSizeBytes = 16, isGcm = false),
        "AES-256-CBC" to AlgorithmSpec("AES/CBC/PKCS5Padding", keySizeBytes = 32, ivSizeBytes = 16, isGcm = false),
        "AES-128-GCM" to AlgorithmSpec("AES/GCM/NoPadding", keySizeBytes = 16, ivSizeBytes = 12, isGcm = true),
        "AES-256-GCM" to AlgorithmSpec("AES/GCM/NoPadding", keySizeBytes = 32, ivSizeBytes = 12, isGcm = true),
    )

    val supportedAlgorithms: List<String> = SUPPORTED_SPECS.keys.toList()

    /**
     * 加密结果。
     * @property ciphertextBase64 标准 Base64（带 padding）编码的密文；GCM 模式下已包含末尾 16 字节认证标签。
     * @property ivBase64 IV 原始字节的标准 Base64 编码，用于通用传输或调试展示。
     * @property ivValue 用户配置的原始 UTF-8 IV 字符串，匹配 Bark 官方 JSON 请求中的 `"iv"` 字段。
     */
    data class EncryptedPayload(
        val ciphertextBase64: String,
        val ivBase64: String,
        val ivValue: String = ivBase64,
    )

    /**
     * 校验 Bark 加密配置；合法返回 null，不合法返回中文错误提示。
     */
    fun validateConfig(algorithm: String, key: String, iv: String): String? {
        val spec = SUPPORTED_SPECS[algorithm.trim().uppercase()]
            ?: return "不支持的加密算法：$algorithm（仅支持 ${supportedAlgorithms.joinToString("、")}）"

        if (key.isEmpty()) {
            return "请填写加密密钥（Key），$algorithm 需要 ${spec.keySizeBytes} 字节"
        }
        val keyBytes = key.toByteArray(StandardCharsets.UTF_8)
        if (keyBytes.size != spec.keySizeBytes) {
            return "$algorithm 的密钥 UTF-8 长度必须为 ${spec.keySizeBytes} 字节（当前 ${keyBytes.size} 字节）"
        }

        if (iv.isEmpty()) {
            return "请填写偏移量（IV），$algorithm 需要 ${spec.ivSizeBytes} 字节"
        }
        val ivBytes = iv.toByteArray(StandardCharsets.UTF_8)
        if (ivBytes.size != spec.ivSizeBytes) {
            return "$algorithm 的 IV UTF-8 长度必须为 ${spec.ivSizeBytes} 字节（当前 ${ivBytes.size} 字节）"
        }

        return null
    }

    /**
     * 为单条推送生成随机 IV。重复使用同一 IV 会削弱加密（GCM 尤其严重）；
     * Bark 收到请求里的 `iv` 时会优先使用它，因此无需与 App 内保存的 IV 一致。
     */
    fun randomIv(algorithm: String): String {
        val size = SUPPORTED_SPECS[algorithm.trim().uppercase()]?.ivSizeBytes ?: 16
        return String(CharArray(size) { IV_ALPHABET[secureRandom.nextInt(IV_ALPHABET.length)] })
    }

    fun encrypt(
        plaintext: String,
        algorithm: String,
        key: String,
        iv: String,
    ): Result<EncryptedPayload> = runCatching {
        val normalizedAlgo = algorithm.trim().uppercase()
        val validationError = validateConfig(normalizedAlgo, key, iv)
        require(validationError == null) { validationError ?: "加密配置无效" }

        val spec = SUPPORTED_SPECS.getValue(normalizedAlgo)
        val keyBytes = key.toByteArray(StandardCharsets.UTF_8)
        val ivBytes = iv.toByteArray(StandardCharsets.UTF_8)
        val plainBytes = plaintext.toByteArray(StandardCharsets.UTF_8)

        val cipher = Cipher.getInstance(spec.transformation)
        val secretKey = SecretKeySpec(keyBytes, "AES")
        if (spec.isGcm) {
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_LENGTH_BITS, ivBytes))
        } else {
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, IvParameterSpec(ivBytes))
        }

        val cipherBytes = cipher.doFinal(plainBytes)
        val encoder = Base64.getEncoder()
        EncryptedPayload(
            ciphertextBase64 = encoder.encodeToString(cipherBytes),
            ivBase64 = encoder.encodeToString(ivBytes),
            ivValue = iv,
        )
    }

    fun decrypt(
        ciphertextBase64: String,
        algorithm: String,
        key: String,
        iv: String,
    ): Result<String> = runCatching {
        val normalizedAlgo = algorithm.trim().uppercase()
        val validationError = validateConfig(normalizedAlgo, key, iv)
        require(validationError == null) { validationError ?: "加密配置无效" }

        val spec = SUPPORTED_SPECS.getValue(normalizedAlgo)
        val keyBytes = key.toByteArray(StandardCharsets.UTF_8)
        val ivBytes = iv.toByteArray(StandardCharsets.UTF_8)
        val cipherBytes = Base64.getDecoder().decode(ciphertextBase64)

        val cipher = Cipher.getInstance(spec.transformation)
        val secretKey = SecretKeySpec(keyBytes, "AES")
        if (spec.isGcm) {
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_LENGTH_BITS, ivBytes))
        } else {
            cipher.init(Cipher.DECRYPT_MODE, secretKey, IvParameterSpec(ivBytes))
        }

        String(cipher.doFinal(cipherBytes), StandardCharsets.UTF_8)
    }
}

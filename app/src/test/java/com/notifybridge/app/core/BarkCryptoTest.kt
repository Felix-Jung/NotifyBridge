package com.notifybridge.app.core

import com.notifybridge.app.core.util.BarkCrypto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BarkCryptoTest {

    @Test
    fun validateConfig_validCbcAndGcm_returnsNull() {
        assertNull(BarkCrypto.validateConfig("AES-128-CBC", "1234567890123456", "abcdefghijklmnop"))
        assertNull(BarkCrypto.validateConfig("AES-192-CBC", "123456789012345678901234", "abcdefghijklmnop"))
        assertNull(BarkCrypto.validateConfig("AES-256-CBC", "12345678901234567890123456789012", "abcdefghijklmnop"))
        assertNull(BarkCrypto.validateConfig("AES-128-GCM", "1234567890123456", "abcdefghijkl"))
        assertNull(BarkCrypto.validateConfig("AES-256-GCM", "12345678901234567890123456789012", "abcdefghijkl"))
    }

    @Test
    fun validateConfig_invalidAlgorithmOrLength_returnsErrorMessage() {
        assertNotNull(BarkCrypto.validateConfig("DES-CBC", "12345678", "12345678"))
        assertNotNull(BarkCrypto.validateConfig("AES-128-CBC", "short", "abcdefghijklmnop"))
        assertNotNull(BarkCrypto.validateConfig("AES-128-CBC", "1234567890123456", "short"))
        assertNotNull(BarkCrypto.validateConfig("AES-128-GCM", "1234567890123456", "abcdefghijklmnop"))
        assertNotNull(BarkCrypto.validateConfig("AES-256-CBC", "1234567890123456", "abcdefghijklmnop"))
    }

    @Test
    fun validateConfig_utf8ByteLength_isCheckedCorrectly() {
        // 4 个中文字符 = 12 UTF-8 字节，不能满足 AES-128-CBC 的 16 字节要求
        assertNotNull(BarkCrypto.validateConfig("AES-128-CBC", "中文测试", "abcdefghijklmnop"))
    }

    @Test
    fun encryptAndDecrypt_allSupportedAlgorithms_roundTripMatches() {
        val sampleJson = """{"title":"测试标题","body":"收到一条验证码 123456\n请勿泄露","group":"短信"}"""
        val cases = listOf(
            Triple("AES-128-CBC", "1234567890abcdef", "fedcba0987654321"),
            Triple("AES-192-CBC", "1234567890abcdef12345678", "fedcba0987654321"),
            Triple("AES-256-CBC", "1234567890abcdef1234567890abcdef", "fedcba0987654321"),
            Triple("AES-128-GCM", "1234567890abcdef", "123456789012"),
            Triple("AES-256-GCM", "1234567890abcdef1234567890abcdef", "123456789012"),
        )

        for ((algo, key, iv) in cases) {
            val encryptedResult = BarkCrypto.encrypt(sampleJson, algo, key, iv)
            assertTrue("Encrypt failed for $algo: ${encryptedResult.exceptionOrNull()}", encryptedResult.isSuccess)
            val payload = encryptedResult.getOrThrow()
            assertEquals(iv, payload.ivValue)
            assertTrue(payload.ciphertextBase64.isNotEmpty())
            assertTrue(payload.ivBase64.isNotEmpty())

            val decryptedResult = BarkCrypto.decrypt(payload.ciphertextBase64, algo, key, payload.ivValue)
            assertTrue("Decrypt failed for $algo: ${decryptedResult.exceptionOrNull()}", decryptedResult.isSuccess)
            assertEquals("Round-trip mismatch for $algo", sampleJson, decryptedResult.getOrThrow())
        }
    }

    @Test
    fun decrypt_withWrongKey_fails() {
        val encrypted = BarkCrypto.encrypt("secret", "AES-128-GCM", "1234567890123456", "123456789012").getOrThrow()
        val wrongResult = BarkCrypto.decrypt(encrypted.ciphertextBase64, "AES-128-GCM", "6543210987654321", "123456789012")
        assertTrue(wrongResult.isFailure)
    }
}

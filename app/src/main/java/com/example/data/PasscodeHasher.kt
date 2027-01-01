package com.example.data

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Salted PBKDF2-HMAC-SHA256 hasher for the in-app Money section privacy passcode
 * and recovery answer. Never stores or logs plaintext secrets.
 */
object PasscodeHasher {
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 100_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    private val secureRandom = SecureRandom()

    data class HashBundle(val hashHex: String, val saltHex: String)

    fun hashSecret(secret: String): HashBundle {
        val salt = ByteArray(SALT_BYTES)
        secureRandom.nextBytes(salt)
        val hash = pbkdf2(secret.toCharArray(), salt)
        return HashBundle(
            hashHex = bytesToHex(hash),
            saltHex = bytesToHex(salt),
        )
    }

    fun verifySecret(candidate: String, storedHashHex: String, storedSaltHex: String): Boolean {
        if (storedHashHex.isBlank() || storedSaltHex.isBlank()) return false
        return runCatching {
            val salt = hexToBytes(storedSaltHex)
            val expected = hexToBytes(storedHashHex)
            val actual = pbkdf2(candidate.toCharArray(), salt)
            MessageDigest.isEqual(expected, actual)
        }.getOrDefault(false)
    }

    fun normalizeAnswer(answer: String): String =
        answer.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")

    private fun pbkdf2(chars: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(chars, salt, ITERATIONS, KEY_LENGTH_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance(ALGORITHM)
            factory.generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun bytesToHex(bytes: ByteArray): String = buildString(bytes.size * 2) {
        for (b in bytes) {
            append(String.format(Locale.US, "%02x", b))
        }
    }

    private fun hexToBytes(hex: String): ByteArray {
        require(hex.length % 2 == 0) { "Invalid hex length" }
        val result = ByteArray(hex.length / 2)
        for (i in result.indices) {
            result[i] = hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
        return result
    }
}

package com.threatnexus.app.core.security

import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * PBKDF2-HMAC-SHA256 password hashing. Used only for the on-device account vault.
 * Passwords are never stored, logged, or included in exports.
 */
object PasswordHasher {
    const val ITERATIONS = 120_000
    private const val KEY_LENGTH = 256

    data class StoredPassword(
        val hashBase64: String,
        val saltBase64: String,
        val iterations: Int,
    )

    fun create(password: CharArray): StoredPassword {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = derive(password, salt, ITERATIONS)
        return StoredPassword(
            hashBase64 = Base64.getEncoder().encodeToString(hash),
            saltBase64 = Base64.getEncoder().encodeToString(salt),
            iterations = ITERATIONS,
        )
    }

    fun verify(password: CharArray, stored: StoredPassword): Boolean {
        val salt = Base64.getDecoder().decode(stored.saltBase64)
        val computed = derive(password, salt, stored.iterations)
        val expected = Base64.getDecoder().decode(stored.hashBase64)
        return constantTimeEquals(computed, expected)
    }

    private fun derive(password: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(password, salt, iterations, KEY_LENGTH)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun constantTimeEquals(a: ByteArray, b: ByteArray): Boolean {
        if (a.size != b.size) return false
        var diff = 0
        for (i in a.indices) diff = diff or (a[i].toInt() xor b[i].toInt())
        return diff == 0
    }
}

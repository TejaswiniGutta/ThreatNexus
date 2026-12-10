package com.threatnexus.app.core.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.Locale
import java.util.concurrent.TimeUnit

data class AuthValidation(val valid: Boolean, val message: String? = null)

enum class OtpChannel { EMAIL, SMS }

data class OtpTarget(val channel: OtpChannel, val destination: String)

data class OtpDestinationValidation(
    val target: OtpTarget? = null,
    val message: String? = null,
)

object AuthPolicy {
    const val MAX_FAILED_ATTEMPTS = 5
    val LOCKOUT_MS = TimeUnit.MINUTES.toMillis(1)
    val SESSION_IDLE_MS = TimeUnit.MINUTES.toMillis(60)
    val SESSION_ABSOLUTE_MS = TimeUnit.HOURS.toMillis(24)
    const val MIN_PASSWORD_LENGTH = 12
    const val MAX_PASSWORD_LENGTH = 128

    fun normalizeEmail(raw: String): String = raw.trim().lowercase(Locale.US)

    fun validateEmail(raw: String): AuthValidation {
        val email = normalizeEmail(raw)
        if (email.isEmpty()) return AuthValidation(false, "Email is required.")
        if (email.length > 254) return AuthValidation(false, "Email is too long.")
        if (!Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$").matches(email)) {
            return AuthValidation(false, "Enter a valid email address.")
        }
        return AuthValidation(true)
    }

    fun validateRegistrationPassword(password: CharArray, email: String): AuthValidation {
        if (password.size < MIN_PASSWORD_LENGTH) {
            return AuthValidation(false, "Use at least $MIN_PASSWORD_LENGTH characters.")
        }
        if (password.size > MAX_PASSWORD_LENGTH) {
            return AuthValidation(false, "Password is too long.")
        }
        val value = String(password)
        if (value.equals(email, ignoreCase = true)) {
            return AuthValidation(false, "Password must not match your email.")
        }
        if (value.lowercase(Locale.US) in COMMON_PASSWORDS) {
            return AuthValidation(false, "This password is too common. Choose a unique passphrase.")
        }
        return AuthValidation(true)
    }

    /**
     * Accepts either an email address or an international phone number
     * (E.164-style, e.g. +14155550123). The returned destination is normalized
     * so the same value can be sent to the OTP service and used for verification.
     */
    fun validateOtpDestination(raw: String): OtpDestinationValidation {
        val value = raw.trim()
        if (value.isEmpty()) {
            return OtpDestinationValidation(message = "Enter your email address or phone number.")
        }
        if (value.contains('@')) {
            val email = normalizeEmail(value)
            val result = validateEmail(email)
            return if (result.valid) {
                OtpDestinationValidation(target = OtpTarget(OtpChannel.EMAIL, email))
            } else {
                OtpDestinationValidation(message = result.message)
            }
        }
        val phone = normalizePhone(value)
        if (!phone.startsWith("+")) {
            return OtpDestinationValidation(message = "Enter a phone number in international format, for example +14155550123.")
        }
        val digits = phone.removePrefix("+")
        if (digits.length !in 7..15 || digits.firstOrNull() == '0') {
            return OtpDestinationValidation(message = "Enter a valid phone number with 7-15 digits, including the country code.")
        }
        return OtpDestinationValidation(target = OtpTarget(OtpChannel.SMS, phone))
    }

    fun normalizePhone(raw: String): String {
        val trimmed = raw.trim()
        val digits = trimmed.filter { it.isDigit() }
        return if (trimmed.startsWith("+")) "+$digits" else digits
    }

    fun validateDisplayName(raw: String): AuthValidation {
        val name = raw.trim()
        if (name.length !in 2..60) return AuthValidation(false, "Display name must be 2-60 characters.")
        if (name.any { it.isISOControl() }) return AuthValidation(false, "Display name contains invalid characters.")
        return AuthValidation(true)
    }

    fun isSessionValid(now: Long, createdAt: Long, lastSeenAt: Long): Boolean {
        if (now < createdAt || now - createdAt > SESSION_ABSOLUTE_MS) return false
        if (now - lastSeenAt > SESSION_IDLE_MS) return false
        return true
    }

    fun newSessionToken(): String {
        val bytes = ByteArray(32).also { SecureRandom().nextBytes(it) }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    fun hashToken(token: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(token.toByteArray(Charsets.UTF_8))
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
    }

    private val COMMON_PASSWORDS = setOf(
        "password123", "123456789012", "qwertyuiop12", "letmein12345",
        "passwordpassword", "administrator", "welcome12345",
    )
}

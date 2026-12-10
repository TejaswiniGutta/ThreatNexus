package com.threatnexus.app.core.security

import java.net.URI

object PrivacyRedactor {
    private val email = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
    private val digits = Regex("\\b\\d{6,}\\b")
    private val url = Regex("(https?://|www\\.)[^\\s]+", RegexOption.IGNORE_CASE)

    fun messagePreview(raw: String, maxChars: Int = 140): String {
        val redacted = raw
            .replace(url, "[link]")
            .replace(email, "[email]")
            .replace(digits, "[number]")
            .replace(Regex("\\s+"), " ")
            .trim()
        return if (redacted.length <= maxChars) redacted else redacted.take(maxChars).trimEnd() + "…"
    }

    fun urlPreview(raw: String, maxChars: Int = 160): String {
        val trimmed = raw.trim()
        val parsed = runCatching { URI(if (trimmed.startsWith("http", true)) trimmed else "https://$trimmed") }.getOrNull()
        val safe = if (parsed?.host != null) {
            val scheme = if (parsed.scheme == "http") "http" else "https"
            buildString {
                append(scheme).append("://").append(parsed.host)
                val path = parsed.path.orEmpty()
                if (path.isNotEmpty() && path != "/") append(path.take(60))
            }
        } else {
            trimmed.take(maxChars)
        }
        return if (safe.length <= maxChars) safe else safe.take(maxChars) + "…"
    }

    fun sha256Hex(value: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}

package com.threatnexus.app.core.security

import java.util.Locale

object EvidencePolicy {
    const val MAX_SIZE_BYTES = 5L * 1024L * 1024L

    private val allowed = mapOf(
        "image/jpeg" to setOf("jpg", "jpeg"),
        "image/png" to setOf("png"),
        "image/webp" to setOf("webp"),
        "application/pdf" to setOf("pdf"),
        "text/plain" to setOf("txt", "log"),
    )

    data class Decision(val accepted: Boolean, val reason: String? = null)

    fun validate(fileName: String, mimeType: String?, sizeBytes: Long): Decision {
        if (fileName.isBlank()) return Decision(false, "File name is missing.")
        if (sizeBytes <= 0) return Decision(false, "File is empty.")
        if (sizeBytes > MAX_SIZE_BYTES) return Decision(false, "Evidence must be 5 MB or smaller.")
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
        if (ext.isEmpty()) return Decision(false, "File extension is required.")
        val normalizedMime = mimeType?.lowercase(Locale.US) ?: "application/octet-stream"
        val expectedExtensions = allowed[normalizedMime]
            ?: return Decision(false, "Unsupported file type. Use JPEG, PNG, WebP, PDF, TXT, or LOG.")
        if (ext !in expectedExtensions) {
            return Decision(false, "File extension does not match the allowed type.")
        }
        if (ext in setOf("apk", "exe", "html", "htm", "svg", "js", "bat", "cmd", "scr", "msi")) {
            return Decision(false, "Executable or active content is not accepted as evidence.")
        }
        return Decision(true)
    }

    fun safeExtension(fileName: String): String {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
        return if (ext.matches(Regex("[a-z0-9]{1,5}"))) ext else "bin"
    }
}

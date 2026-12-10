package com.threatnexus.app.core.security

import java.util.Locale

data class PasswordResult(
    val score: Int,
    val strengthLabel: String,
    val feedback: List<String>,
    val suggestions: List<String>,
)

object PasswordChecker {
    private val common = setOf("password", "123456", "12345678", "qwerty", "abc123", "monkey", "letmein", "dragon", "111111", "baseball", "iloveyou", "trustno1", "sunshine", "master", "123123", "welcome", "shadow", "ashley", "football", "jesus", "michael", "ninja", "mustang", "password1")

    fun check(input: String): PasswordResult {
        if (input.isEmpty()) {
            return PasswordResult(0, "Empty", listOf("Enter a password to evaluate."), listOf("Use at least 12-16 characters with a mix of types."))
        }
        var score = 0
        val feedback = mutableListOf<String>()
        val suggestions = mutableListOf<String>()
        if (input.length >= 12) score += 25 else if (input.length >= 8) { score += 10; suggestions.add("Increase length to 12+ characters.") } else { score += 0; suggestions.add("Use at least 12 characters.") }
        if (input.length >= 20) score += 10 else if (input.length >= 16) score += 5
        if (input.any { it.isUpperCase() }) score += 15 else suggestions.add("Add uppercase letters.")
        if (input.any { it.isLowerCase() }) score += 15 else suggestions.add("Add lowercase letters.")
        if (input.any { it.isDigit() }) score += 15 else suggestions.add("Add numbers.")
        if (input.any { !it.isLetterOrDigit() }) score += 20 else suggestions.add("Add symbols (e.g., !@#$).")
        val lower = input.lowercase(Locale.US)
        val commonBase = common.any { lower.startsWith(it) && lower.length <= it.length + 6 }
        if (common.contains(lower) || commonBase) { score = (score * 0.3).toInt(); feedback.add("This is a very common password pattern."); suggestions.add("Avoid dictionary/common passwords entirely.") }
        if (Regex("(.)\\1{2,}").containsMatchIn(input)) { score -= 10; feedback.add("Repeating characters reduce strength."); }
        if (Regex("(012|123|234|345|456|567|678|789|abc|bcd|qwe|asd|zxc)").containsMatchIn(lower)) { score -= 10; feedback.add("Sequential patterns are predictable."); }
        if (score < 0) score = 0
        if (score > 100) score = 100
        val label = when {
            score >= 85 -> "Strong"
            score >= 70 -> "Good"
            score >= 50 -> "Moderate"
            score >= 30 -> "Weak"
            else -> "Very weak"
        }
        if (feedback.isEmpty()) feedback.add("No obvious local patterns detected.")
        feedback.add("Note: This is a local heuristic estimate, not a guarantee of safety. Never reuse passwords.")
        return PasswordResult(score, label, feedback.distinct(), suggestions.distinct())
    }
}

package com.threatnexus.app.core.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PasswordCheckerTest {
    @Test
    fun `empty password gives guidance`() {
        val result = PasswordChecker.check("")
        assertEquals(0, result.score)
        assertEquals("Empty", result.strengthLabel)
        assertTrue(result.suggestions.isNotEmpty())
    }

    @Test
    fun `very short password is weak`() {
        val result = PasswordChecker.check("abc123")
        assertTrue(result.score < 50)
        assertTrue(result.strengthLabel == "Very weak" || result.strengthLabel == "Weak")
        assertTrue(result.suggestions.any { it.contains("12") })
    }

    @Test
    fun `common password is heavily penalized`() {
        val result = PasswordChecker.check("Password123")
        assertTrue(result.score <= 30)
        assertTrue(result.feedback.any { it.contains("common") })
        assertTrue(result.suggestions.any { it.contains("Avoid") })
    }

    @Test
    fun `strong passphrase scores well`() {
        val result = PasswordChecker.check("correct-horse-battery-staple-42!")
        assertTrue(result.score >= 85)
        assertEquals("Strong", result.strengthLabel)
        assertTrue(result.feedback.any { it.contains("heuristic") })
    }

    @Test
    fun `sequences and repeats reduce score`() {
        val weakSeq = PasswordChecker.check("Abcdef123456!")
        val repeating = PasswordChecker.check("Abcdef111111!")
        assertTrue(weakSeq.feedback.any { it.contains("predictable") } || weakSeq.score < 90)
        assertTrue(repeating.feedback.any { it.contains("Repeating") })
    }

    @Test
    fun `feedback is distinct and note is present`() {
        val result = PasswordChecker.check("Tr0ub4dor&3xtraLong!")
        assertEquals(result.feedback.size, result.feedback.distinct().size)
        assertEquals(result.suggestions.size, result.suggestions.distinct().size)
        assertTrue(result.feedback.any { it.contains("guarantee") })
    }

    @Test
    fun `all character classes increase score`() {
        val mixed = PasswordChecker.check("Aa1!Bb2@Cc3#Dd4$")
        assertTrue(mixed.score >= 85)
    }
}

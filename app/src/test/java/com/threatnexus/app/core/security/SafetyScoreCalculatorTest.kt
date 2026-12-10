package com.threatnexus.app.core.security

import com.threatnexus.app.domain.model.ControlStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SafetyScoreCalculatorTest {
    @Test
    fun `empty state returns no score with coverage zero`() {
        val score = SafetyScoreCalculator.calculate(emptyMap())
        assertNull(score.total)
        assertEquals(0, score.coverage)
        assertEquals(SafetyScoreCalculator.FORMULA_VERSION, score.formulaVersion)
        assertTrue(score.provisional)
        assertTrue(score.explanation.contains("provisional", ignoreCase = true))
    }

    @Test
    fun `only checklist items assessed`() {
        val controls = mapOf(
            "password_manager" to ControlStatus.YES,
            "unique_passwords" to ControlStatus.YES,
            "mfa" to ControlStatus.NO,
            "screen_lock" to ControlStatus.YES,
            "os_updates" to ControlStatus.YES,
            "backups" to ControlStatus.NO,
            "app_permissions" to ControlStatus.YES,
            "privacy_settings" to ControlStatus.UNKNOWN,
        )
        val score = SafetyScoreCalculator.calculate(controls)
        assertTrue(score.total != null)
        assertEquals(100, score.coverage)
        assertEquals(75, score.categories.first { it.key == "credentials" }.score) // 3/4 yes
        assertEquals(67, score.categories.first { it.key == "hygiene" }.score) // 2/3 assessed
        assertEquals(2, score.categories.size)
        assertFalse(score.categories.any { it.key == "phishing" })
        assertFalse(score.categories.any { it.key == "awareness" })
    }

    @Test
    fun `unknown controls are excluded from category calculation`() {
        val controls = mapOf(
            "password_manager" to ControlStatus.YES,
            "unique_passwords" to ControlStatus.UNKNOWN,
            "mfa" to ControlStatus.UNKNOWN,
            "screen_lock" to ControlStatus.UNKNOWN,
        )
        val score = SafetyScoreCalculator.calculate(controls)
        val cred = score.categories.first { it.key == "credentials" }
        assertTrue(cred.assessed)
        assertEquals(100, cred.score) // 1 of 1 assessed
        assertTrue(cred.evidence.contains("unknown"))
        assertEquals(SafetyScoreCalculator.CREDENTIAL_WEIGHT, score.coverage)
    }

    @Test
    fun `partial assessment renormalizes over assessed weights`() {
        val controls = mapOf(
            "password_manager" to ControlStatus.YES,
            "unique_passwords" to ControlStatus.NO,
            "mfa" to ControlStatus.NO,
            "screen_lock" to ControlStatus.NO,
        )
        val score = SafetyScoreCalculator.calculate(controls)
        assertEquals(25, score.total) // credentials only: 1/4 yes
        assertEquals(SafetyScoreCalculator.CREDENTIAL_WEIGHT, score.coverage)
        assertEquals("TN-CSS-2.0-checklist-provisional", score.formulaVersion)
    }

    @Test
    fun `normalizeStatus defaults to UNKNOWN`() {
        assertEquals(ControlStatus.UNKNOWN, SafetyScoreCalculator.normalizeStatus(null))
        assertEquals(ControlStatus.YES, SafetyScoreCalculator.normalizeStatus("yes"))
        assertEquals(ControlStatus.NO, SafetyScoreCalculator.normalizeStatus("NO"))
    }
}

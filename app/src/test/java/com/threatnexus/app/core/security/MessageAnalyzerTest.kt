package com.threatnexus.app.core.security

import com.threatnexus.app.domain.model.RiskLevel
import com.threatnexus.app.domain.model.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageAnalyzerTest {
    @Test
    fun `blank message is inconclusive`() {
        val result = MessageAnalyzer.analyze("  ")
        assertEquals(Verdict.UNKNOWN, result.verdict)
        assertEquals(RiskLevel.LOW, result.riskLevel)
        assertTrue(result.findings.any { it.indicator == "Empty input" })
    }

    @Test
    fun `benign message has no findings`() {
        val result = MessageAnalyzer.analyze("Lunch tomorrow at noon?")
        assertEquals(Verdict.SAFE, result.verdict)
        assertTrue(result.findings.isEmpty())
    }

    @Test
    fun `classic gift card phishing is malicious`() {
        val result = MessageAnalyzer.analyze(
            "URGENT: your account is suspended. Verify your password now or pay by gift card. " +
                "https://bit.ly/claim",
        )
        assertEquals(Verdict.MALICIOUS, result.verdict)
        assertEquals(RiskLevel.HIGH, result.riskLevel)
        assertTrue(result.findings.any { it.category == "credential-harvest" })
        assertTrue(result.findings.any { it.category == "payment-scam" })
        assertTrue(result.findings.any { it.category == "social-engineering" })
        assertTrue(result.limitations.contains("No ML", ignoreCase = true))
    }

    @Test
    fun `credential request without a link is still noted`() {
        val result = MessageAnalyzer.analyze("Please reply with your OTP and PIN so we can verify you.")
        assertTrue(result.findings.any { it.indicator.contains("without obvious link") })
        assertNotEqualsSafe(result)
    }

    @Test
    fun `lowercase matching is case insensitive`() {
        val result = MessageAnalyzer.analyze("FINAL NOTICE: wire transfer required immediately.")
        assertTrue(result.findings.any { it.indicator.contains("Urgency") })
        assertTrue(result.findings.any { it.category == "payment-scam" })
    }

    @Test
    fun `analysis of embedded links is passive and labelled`() {
        val result = MessageAnalyzer.analyze("See http://192.168.1.1/login for details")
        val link = result.findings.firstOrNull { it.category == "link" }
        assertTrue(link != null && link.detail.contains("Link analysis"))
    }

    private fun assertNotEqualsSafe(result: com.threatnexus.app.domain.model.AnalysisResult) {
        assertFalse(result.verdict == Verdict.SAFE)
    }
}

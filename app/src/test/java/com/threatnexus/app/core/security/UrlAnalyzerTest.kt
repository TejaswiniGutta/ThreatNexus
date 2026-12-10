package com.threatnexus.app.core.security

import com.threatnexus.app.domain.model.IndicatorSeverity
import com.threatnexus.app.domain.model.RiskLevel
import com.threatnexus.app.domain.model.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlAnalyzerTest {
    @Test
    fun `ordinary https url has no findings`() {
        val result = UrlAnalyzer.analyze("https://www.example.com/help")
        assertEquals(Verdict.SAFE, result.verdict)
        assertEquals(RiskLevel.LOW, result.riskLevel)
        assertTrue(result.findings.isEmpty())
        assertEquals("not_configured", result.threatIntelStatus)
    }

    @Test
    fun `scheme is assumed for a bare host`() {
        val result = UrlAnalyzer.analyze("example.com")
        assertEquals(Verdict.SAFE, result.verdict)
    }

    @Test
    fun `url shortener is flagged but not claimed as proof`() {
        val result = UrlAnalyzer.analyze("https://bit.ly/abc123")
        assertEquals(Verdict.SUSPICIOUS, result.verdict)
        assertTrue(result.findings.any { it.indicator == "URL shortener" })
        assertTrue(result.limitations.contains("no network", ignoreCase = true))
    }

    @Test
    fun `private ip host with credential path is suspicious`() {
        val result = UrlAnalyzer.analyze("http://192.168.55.44/login.php")
        assertEquals(Verdict.SUSPICIOUS, result.verdict)
        assertTrue(result.findings.any { it.indicator.contains("IP address") })
        assertTrue(result.findings.any { it.indicator.contains("Phishing keyword") })
    }

    @Test
    fun `loopback host is flagged as reserved`() {
        val result = UrlAnalyzer.analyze("http://127.0.0.1/")
        assertTrue(result.findings.any { it.indicator.contains("reserved range") })
        assertEquals(IndicatorSeverity.HIGH, result.findings.first { it.indicator.contains("reserved range") }.severity)
    }

    @Test
    fun `domain containing numeric labels is not treated as an ip`() {
        val result = UrlAnalyzer.analyze("https://123.456.example.com/")
        assertFalse(result.findings.any { it.indicator.contains("IP address") })
        assertEquals(Verdict.SAFE, result.verdict)
    }

    @Test
    fun `deep subdomain is a low severity structural signal`() {
        val result = UrlAnalyzer.analyze("https://a.b.c.d.example.com/")
        assertTrue(result.findings.any { it.indicator == "Deep subdomain" })
        assertEquals(Verdict.SAFE, result.verdict)
    }

    @Test
    fun `script scheme is rejected before any analysis`() {
        val result = UrlAnalyzer.analyze("javascript:alert(1)")
        assertEquals(Verdict.SUSPICIOUS, result.verdict)
        assertTrue(result.findings.any { it.category == "validation" })
    }

    @Test
    fun `blank input is rejected`() {
        val result = UrlAnalyzer.analyze("   ")
        assertEquals(Verdict.SUSPICIOUS, result.verdict)
        assertTrue(result.findings.any { it.category == "validation" })
    }

    @Test
    fun `embedded data token in query is flagged`() {
        val result = UrlAnalyzer.analyze("https://example.com/go?next=javascript:alert(1)")
        assertTrue(result.findings.any { it.category == "encoding" })
    }

    @Test
    fun `analysis does not perform dns resolution for public hosts`() {
        // If this performed DNS, it would be environment-dependent and could block.
        val result = UrlAnalyzer.analyze("https://this-host-should-not-exist.invalid/")
        assertFalse(result.findings.any { it.indicator.contains("IP address") })
    }
}

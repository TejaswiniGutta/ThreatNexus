package com.threatnexus.app.core.security

import com.threatnexus.app.domain.model.AnalysisResult
import com.threatnexus.app.domain.model.IndicatorSeverity
import com.threatnexus.app.domain.model.Incident
import com.threatnexus.app.domain.model.IncidentCategory
import com.threatnexus.app.domain.model.IncidentSeverity
import com.threatnexus.app.domain.model.IncidentStatus
import com.threatnexus.app.domain.model.ReportData
import com.threatnexus.app.domain.model.RiskLevel
import com.threatnexus.app.domain.model.ScanFinding
import com.threatnexus.app.domain.model.ScanRecord
import com.threatnexus.app.domain.model.ScanType
import com.threatnexus.app.domain.model.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportFormatterTest {
    @Test
    fun `csv sanitizes formula injection`() {
        val report = ReportData(
            reportId = "r-1",
            generatedAt = 0L,
            userEmail = "=cmd|'/c calc'!A0@example.com",
            scans = listOf(
                ScanRecord(
                    scanId = "s-1",
                    type = ScanType.URL,
                    inputPreview = "+http://evil.example.com",
                    verdict = Verdict.SUSPICIOUS,
                    riskLevel = RiskLevel.HIGH,
                    explanation = "@malicious",
                    findings = listOf(ScanFinding("-payload", "test", IndicatorSeverity.HIGH, "\ttab\r\nline")),
                    createdAt = 0L,
                ),
            ),
            incidents = emptyList(),
            score = null,
        )
        val csv = ReportFormatter.csv(report)
        // formula-injection guard
        assertTrue(csv.contains("'=cmd"))
        assertTrue(csv.contains("'+" ) || csv.contains("'+http"))
        assertTrue(csv.contains("'@malicious"))
        assertTrue(csv.contains("'-payload"))
        assertTrue(csv.contains("report contains no passwords", ignoreCase = true))
    }

    @Test
    fun `csv escapes quotes`() {
        val cell = ReportFormatter.csvCell("say \"hello\"")
        assertEquals("\"say \"\"hello\"\"\"", cell)
    }

    @Test
    fun `html escapes dangerous content and states limitations`() {
        val report = ReportData(
            reportId = "<script>alert(1)</script>",
            generatedAt = 0L,
            userEmail = "x@example.com",
            scans = emptyList(),
            incidents = listOf(
                Incident("i-1", "<b>phish</b>", IncidentCategory.PHISHING, IncidentSeverity.HIGH, IncidentStatus.OPEN, "<img src=x>", "Do not click", 0L, 0L),
            ),
            score = null,
        )
        val html = ReportFormatter.html(report)
        assertFalse(html.contains("<script>"))
        assertTrue(html.contains("&lt;script&gt;"))
        assertTrue(html.contains("&lt;b&gt;phish&lt;/b&gt;"))
        assertTrue(html.contains("heuristic findings are not confirmed", ignoreCase = true))
        assertTrue(html.contains("formula is provisional", ignoreCase = true))
        assertTrue(html.contains("no passwords", ignoreCase = true))
    }

    @Test
    fun `recommendations include actions for findings`() {
        val report = ReportData(
            reportId = "r-1",
            generatedAt = 0L,
            userEmail = "x@example.com",
            scans = listOf(
                ScanRecord("s-1", ScanType.MESSAGE, "x", Verdict.MALICIOUS, RiskLevel.HIGH, "bad", emptyList(), 0L),
            ),
            incidents = listOf(
                Incident("i-1", "t", IncidentCategory.PHISHING, IncidentSeverity.HIGH, IncidentStatus.OPEN, "d", "r", 0L, 0L),
            ),
            score = null,
        )
        val recs = ReportFormatter.recommendations(report)
        assertTrue(recs.any { it.contains("malicious", ignoreCase = true) })
        assertTrue(recs.any { it.contains("Open incidents", ignoreCase = true) || it.contains("triage", ignoreCase = true) })
    }

    @Test
    fun `analysis result to scan context is preserved`() {
        val res = AnalysisResult(
            Verdict.SUSPICIOUS,
            RiskLevel.MEDIUM,
            65,
            "test",
            listOf(ScanFinding("x", "c", IndicatorSeverity.MEDIUM, "d")),
            "l",
            "ThreatNexusHeuristic",
            "1.0.0",
            "not_configured",
        )
        assertEquals("ThreatNexusHeuristic", res.engineName)
        assertEquals("not_configured", res.threatIntelStatus)
    }
}

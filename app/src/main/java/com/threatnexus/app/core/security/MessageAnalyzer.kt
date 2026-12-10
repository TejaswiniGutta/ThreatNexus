package com.threatnexus.app.core.security

import com.threatnexus.app.domain.model.AnalysisResult
import com.threatnexus.app.domain.model.IndicatorSeverity
import com.threatnexus.app.domain.model.RiskLevel
import com.threatnexus.app.domain.model.ScanFinding
import com.threatnexus.app.domain.model.Verdict
import java.net.URI
import java.util.Locale

object MessageAnalyzer {
    private val urgency = listOf("urgent", "immediately", "act now", "expires", "final notice", "suspended", "locked")
    private val creds = listOf("password", "pin", "otp", "2fa", "ssn", "social security", "bank details", "cvv", "card number")
    private val payment = listOf("gift card", "crypto", "bitcoin", "wire transfer", "venmo", "zelle", "paypal.*verify")
    private val impersonation = listOf("irs", "police", "customs", "delivery", "fedex", "ups", "amazon", "microsoft", "apple", "netflix", "google", "your bank")
    private val threats = listOf("arrest", "fine", "lawsuit", "prosecuted")

    fun analyze(raw: String): AnalysisResult {
        val findings = mutableListOf<ScanFinding>()
        val text = raw.lowercase(Locale.US)
        if (raw.isBlank()) {
            findings.add(ScanFinding("Empty input", "validation", IndicatorSeverity.LOW, "Paste a suspicious message to analyze."))
            return AnalysisResult(Verdict.UNKNOWN, RiskLevel.LOW, 10, "No content provided.", findings, "Rule-based heuristics only.", "ThreatNexusHeuristic", "1.0.0", "not_configured")
        }
        urgency.filter { text.contains(it) }.forEach { findings.add(ScanFinding("Urgency tactic: $it", "social-engineering", IndicatorSeverity.MEDIUM, "Pressure to act quickly reduces scrutiny.")) }
        creds.filter { text.contains(it) }.forEach { findings.add(ScanFinding("Credential request: $it", "credential-harvest", IndicatorSeverity.HIGH, "Legitimate orgs rarely ask for secrets by SMS/email/text.")) }
        payment.filter { text.contains(it) }.forEach { findings.add(ScanFinding("Unusual payment method", "payment-scam", IndicatorSeverity.HIGH, "Gift cards/crypto/wire are common in scams.")) }
        impersonation.filter { text.contains(it) }.forEach { findings.add(ScanFinding("Brand impersonation: $it", "impersonation", IndicatorSeverity.MEDIUM, "Verify via official site/app, not the message.")) }
        threats.filter { text.contains(it) }.forEach { findings.add(ScanFinding("Threat language: $it", "coercion", IndicatorSeverity.HIGH, "Scammers use fear to bypass caution.")) }
        
        val urlPattern = Regex("(https?://[^\\s]+|www\\.[^\\s]+)", RegexOption.IGNORE_CASE)
        val urls = urlPattern.findAll(raw).map { it.value }.toList()
        urls.forEach { url ->
            val res = UrlAnalyzer.analyze(url)
            if (res.verdict != Verdict.SAFE) {
                val severity = if (res.verdict == Verdict.MALICIOUS) IndicatorSeverity.HIGH else IndicatorSeverity.MEDIUM
                findings.add(
                    ScanFinding(
                        indicator = "Suspicious link in message",
                        category = "link",
                        severity = severity,
                        detail = "Link analysis: ${res.verdict.displayName} (${res.riskLevel.name})",
                    ),
                )
            }
        }
        if (urls.isEmpty() && (creds.any { text.contains(it) } || payment.any { text.contains(it) })) {
            findings.add(ScanFinding("Credential/payment lure without obvious link", "social-engineering", IndicatorSeverity.MEDIUM, "Some scams ask to call/reply with details."))
        }

        val high = findings.count { it.severity == IndicatorSeverity.HIGH || it.severity == IndicatorSeverity.CRITICAL }
        val med = findings.count { it.severity == IndicatorSeverity.MEDIUM }
        val verdict = when {
            high >= 2 -> Verdict.MALICIOUS
            high >= 1 || med >= 4 -> Verdict.SUSPICIOUS
            med >= 2 -> Verdict.SUSPICIOUS
            med == 1 -> Verdict.SUSPICIOUS
            else -> Verdict.SAFE
        }
        val riskLevel = when (verdict) { Verdict.MALICIOUS -> RiskLevel.HIGH; Verdict.SUSPICIOUS -> if (high >= 1) RiskLevel.HIGH else RiskLevel.MEDIUM; Verdict.SAFE -> RiskLevel.LOW; Verdict.UNKNOWN -> RiskLevel.MEDIUM }
        val riskScore = when (verdict) { Verdict.MALICIOUS -> 85; Verdict.SUSPICIOUS -> 65; Verdict.SAFE -> 15; Verdict.UNKNOWN -> 40 }
        val explanation = when (verdict) {
            Verdict.SAFE -> "Few phishing indicators found. Still verify unexpected messages independently."
            Verdict.SUSPICIOUS -> "Common scam tactics present. Do not click links, share credentials, pay, or call numbers in the message. Verify through official channels."
            Verdict.MALICIOUS -> "Multiple high-risk indicators suggest a phishing/scam message. Do not interact; report and delete."
            Verdict.UNKNOWN -> "Inconclusive."
        }
        return AnalysisResult(
            verdict = verdict,
            riskLevel = riskLevel,
            riskScore = riskScore,
            explanation = explanation,
            findings = findings.distinctBy { it.indicator },
            limitations = "Rule-based heuristics only. No ML model is used/claimed here. No automatic replies/clicks/actions performed. Privacy: analysis runs on-device by default.",
            engineName = "ThreatNexusHeuristic",
            engineVersion = "1.0.0",
            threatIntelStatus = "not_configured",
        )
    }
}

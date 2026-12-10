package com.threatnexus.app.core.security

import com.threatnexus.app.domain.model.AnalysisResult
import com.threatnexus.app.domain.model.IndicatorSeverity
import com.threatnexus.app.domain.model.RiskLevel
import com.threatnexus.app.domain.model.ScanFinding
import com.threatnexus.app.domain.model.ScanType
import com.threatnexus.app.domain.model.Verdict
import java.net.IDN
import java.net.URI
import java.net.URISyntaxException

object UrlAnalyzer {
    private val SUSPICIOUS_TLDS = setOf("zip", "click", "top", "xyz", "pw", "cc", "buzz", "work", "gq", "tk", "ml", "cf", "ga")
    private val IPV4 = Regex("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$")
    private val PHISHING_KEYWORDS = listOf("login", "signin", "verify", "secure", "account", "update", "password", "banking", "billing", "auth", "sso", "mfa")
    private val SHORTENERS = setOf("bit.ly", "tinyurl.com", "t.co", "goo.gl", "ow.ly", "is.gd", "rb.gy", "rebrand.ly")

    fun analyze(rawUrl: String): AnalysisResult {
        val findings = mutableListOf<ScanFinding>()
        val normalized = normalize(rawUrl) ?: run {
            findings.add(
                ScanFinding("Invalid URL", "validation", IndicatorSeverity.HIGH, "The input could not be parsed as a well-formed URL. Only http/https are evaluated.")
            )
            return AnalysisResult(
                verdict = Verdict.SUSPICIOUS,
                riskLevel = RiskLevel.MEDIUM,
                riskScore = 55,
                explanation = "Heuristic analysis only; no external network fetch was performed. Input normalization failed.",
                findings = findings,
                limitations = "Passive heuristic only. No third-party threat intelligence was queried because none is configured.",
                engineName = "ThreatNexusHeuristic",
                engineVersion = "1.0.0",
                threatIntelStatus = "not_configured",
            )
        }

        val uri = runCatching { URI(normalized) }.getOrNull() ?: return invalid(findings)
        if (uri.scheme !in setOf("http", "https")) {
            findings.add(ScanFinding("Non-HTTP(S) scheme", "scheme", IndicatorSeverity.HIGH, "Only http and https are analyzed. Other schemes are not safe to open from this tool."))
        }
        val host = uri.host?.lowercase() ?: return invalid(findings)
        val asciiHost = runCatching { IDN.toASCII(host) }.getOrDefault(host)
        
        if (host.any { it.code > 127 } || host.contains('\u00ad')) {
            findings.add(ScanFinding("Unicode/IDN lookalike", "homograph", IndicatorSeverity.HIGH, "Internationalized characters can be used for lookalikes; ASCII punycode shown."))
        }
        if (SHORTENERS.contains(asciiHost)) {
            findings.add(ScanFinding("URL shortener", "redirect-risk", IndicatorSeverity.MEDIUM, "Shorteners obfuscate the final destination; this tool does not follow redirects."))
        }
        val tld = asciiHost.substringAfterLast('.', "")
        if (tld in SUSPICIOUS_TLDS) {
            findings.add(ScanFinding("Uncommon TLD", "tld", IndicatorSeverity.MEDIUM, "Some TLDs are disproportionately used in campaigns; not inherently malicious."))
        }
        if (asciiHost.count { it == '-' } >= 4) {
            findings.add(ScanFinding("Excessive hyphens", "structure", IndicatorSeverity.LOW, "Long hyphenated hostnames can be used for spoofing."))
        }
        if (isIpLiteral(asciiHost) || isPrivateOrReserved(asciiHost)) {
            findings.add(ScanFinding("IP address host or reserved range", "network", IndicatorSeverity.HIGH, "Direct IPs are uncommon for legitimate services and may be suspicious."))
        }
        if (uri.query?.contains("data:") == true || uri.query?.contains("javascript:") == true) {
            findings.add(ScanFinding("Dangerous tokens in query", "encoding", IndicatorSeverity.HIGH, "Embedded script/data tokens are suspicious."))
        }
        val pathLower = (uri.path ?: "").lowercase()
        for (kw in PHISHING_KEYWORDS) {
            if (pathLower.contains(kw)) {
                findings.add(ScanFinding("Phishing keyword: $kw", "content-pattern", IndicatorSeverity.MEDIUM, "Common in credential-theft lures; context matters."))
                break
            }
        }
        if (asciiHost.split('.').size > 4) {
            findings.add(ScanFinding("Deep subdomain", "structure", IndicatorSeverity.LOW, "Excessive subdomains can mimic trusted brands."))
        }
        if ((uri.rawQuery?.length ?: 0) > 200 || (uri.rawFragment?.length ?: 0) > 100) {
            findings.add(ScanFinding("Unusually long query/fragment", "obfuscation", IndicatorSeverity.LOW, "Long parameters can be used for tracking/obfuscation."))
        }

        val high = findings.count { it.severity == IndicatorSeverity.HIGH || it.severity == IndicatorSeverity.CRITICAL }
        val med = findings.count { it.severity == IndicatorSeverity.MEDIUM }
        val verdict = when {
            high >= 2 -> Verdict.MALICIOUS
            high >= 1 || med >= 3 -> Verdict.SUSPICIOUS
            med >= 1 -> Verdict.SUSPICIOUS
            else -> Verdict.SAFE
        }
        val riskLevel = when (verdict) {
            Verdict.MALICIOUS -> RiskLevel.HIGH
            Verdict.SUSPICIOUS -> if (high >= 1) RiskLevel.HIGH else RiskLevel.MEDIUM
            Verdict.SAFE -> RiskLevel.LOW
            Verdict.UNKNOWN -> RiskLevel.MEDIUM
        }
        val riskScore = when (verdict) {
            Verdict.MALICIOUS -> 85
            Verdict.SUSPICIOUS -> 65
            Verdict.SAFE -> 15
            Verdict.UNKNOWN -> 40
        }
        val explanation = when (verdict) {
            Verdict.SAFE -> "No obvious phishing/obfuscation indicators found by passive heuristics. This is not a guarantee of safety."
            Verdict.SUSPICIOUS -> "Multiple suspicious indicators detected. Do not enter credentials, download files, or pay. Verify independently."
            Verdict.MALICIOUS -> "Strong indicators of potential credential-theft/phishing. Do not interact with this URL. Treat as high risk until proven otherwise."
            Verdict.UNKNOWN -> "Inconclusive based on available information."
        }
        return AnalysisResult(
            verdict = verdict,
            riskLevel = riskLevel,
            riskScore = riskScore,
            explanation = explanation,
            findings = findings.distinctBy { it.indicator },
            limitations = "Passive heuristic only (no network fetch/redirect following). No third-party threat intelligence configured. Results are indicators, not definitive proof.",
            engineName = "ThreatNexusHeuristic",
            engineVersion = "1.0.0",
            threatIntelStatus = "not_configured",
        )
    }

    private fun normalize(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.contains(' ') || trimmed.contains('\n') || trimmed.contains('\r')) return null
        if (trimmed.startsWith("javascript:", true) || trimmed.startsWith("data:", true) || trimmed.startsWith("file:", true) || trimmed.startsWith("vbscript:", true)) return null
        val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) trimmed else "https://$trimmed"
        return try {
            val uri = URI(withScheme)
            if (uri.host.isNullOrBlank()) null else withScheme.lowercase()
        } catch (e: URISyntaxException) {
            null
        }
    }

    /**
     * Pure literal checks only. URL analysis performs no DNS resolution or
     * network access, keeping results deterministic and fast.
     */
    private fun isIpLiteral(host: String): Boolean =
        IPV4.matches(host) || (host.contains(':') && host.all { it.isLetterOrDigit() || it in ":.%" })

    private fun isPrivateOrReserved(host: String): Boolean {
        if (host == "localhost" || host.endsWith(".localhost")) return true
        val match = IPV4.matchEntire(host) ?: return false
        val octets = match.groupValues.drop(1).map { it.toIntOrNull() ?: return false }
        if (octets.any { it !in 0..255 }) return false
        val first = octets[0]
        val second = octets[1]
        return first == 0 || first == 10 || first == 127 ||
            (first == 169 && second == 254) ||
            (first == 172 && second in 16..31) ||
            (first == 192 && second == 168) ||
            (first == 100 && second in 64..127) ||
            first >= 224
    }

    private fun invalid(findings: MutableList<ScanFinding>): AnalysisResult {
        if (findings.isEmpty()) {
            findings.add(ScanFinding("Unparseable host", "validation", IndicatorSeverity.HIGH, "Could not determine host from URL."))
        }
        return AnalysisResult(
            verdict = Verdict.SUSPICIOUS,
            riskLevel = RiskLevel.MEDIUM,
            riskScore = 55,
            explanation = "URL parsing/validation failed; treated cautiously.",
            findings = findings,
            limitations = "Validation failed before analysis.",
            engineName = "ThreatNexusHeuristic",
            engineVersion = "1.0.0",
            threatIntelStatus = "not_configured",
        )
    }
}

package com.threatnexus.app.domain.model

import java.util.UUID

enum class ScanType { URL, MESSAGE }

enum class Verdict {
    SAFE,
    SUSPICIOUS,
    MALICIOUS,
    UNKNOWN;

    val displayName: String
        get() = when (this) {
            SAFE -> "Low risk"
            SUSPICIOUS -> "Suspicious"
            MALICIOUS -> "Potentially malicious"
            UNKNOWN -> "Inconclusive"
        }
}

enum class RiskLevel { LOW, MEDIUM, HIGH, CRITICAL }

enum class IndicatorSeverity { INFO, LOW, MEDIUM, HIGH, CRITICAL }

enum class IncidentStatus { OPEN, INVESTIGATING, CONTAINED, RESOLVED, CLOSED }

enum class IncidentSeverity { LOW, MEDIUM, HIGH, CRITICAL }

enum class IncidentCategory {
    PHISHING, MALWARE, DATA_BREACH, ACCOUNT_TAKEOVER, FRAUD, PRIVACY, OTHER
}

enum class ControlStatus { YES, NO, UNKNOWN }

data class Profile(
    val userId: String,
    val displayName: String,
    val email: String,
    val createdAt: Long,
    val isAdmin: Boolean = false,
)

data class ScanFinding(
    val indicator: String,
    val category: String,
    val severity: IndicatorSeverity,
    val detail: String,
)

data class ScanRecord(
    val scanId: String,
    val type: ScanType,
    val inputPreview: String,
    val verdict: Verdict,
    val riskLevel: RiskLevel,
    val explanation: String,
    val findings: List<ScanFinding>,
    val createdAt: Long,
)

data class AnalysisResult(
    val verdict: Verdict,
    val riskLevel: RiskLevel,
    val riskScore: Int,
    val explanation: String,
    val findings: List<ScanFinding>,
    val limitations: String,
    val engineName: String,
    val engineVersion: String,
    val threatIntelStatus: String,
)

data class Incident(
    val incidentId: String,
    val title: String,
    val category: IncidentCategory,
    val severity: IncidentSeverity,
    val status: IncidentStatus,
    val description: String,
    val recommendedResponse: String,
    val createdAt: Long,
    val updatedAt: Long,
)

data class IncidentEvent(
    val eventId: String,
    val incidentId: String,
    val eventType: String,
    val note: String,
    val createdAt: Long,
)

data class ScoreCategory(
    val key: String,
    val label: String,
    val weight: Int,
    val assessed: Boolean,
    val score: Int?,
    val evidence: String,
)

data class SafetyScore(
    val total: Int?,
    val formulaVersion: String,
    val categories: List<ScoreCategory>,
    val coverage: Int,
    val provisional: Boolean,
    val calculatedAt: Long,
    val explanation: String,
)

data class DashboardData(
    val totalScans: Int,
    val safeFindings: Int,
    val suspiciousFindings: Int,
    val maliciousFindings: Int,
    val incidentCount: Int,
    val openIncidents: Int,
    val score: Int?,
    val scoreCoverage: Int,
    val recentScans: List<ScanRecord>,
    val recentIncidents: List<Incident>,
    val formulaVersion: String,
)

data class ReportData(
    val reportId: String,
    val generatedAt: Long,
    val userEmail: String,
    val scans: List<ScanRecord>,
    val incidents: List<Incident>,
    val score: SafetyScore?,
)

fun newId(prefix: String): String = "$prefix-${UUID.randomUUID()}"

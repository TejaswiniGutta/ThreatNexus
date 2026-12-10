package com.threatnexus.app.data.repo

import com.threatnexus.app.core.security.SafetyScoreCalculator
import com.threatnexus.app.data.db.ThreatNexusDatabase
import com.threatnexus.app.domain.model.DashboardData
import com.threatnexus.app.domain.model.Incident
import com.threatnexus.app.domain.model.IncidentCategory
import com.threatnexus.app.domain.model.IncidentSeverity
import com.threatnexus.app.domain.model.IncidentStatus
import com.threatnexus.app.domain.model.RiskLevel
import com.threatnexus.app.domain.model.ScanRecord
import com.threatnexus.app.domain.model.ScanType
import com.threatnexus.app.domain.model.Verdict
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class DashboardRepository(
    private val db: ThreatNexusDatabase,
    private val auth: AuthRepository,
) {
    fun observeDashboard(): Flow<DashboardData> {
        val userId = auth.requireUserId()
        return combine(
            db.scanDao().observe(userId),
            db.incidentDao().observe(userId),
            db.hardeningControlDao().observe(userId),
        ) { scans, incidents, controls ->
            val score = SafetyScoreCalculator.calculate(
                controls = controls.associate { it.controlKey to SafetyScoreCalculator.normalizeStatus(it.status) },
            )
            DashboardData(
                totalScans = scans.size,
                safeFindings = scans.count { it.verdict == Verdict.SAFE.name },
                suspiciousFindings = scans.count { it.verdict == Verdict.SUSPICIOUS.name },
                maliciousFindings = scans.count { it.verdict == Verdict.MALICIOUS.name },
                incidentCount = incidents.size,
                openIncidents = incidents.count { it.status == IncidentStatus.OPEN.name || it.status == IncidentStatus.INVESTIGATING.name },
                score = score.total,
                scoreCoverage = score.coverage,
                recentScans = scans.take(5).map {
                    ScanRecord(
                        scanId = it.scanId,
                        type = runCatching { ScanType.valueOf(it.type) }.getOrDefault(ScanType.URL),
                        inputPreview = it.inputPreview,
                        verdict = runCatching { Verdict.valueOf(it.verdict) }.getOrDefault(Verdict.UNKNOWN),
                        riskLevel = runCatching { RiskLevel.valueOf(it.riskLevel) }.getOrDefault(RiskLevel.MEDIUM),
                        explanation = it.explanation,
                        findings = emptyList(),
                        createdAt = it.createdAt,
                    )
                },
                recentIncidents = incidents.take(3).map {
                    Incident(
                        incidentId = it.incidentId,
                        title = it.title,
                        category = runCatching { IncidentCategory.valueOf(it.category) }.getOrDefault(IncidentCategory.OTHER),
                        severity = runCatching { IncidentSeverity.valueOf(it.severity) }.getOrDefault(IncidentSeverity.MEDIUM),
                        status = runCatching { IncidentStatus.valueOf(it.status) }.getOrDefault(IncidentStatus.OPEN),
                        description = it.description,
                        recommendedResponse = it.recommendedResponse,
                        createdAt = it.createdAt,
                        updatedAt = it.updatedAt,
                    )
                },
                formulaVersion = score.formulaVersion,
            )
        }
    }
}

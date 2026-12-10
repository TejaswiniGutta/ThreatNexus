package com.threatnexus.app.data.repo

import androidx.room.withTransaction
import com.threatnexus.app.core.security.MessageAnalyzer
import com.threatnexus.app.core.security.PrivacyRedactor
import com.threatnexus.app.core.security.UrlAnalyzer
import com.threatnexus.app.data.db.ThreatNexusDatabase
import com.threatnexus.app.data.entity.ScanEntity
import com.threatnexus.app.data.entity.ScanFindingEntity
import com.threatnexus.app.domain.model.AnalysisResult
import com.threatnexus.app.domain.model.IndicatorSeverity
import com.threatnexus.app.domain.model.RiskLevel
import com.threatnexus.app.domain.model.ScanFinding
import com.threatnexus.app.domain.model.ScanRecord
import com.threatnexus.app.domain.model.ScanType
import com.threatnexus.app.domain.model.Verdict
import com.threatnexus.app.domain.model.newId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class ScanOutcome(
    val scanId: String,
    val preview: String,
    val result: AnalysisResult,
)

class ScanRepository(
    private val db: ThreatNexusDatabase,
    private val auth: AuthRepository,
    private val audit: AuditRepository,
) {
    fun observeScans(): Flow<List<ScanRecord>> {
        val userId = auth.requireUserId()
        return db.scanDao().observe(userId).map { list -> list.map { it.toModel(emptyList()) } }
    }

    suspend fun analyzeUrl(raw: String): Result<ScanOutcome> {
        val userId = auth.requireUserId()
        val input = raw.trim()
        if (input.isBlank()) return Result.failure(IllegalArgumentException("Enter a URL to analyze."))
        if (input.length > 2048) return Result.failure(IllegalArgumentException("URL must be 2,048 characters or fewer."))
        val result = UrlAnalyzer.analyze(input)
        val preview = PrivacyRedactor.urlPreview(input)
        val scanId = persist(userId, ScanType.URL, preview, PrivacyRedactor.sha256Hex(input), result)
        return Result.success(ScanOutcome(scanId, preview, result))
    }

    suspend fun analyzeMessage(raw: String, storeRedactedPreview: Boolean): Result<ScanOutcome> {
        val userId = auth.requireUserId()
        val input = raw.trim()
        if (input.isBlank()) return Result.failure(IllegalArgumentException("Paste a message to analyze."))
        if (input.length > 20_000) return Result.failure(IllegalArgumentException("Message must be 20,000 characters or fewer."))
        val result = MessageAnalyzer.analyze(input)
        val preview = if (storeRedactedPreview) {
            PrivacyRedactor.messagePreview(input)
        } else {
            "Message content not stored (privacy setting)"
        }
        val scanId = persist(userId, ScanType.MESSAGE, preview, PrivacyRedactor.sha256Hex(input), result)
        return Result.success(ScanOutcome(scanId, preview, result))
    }

    private suspend fun persist(
        userId: String,
        type: ScanType,
        preview: String,
        hash: String,
        result: AnalysisResult,
    ): String {
        val scanId = newId("scan")
        val now = System.currentTimeMillis()
        val scan = ScanEntity(
            scanId = scanId,
            userId = userId,
            type = type.name,
            inputHash = hash,
            inputPreview = preview,
            verdict = result.verdict.name,
            riskLevel = result.riskLevel.name,
            explanation = result.explanation,
            createdAt = now,
        )
        val findings = result.findings.map { finding ->
            ScanFindingEntity(
                findingId = newId("find"),
                scanId = scanId,
                userId = userId,
                indicator = finding.indicator.take(160),
                category = finding.category.take(60),
                severity = finding.severity.name,
                detail = finding.detail.take(400),
            )
        }
        db.withTransaction {
            db.scanDao().insert(scan)
            db.scanFindingDao().insertAll(findings)
        }
        audit.log(userId, "scan_created", "scan", scanId, detail = "${type.name.lowercase()} scan; verdict=${result.verdict.name}")
        return scanId
    }

    suspend fun getScanWithFindings(scanId: String): ScanRecord? {
        val userId = auth.requireUserId()
        val entity = db.scanDao().allForUser(userId).firstOrNull { it.scanId == scanId } ?: return null
        val findings = db.scanFindingDao().forScan(scanId, userId).map { it.toModel() }
        return entity.toModel(findings)
    }

    suspend fun allWithFindings(): List<ScanRecord> {
        val userId = auth.requireUserId()
        return db.scanDao().allForUser(userId).map { scan ->
            scan.toModel(db.scanFindingDao().forScan(scan.scanId, userId).map { it.toModel() })
        }
    }

    suspend fun deleteScan(scanId: String): Boolean {
        val userId = auth.requireUserId()
        val deleted = db.withTransaction {
            db.scanFindingDao().deleteAllForScan(scanId, userId)
            db.scanDao().deleteOwned(scanId, userId)
        }
        if (deleted > 0) audit.log(userId, "scan_deleted", "scan", scanId)
        return deleted > 0
    }
}

private fun ScanEntity.toModel(findings: List<ScanFinding>) = ScanRecord(
    scanId = scanId,
    type = runCatching { ScanType.valueOf(type) }.getOrDefault(ScanType.URL),
    inputPreview = inputPreview,
    verdict = runCatching { Verdict.valueOf(verdict) }.getOrDefault(Verdict.UNKNOWN),
    riskLevel = runCatching { RiskLevel.valueOf(riskLevel) }.getOrDefault(RiskLevel.MEDIUM),
    explanation = explanation,
    findings = findings,
    createdAt = createdAt,
)

private fun ScanFindingEntity.toModel() = ScanFinding(
    indicator = indicator,
    category = category,
    severity = runCatching { IndicatorSeverity.valueOf(severity) }.getOrDefault(IndicatorSeverity.INFO),
    detail = detail,
)

package com.threatnexus.app.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(
    tableName = "profiles",
    indices = [androidx.room.Index(value = ["email"], unique = true)],
)
data class ProfileEntity(
    @PrimaryKey val userId: String,
    val email: String,
    val displayName: String,
    val createdAt: Long,
    val updatedAt: Long,
    val isAdmin: Boolean = false,
    val privacyAcceptedAt: Long? = null,
)

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey val userId: String,
    val email: String,
    val passwordHash: String,
    val passwordSalt: String,
    val iterations: Int,
    val failedAttempts: Int = 0,
    val lockedUntil: Long? = null,
    val createdAt: Long,
)

@Entity(
    tableName = "sessions",
    indices = [
        androidx.room.Index(value = ["userId"]),
        androidx.room.Index(value = ["tokenHash"], unique = true),
    ],
)
data class SessionEntity(
    @PrimaryKey val sessionId: String,
    val userId: String,
    val tokenHash: String,
    val createdAt: Long,
    val lastSeenAt: Long,
    val expiresAt: Long,
)

@Entity(
    tableName = "incident_evidence",
    indices = [androidx.room.Index(value = ["incidentId"]), androidx.room.Index(value = ["userId"])],
)
data class IncidentEvidenceEntity(
    @PrimaryKey val evidenceId: String,
    val incidentId: String,
    val userId: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val sha256: String,
    val localPath: String,
    val createdAt: Long,
)

@Entity(tableName = "scans")
data class ScanEntity(
    @PrimaryKey val scanId: String,
    val userId: String,
    val type: String,
    val inputHash: String,
    val inputPreview: String,
    val verdict: String,
    val riskLevel: String,
    val explanation: String,
    val createdAt: Long,
)

@Entity(tableName = "scan_findings")
data class ScanFindingEntity(
    @PrimaryKey val findingId: String,
    val scanId: String,
    val userId: String,
    val indicator: String,
    val category: String,
    val severity: String,
    val detail: String,
)

@Entity(tableName = "incidents")
data class IncidentEntity(
    @PrimaryKey val incidentId: String,
    val userId: String,
    val title: String,
    val category: String,
    val severity: String,
    val status: String,
    val description: String,
    val recommendedResponse: String,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(tableName = "incident_events")
data class IncidentEventEntity(
    @PrimaryKey val eventId: String,
    val incidentId: String,
    val userId: String,
    val eventType: String,
    val note: String,
    val createdAt: Long,
)

@Entity(tableName = "risk_scores")
data class RiskScoreEntity(
    @PrimaryKey val scoreId: String,
    val userId: String,
    val score: Int,
    val coverage: Int,
    val formulaVersion: String,
    val breakdownJson: String,
    val calculatedAt: Long,
    val provisional: Boolean = true,
)

@Entity(tableName = "hardening_controls")
data class HardeningControlEntity(
    @PrimaryKey val controlId: String,
    val userId: String,
    val controlKey: String,
    val status: String,
    val verifiedAt: Long? = null,
    val updatedAt: Long,
)

@Entity(tableName = "notifications")
data class NotificationEntity(
    @PrimaryKey val notificationId: String,
    val userId: String,
    val title: String,
    val body: String,
    val read: Boolean = false,
    val createdAt: Long,
)

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey val logId: String,
    val userId: String?,
    val action: String,
    val resourceType: String,
    val resourceId: String?,
    val ipHash: String?,
    val userAgentHash: String?,
    val result: String,
    val timestamp: Long,
    val detail: String,
)

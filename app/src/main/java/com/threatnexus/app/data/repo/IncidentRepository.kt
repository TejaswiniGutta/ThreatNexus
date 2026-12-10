package com.threatnexus.app.data.repo

import androidx.room.withTransaction
import com.threatnexus.app.data.db.ThreatNexusDatabase
import com.threatnexus.app.data.entity.IncidentEntity
import com.threatnexus.app.data.entity.IncidentEventEntity
import com.threatnexus.app.domain.model.Incident
import com.threatnexus.app.domain.model.IncidentCategory
import com.threatnexus.app.domain.model.IncidentEvent
import com.threatnexus.app.domain.model.IncidentSeverity
import com.threatnexus.app.domain.model.IncidentStatus
import com.threatnexus.app.domain.model.newId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

object IncidentPlaybooks {
    fun suggestedResponse(category: IncidentCategory): String = when (category) {
        IncidentCategory.PHISHING ->
            "Do not click further links or reply. Preserve the message as evidence. If credentials were entered, change the password from a trusted device, enable MFA, revoke active sessions, and report the message to the real organization."
        IncidentCategory.MALWARE ->
            "Disconnect the device from networks, do not pay any ransom, preserve logs, scan from a known-good environment, and restore from a tested backup if compromise is confirmed."
        IncidentCategory.DATA_BREACH ->
            "Identify the data and people affected, contain access, preserve evidence, rotate exposed credentials, and follow applicable notification/legal obligations."
        IncidentCategory.ACCOUNT_TAKEOVER ->
            "Reset the password from a trusted device, revoke sessions and app tokens, check recovery settings and forwarding rules, enable MFA, and review recent activity."
        IncidentCategory.FRAUD ->
            "Contact your bank/payment provider immediately through an official number, document transactions, and consider a fraud alert. Do not send more money."
        IncidentCategory.PRIVACY ->
            "Stop further sharing, review who has access, remove exposed data where possible, and document retention/notification decisions."
        IncidentCategory.OTHER ->
            "Document what happened, preserve relevant evidence, limit further exposure, and decide who needs to be informed."
    }
}

class IncidentRepository(
    private val db: ThreatNexusDatabase,
    private val auth: AuthRepository,
    private val audit: AuditRepository,
    private val evidence: EvidenceRepository? = null,
) {
    fun observeIncidents(): Flow<List<Incident>> {
        val userId = auth.requireUserId()
        return db.incidentDao().observe(userId).map { list -> list.map { it.toModel() } }
    }

    fun observeEvents(incidentId: String): Flow<List<IncidentEvent>> {
        val userId = auth.requireUserId()
        return db.incidentEventDao().observe(incidentId, userId).map { list -> list.map { it.toModel() } }
    }

    suspend fun getOwned(incidentId: String): Incident? {
        val userId = auth.requireUserId()
        return db.incidentDao().getOwned(incidentId, userId)?.toModel()
    }

    suspend fun create(
        title: String,
        category: IncidentCategory,
        severity: IncidentSeverity,
        description: String,
        recommendedResponse: String,
    ): Result<String> {
        val userId = auth.requireUserId()
        validate(title, description, recommendedResponse).let { if (it != null) return Result.failure(IllegalArgumentException(it)) }
        val now = System.currentTimeMillis()
        val incidentId = newId("inc")
        val incident = IncidentEntity(
            incidentId = incidentId,
            userId = userId,
            title = title.trim(),
            category = category.name,
            severity = severity.name,
            status = IncidentStatus.OPEN.name,
            description = description.trim(),
            recommendedResponse = recommendedResponse.trim(),
            createdAt = now,
            updatedAt = now,
        )
        db.withTransaction {
            db.incidentDao().upsert(incident)
            db.incidentEventDao().insert(
                IncidentEventEntity(
                    eventId = newId("evt"),
                    incidentId = incidentId,
                    userId = userId,
                    eventType = "created",
                    note = "Incident created with status OPEN.",
                    createdAt = now,
                ),
            )
        }
        audit.log(userId, "incident_created", "incident", incidentId, detail = "category=${category.name}")
        return Result.success(incidentId)
    }

    suspend fun update(
        incidentId: String,
        title: String,
        category: IncidentCategory,
        severity: IncidentSeverity,
        status: IncidentStatus,
        description: String,
        recommendedResponse: String,
    ): Result<Unit> {
        val userId = auth.requireUserId()
        validate(title, description, recommendedResponse).let { if (it != null) return Result.failure(IllegalArgumentException(it)) }
        val existing = db.incidentDao().getOwned(incidentId, userId)
            ?: return Result.failure(SecurityException("Incident not found or not owned by this account."))
        val now = System.currentTimeMillis()
        val updated = existing.copy(
            title = title.trim(),
            category = category.name,
            severity = severity.name,
            status = status.name,
            description = description.trim(),
            recommendedResponse = recommendedResponse.trim(),
            updatedAt = now,
        )
        db.withTransaction {
            db.incidentDao().upsert(updated)
            if (existing.status != status.name) {
                db.incidentEventDao().insert(
                    IncidentEventEntity(
                        eventId = newId("evt"),
                        incidentId = incidentId,
                        userId = userId,
                        eventType = "status_changed",
                        note = "Status changed from ${existing.status} to ${status.name}.",
                        createdAt = now,
                    ),
                )
            } else {
                db.incidentEventDao().insert(
                    IncidentEventEntity(
                        eventId = newId("evt"),
                        incidentId = incidentId,
                        userId = userId,
                        eventType = "updated",
                        note = "Incident details updated.",
                        createdAt = now,
                    ),
                )
            }
        }
        audit.log(userId, "incident_updated", "incident", incidentId, detail = "status=${status.name}")
        return Result.success(Unit)
    }

    suspend fun changeStatus(incidentId: String, newStatus: IncidentStatus): Result<Unit> {
        val userId = auth.requireUserId()
        val existing = db.incidentDao().getOwned(incidentId, userId)
            ?: return Result.failure(SecurityException("Incident not found or not owned by this account."))
        if (existing.status == newStatus.name) return Result.success(Unit)
        val now = System.currentTimeMillis()
        db.withTransaction {
            db.incidentDao().upsert(existing.copy(status = newStatus.name, updatedAt = now))
            db.incidentEventDao().insert(
                IncidentEventEntity(
                    eventId = newId("evt"),
                    incidentId = incidentId,
                    userId = userId,
                    eventType = "status_changed",
                    note = "Status changed from ${existing.status} to ${newStatus.name}.",
                    createdAt = now,
                ),
            )
        }
        audit.log(userId, "incident_status_changed", "incident", incidentId, detail = "new_status=${newStatus.name}")
        return Result.success(Unit)
    }

    suspend fun delete(incidentId: String): Result<Unit> {
        val userId = auth.requireUserId()
        val existing = db.incidentDao().getOwned(incidentId, userId)
            ?: return Result.failure(SecurityException("Incident not found or not owned by this account."))
        db.withTransaction {
            db.incidentEvidenceDao().deleteForIncident(incidentId, userId)
            db.incidentEventDao().deleteForIncident(incidentId, userId)
            db.incidentDao().deleteOwned(incidentId, userId)
        }
        evidence?.deleteFilesForIncident(incidentId)
        audit.log(userId, "incident_deleted", "incident", incidentId, detail = "status=${existing.status}")
        return Result.success(Unit)
    }

    private fun validate(title: String, description: String, response: String): String? {
        if (title.trim().length !in 3..120) return "Title must be 3-120 characters."
        if (description.length > 4000) return "Description must be 4,000 characters or fewer."
        if (response.length > 3000) return "Recommended response must be 3,000 characters or fewer."
        return null
    }
}

private fun IncidentEntity.toModel() = Incident(
    incidentId = incidentId,
    title = title,
    category = runCatching { IncidentCategory.valueOf(category) }.getOrDefault(IncidentCategory.OTHER),
    severity = runCatching { IncidentSeverity.valueOf(severity) }.getOrDefault(IncidentSeverity.MEDIUM),
    status = runCatching { IncidentStatus.valueOf(status) }.getOrDefault(IncidentStatus.OPEN),
    description = description,
    recommendedResponse = recommendedResponse,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

private fun IncidentEventEntity.toModel() = IncidentEvent(
    eventId = eventId,
    incidentId = incidentId,
    eventType = eventType,
    note = note,
    createdAt = createdAt,
)

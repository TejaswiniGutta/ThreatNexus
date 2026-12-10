package com.threatnexus.app.data.repo

import com.threatnexus.app.data.dao.AuditLogDao
import com.threatnexus.app.data.entity.AuditLogEntity
import com.threatnexus.app.domain.model.newId

/**
 * Audit rows intentionally contain no message bodies, URLs, passwords, tokens, or secrets.
 */
class AuditRepository(private val dao: AuditLogDao) {
    suspend fun log(
        userId: String?,
        action: String,
        resourceType: String,
        resourceId: String? = null,
        result: String = "success",
        detail: String = "",
    ) {
        dao.insert(
            AuditLogEntity(
                logId = newId("log"),
                userId = userId,
                action = action,
                resourceType = resourceType,
                resourceId = resourceId,
                ipHash = null,
                userAgentHash = null,
                result = result,
                timestamp = System.currentTimeMillis(),
                detail = detail.take(200),
            ),
        )
    }

    suspend fun recent(userId: String): List<AuditLogEntity> = dao.recentForUser(userId)
}

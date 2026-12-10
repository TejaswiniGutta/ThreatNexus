package com.threatnexus.app.data.repo

import com.threatnexus.app.core.security.SafetyScoreCalculator
import com.threatnexus.app.data.db.ThreatNexusDatabase
import com.threatnexus.app.data.entity.HardeningControlEntity
import com.threatnexus.app.data.entity.RiskScoreEntity
import com.threatnexus.app.domain.model.ControlStatus
import com.threatnexus.app.domain.model.SafetyScore
import com.threatnexus.app.domain.model.newId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

class ScoreRepository(
    private val db: ThreatNexusDatabase,
    private val auth: AuthRepository,
    private val audit: AuditRepository,
) {
    fun observeScore(): Flow<SafetyScore> {
        val userId = auth.requireUserId()
        return db.hardeningControlDao().observe(userId).map { controls ->
            SafetyScoreCalculator.calculate(
                controls = controls.associate { it.controlKey to SafetyScoreCalculator.normalizeStatus(it.status) },
            )
        }
    }

    fun observeControls(): Flow<Map<String, ControlStatus>> {
        val userId = auth.requireUserId()
        return db.hardeningControlDao().observe(userId).map { controls ->
            controls.associate { it.controlKey to SafetyScoreCalculator.normalizeStatus(it.status) }
        }
    }

    suspend fun setControl(controlKey: String, status: ControlStatus): Result<Unit> {
        val userId = auth.requireUserId()
        if (controlKey !in SafetyScoreCalculator.controlLabels) {
            return Result.failure(IllegalArgumentException("Unknown hardening control."))
        }
        val now = System.currentTimeMillis()
        db.hardeningControlDao().upsert(
            HardeningControlEntity(
                controlId = "$userId:$controlKey",
                userId = userId,
                controlKey = controlKey,
                status = status.name,
                verifiedAt = if (status == ControlStatus.YES) now else null,
                updatedAt = now,
            ),
        )
        audit.log(userId, "hardening_control_updated", "hardening_control", controlKey, detail = "status=${status.name}")
        recalculateAndStore()
        return Result.success(Unit)
    }

    suspend fun controls(): Map<String, ControlStatus> {
        val userId = auth.requireUserId()
        return db.hardeningControlDao().observe(userId).first()
            .associate { it.controlKey to SafetyScoreCalculator.normalizeStatus(it.status) }
    }

    suspend fun recalculateAndStore(): SafetyScore {
        val userId = auth.requireUserId()
        val controlEntities = db.hardeningControlDao().observe(userId).first()
        val score = SafetyScoreCalculator.calculate(
            controls = controlEntities.associate { it.controlKey to SafetyScoreCalculator.normalizeStatus(it.status) },
        )
        if (score.total != null) {
            val breakdown = JSONObject().apply {
                put("coverage", score.coverage)
                put("provisional", score.provisional)
                put("categories", JSONArray().apply {
                    score.categories.forEach { c ->
                        put(JSONObject().apply {
                            put("key", c.key)
                            put("score", c.score ?: JSONObject.NULL)
                            put("weight", c.weight)
                            put("assessed", c.assessed)
                            put("evidence", c.evidence)
                        })
                    }
                })
            }
            db.riskScoreDao().insert(
                RiskScoreEntity(
                    scoreId = newId("score"),
                    userId = userId,
                    score = score.total,
                    coverage = score.coverage,
                    formulaVersion = score.formulaVersion,
                    breakdownJson = breakdown.toString(),
                    calculatedAt = score.calculatedAt,
                    provisional = score.provisional,
                ),
            )
            audit.log(userId, "score_recalculated", "risk_score", null, detail = "formula=${score.formulaVersion}; coverage=${score.coverage}")
        }
        return score
    }
}

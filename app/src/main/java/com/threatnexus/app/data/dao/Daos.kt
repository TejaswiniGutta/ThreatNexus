package com.threatnexus.app.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.threatnexus.app.data.entity.AccountEntity
import com.threatnexus.app.data.entity.AuditLogEntity
import com.threatnexus.app.data.entity.HardeningControlEntity
import com.threatnexus.app.data.entity.IncidentEntity
import com.threatnexus.app.data.entity.IncidentEventEntity
import com.threatnexus.app.data.entity.IncidentEvidenceEntity
import com.threatnexus.app.data.entity.SessionEntity
import com.threatnexus.app.data.entity.NotificationEntity
import com.threatnexus.app.data.entity.ProfileEntity
import com.threatnexus.app.data.entity.RiskScoreEntity
import com.threatnexus.app.data.entity.ScanEntity
import com.threatnexus.app.data.entity.ScanFindingEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profiles WHERE userId = :userId")
    fun observe(userId: String): Flow<ProfileEntity?>
    @Query("SELECT * FROM profiles WHERE userId = :userId")
    suspend fun get(userId: String): ProfileEntity?
    @Query("SELECT * FROM profiles WHERE email = :email")
    suspend fun getByEmail(email: String): ProfileEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: ProfileEntity)
    @Query("DELETE FROM profiles WHERE userId = :userId")
    suspend fun delete(userId: String)
}

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts WHERE email = :email")
    suspend fun getByEmail(email: String): AccountEntity?
    @Query("SELECT * FROM accounts WHERE userId = :userId")
    suspend fun get(userId: String): AccountEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(account: AccountEntity)
    @Query("UPDATE accounts SET failedAttempts = :attempts, lockedUntil = :lockedUntil WHERE userId = :userId")
    suspend fun updateLockout(userId: String, attempts: Int, lockedUntil: Long?)
    @Query(
        "UPDATE accounts SET passwordHash = :hash, passwordSalt = :salt, iterations = :iterations, " +
            "failedAttempts = 0, lockedUntil = NULL WHERE userId = :userId",
    )
    suspend fun updatePassword(userId: String, hash: String, salt: String, iterations: Int)
    @Delete
    suspend fun delete(account: AccountEntity)
}

@Dao
interface SessionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: SessionEntity)
    @Query("SELECT * FROM sessions WHERE tokenHash = :tokenHash")
    suspend fun getByTokenHash(tokenHash: String): SessionEntity?
    @Query("UPDATE sessions SET lastSeenAt = :lastSeenAt, expiresAt = :expiresAt WHERE sessionId = :sessionId")
    suspend fun touch(sessionId: String, lastSeenAt: Long, expiresAt: Long)
    @Query("DELETE FROM sessions WHERE tokenHash = :tokenHash")
    suspend fun deleteByTokenHash(tokenHash: String)
    @Query("DELETE FROM sessions WHERE userId = :userId AND tokenHash <> :keepTokenHash")
    suspend fun deleteOthers(userId: String, keepTokenHash: String)
    @Query("DELETE FROM sessions WHERE userId = :userId")
    suspend fun deleteAllForUser(userId: String)
    @Query("DELETE FROM sessions WHERE expiresAt < :now")
    suspend fun purgeExpired(now: Long)
}

@Dao
interface IncidentEvidenceDao {
    @Query("SELECT * FROM incident_evidence WHERE incidentId = :incidentId AND userId = :userId ORDER BY createdAt DESC")
    fun observe(incidentId: String, userId: String): Flow<List<IncidentEvidenceEntity>>
    @Query("SELECT * FROM incident_evidence WHERE evidenceId = :evidenceId AND userId = :userId")
    suspend fun getOwned(evidenceId: String, userId: String): IncidentEvidenceEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(evidence: IncidentEvidenceEntity)
    @Query("DELETE FROM incident_evidence WHERE evidenceId = :evidenceId AND userId = :userId")
    suspend fun deleteOwned(evidenceId: String, userId: String): Int
    @Query("DELETE FROM incident_evidence WHERE incidentId = :incidentId AND userId = :userId")
    suspend fun deleteForIncident(incidentId: String, userId: String)
    @Query("DELETE FROM incident_evidence WHERE userId = :userId")
    suspend fun deleteAllForUser(userId: String)
}

@Dao
interface ScanDao {
    @Query("SELECT * FROM scans WHERE userId = :userId ORDER BY createdAt DESC")
    fun observe(userId: String): Flow<List<ScanEntity>>
    @Query("SELECT * FROM scans WHERE userId = :userId ORDER BY createdAt DESC")
    suspend fun allForUser(userId: String): List<ScanEntity>
    @Query("SELECT COUNT(*) FROM scans WHERE userId = :userId")
    suspend fun count(userId: String): Int
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(scan: ScanEntity)
    @Query("DELETE FROM scans WHERE scanId = :scanId AND userId = :userId")
    suspend fun deleteOwned(scanId: String, userId: String): Int
    @Query("DELETE FROM scans WHERE userId = :userId")
    suspend fun deleteAllForUser(userId: String)
}

@Dao
interface ScanFindingDao {
    @Query("SELECT * FROM scan_findings WHERE scanId = :scanId AND userId = :userId")
    fun observeForScan(scanId: String, userId: String): Flow<List<ScanFindingEntity>>
    @Query("SELECT * FROM scan_findings WHERE scanId = :scanId AND userId = :userId ORDER BY severity DESC")
    suspend fun forScan(scanId: String, userId: String): List<ScanFindingEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(findings: List<ScanFindingEntity>)
    @Query("DELETE FROM scan_findings WHERE scanId = :scanId AND userId = :userId")
    suspend fun deleteAllForScan(scanId: String, userId: String)
    @Query("DELETE FROM scan_findings WHERE userId = :userId")
    suspend fun deleteAllForUser(userId: String)
}

@Dao
interface IncidentDao {
    @Query("SELECT * FROM incidents WHERE userId = :userId ORDER BY updatedAt DESC")
    fun observe(userId: String): Flow<List<IncidentEntity>>
    @Query("SELECT * FROM incidents WHERE incidentId = :incidentId AND userId = :userId")
    suspend fun getOwned(incidentId: String, userId: String): IncidentEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(incident: IncidentEntity)
    @Query("DELETE FROM incidents WHERE incidentId = :incidentId AND userId = :userId")
    suspend fun deleteOwned(incidentId: String, userId: String): Int
    @Query("DELETE FROM incidents WHERE userId = :userId")
    suspend fun deleteAllForUser(userId: String)
}

@Dao
interface IncidentEventDao {
    @Query("SELECT * FROM incident_events WHERE incidentId = :incidentId AND userId = :userId ORDER BY createdAt ASC")
    fun observe(incidentId: String, userId: String): Flow<List<IncidentEventEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: IncidentEventEntity)
    @Query("DELETE FROM incident_events WHERE incidentId = :incidentId AND userId = :userId")
    suspend fun deleteForIncident(incidentId: String, userId: String)
    @Query("DELETE FROM incident_events WHERE userId = :userId")
    suspend fun deleteAllForUser(userId: String)
}

@Dao
interface RiskScoreDao {
    @Query("SELECT * FROM risk_scores WHERE userId = :userId ORDER BY calculatedAt DESC LIMIT 1")
    fun observeLatest(userId: String): Flow<RiskScoreEntity?>
    @Query("SELECT * FROM risk_scores WHERE userId = :userId ORDER BY calculatedAt DESC")
    suspend fun history(userId: String): List<RiskScoreEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(score: RiskScoreEntity)
    @Query("DELETE FROM risk_scores WHERE userId = :userId")
    suspend fun deleteAllForUser(userId: String)
}

@Dao
interface HardeningControlDao {
    @Query("SELECT * FROM hardening_controls WHERE userId = :userId ORDER BY controlKey ASC")
    fun observe(userId: String): Flow<List<HardeningControlEntity>>
    @Query("SELECT * FROM hardening_controls WHERE userId = :userId AND controlKey = :key LIMIT 1")
    suspend fun get(userId: String, key: String): HardeningControlEntity?
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(control: HardeningControlEntity)
    @Query("DELETE FROM hardening_controls WHERE userId = :userId")
    suspend fun deleteAllForUser(userId: String)
}

@Dao
interface NotificationDao {
    @Query("SELECT * FROM notifications WHERE userId = :userId ORDER BY createdAt DESC")
    fun observe(userId: String): Flow<List<NotificationEntity>>
    @Query("UPDATE notifications SET read = 1 WHERE notificationId = :id AND userId = :userId")
    suspend fun markRead(id: String, userId: String): Int
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(notification: NotificationEntity)
    @Query("DELETE FROM notifications WHERE userId = :userId")
    suspend fun deleteAllForUser(userId: String)
}

@Dao
interface AuditLogDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: AuditLogEntity)
    @Query("SELECT * FROM audit_logs WHERE userId = :userId ORDER BY timestamp DESC LIMIT 200")
    suspend fun recentForUser(userId: String): List<AuditLogEntity>
    @Query("DELETE FROM audit_logs WHERE userId = :userId")
    suspend fun deleteAllForUser(userId: String)
}

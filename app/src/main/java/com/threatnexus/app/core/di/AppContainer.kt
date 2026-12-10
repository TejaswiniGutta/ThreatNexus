package com.threatnexus.app.core.di

import android.content.Context
import com.threatnexus.app.core.security.SecureTokenStore
import com.threatnexus.app.data.db.ThreatNexusDatabase
import com.threatnexus.app.data.repo.AuditRepository
import com.threatnexus.app.data.repo.AuthRepository
import com.threatnexus.app.data.repo.DashboardRepository
import com.threatnexus.app.data.repo.EvidenceRepository
import com.threatnexus.app.data.repo.IncidentRepository
import com.threatnexus.app.data.repo.OtpRepository
import com.threatnexus.app.data.repo.ReportRepository
import com.threatnexus.app.data.repo.ScanRepository
import com.threatnexus.app.data.repo.ScoreRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val preferences = AppPreferences(appContext)

    val database: ThreatNexusDatabase by lazy { ThreatNexusDatabase.get(appContext) }
    val auditRepository: AuditRepository by lazy { AuditRepository(database.auditLogDao()) }
    val otpRepository: OtpRepository by lazy { OtpRepository() }
    val authRepository: AuthRepository by lazy {
        AuthRepository(database, SecureTokenStore(appContext), auditRepository)
    }
    val scanRepository: ScanRepository by lazy { ScanRepository(database, authRepository, auditRepository) }
    val evidenceRepository: EvidenceRepository by lazy {
        EvidenceRepository(appContext, database, authRepository, auditRepository)
    }
    val incidentRepository: IncidentRepository by lazy {
        IncidentRepository(database, authRepository, auditRepository, evidenceRepository)
    }
    val scoreRepository: ScoreRepository by lazy { ScoreRepository(database, authRepository, auditRepository) }
    val dashboardRepository: DashboardRepository by lazy { DashboardRepository(database, authRepository) }
    val reportRepository: ReportRepository by lazy {
        ReportRepository(
            appContext,
            authRepository,
            scanRepository,
            incidentRepository,
            scoreRepository,
            auditRepository,
        )
    }

    fun start() {
        applicationScope.launch { authRepository.restoreSession() }
    }

    /**
     * Removes user-derived transient artifacts from the cache. Called after
     * account deletion and before sign-out so reports do not outlive the
     * account they were generated for.
     */
    fun clearTransientArtifacts() {
        File(appContext.cacheDir, "reports").deleteRecursively()
    }
}

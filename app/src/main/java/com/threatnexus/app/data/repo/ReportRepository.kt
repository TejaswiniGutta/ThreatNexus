package com.threatnexus.app.data.repo

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import com.threatnexus.app.core.security.ReportFormatter
import com.threatnexus.app.domain.model.ReportData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ReportArtifact(val file: File, val mimeType: String, val uri: Uri? = null)

class ReportRepository(
    private val context: Context,
    private val auth: AuthRepository,
    private val scanRepository: ScanRepository,
    private val incidentRepository: IncidentRepository,
    private val scoreRepository: ScoreRepository,
    private val audit: AuditRepository,
) {
    suspend fun buildReport(): ReportData {
        val userId = auth.requireUserId()
        val profile = auth.currentProfile() ?: throw NotAuthenticatedException()
        val scans = scanRepository.allWithFindings()
        val incidents = incidentRepository.observeIncidents().first()
        val score = scoreRepository.observeScore().first()
        val now = System.currentTimeMillis()
        val reportId = "TNR-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date(now)) +
            "-" + (SecureRandom().nextInt(0xFFFF) + 1).toString(16).padStart(4, '0').uppercase(Locale.US)
        audit.log(userId, "report_generated", "report", reportId, detail = "scans=${scans.size}; incidents=${incidents.size}")
        return ReportData(
            reportId = reportId,
            generatedAt = now,
            userEmail = profile.email,
            scans = scans,
            incidents = incidents,
            score = score,
        )
    }

    suspend fun createHtml(report: ReportData): ReportArtifact = withContext(Dispatchers.IO) {
        val file = reportFile(report, "html")
        file.writeText(ReportFormatter.html(report), Charsets.UTF_8)
        ReportArtifact(file, "text/html")
    }

    suspend fun createCsv(report: ReportData): ReportArtifact = withContext(Dispatchers.IO) {
        val file = reportFile(report, "csv")
        file.writeText(ReportFormatter.csv(report), Charsets.UTF_8)
        ReportArtifact(file, "text/csv")
    }

    suspend fun downloadHtml(report: ReportData): Result<Uri> = download(
        "ThreatNexus-${report.reportId}.html",
        "text/html",
        ReportFormatter.html(report),
    )

    suspend fun downloadCsv(report: ReportData): Result<Uri> = download(
        "ThreatNexus-${report.reportId}.csv",
        "text/csv",
        ReportFormatter.csv(report),
    )

    private suspend fun download(fileName: String, mimeType: String, content: String): Result<Uri> =
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/ThreatNexus")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
            val uri = resolver.insert(collection, values)
                ?: return@withContext Result.failure(IllegalStateException("Could not create a Downloads entry."))
            try {
                resolver.openOutputStream(uri)?.use { output ->
                    output.write(content.toByteArray(Charsets.UTF_8))
                } ?: throw IllegalStateException("Could not open the Downloads file for writing.")
                val done = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
                resolver.update(uri, done, null, null)
                auth.currentUserId?.let { userId ->
                    audit.log(userId, "report_exported", "report_file", null, detail = "mime=$mimeType")
                }
                Result.success(uri)
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                Result.failure(IllegalStateException("Could not save the report to Downloads.", e))
            }
        }

    private fun reportFile(report: ReportData, extension: String): File {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val safeId = report.reportId.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return File(dir, "$safeId.$extension")
    }
}

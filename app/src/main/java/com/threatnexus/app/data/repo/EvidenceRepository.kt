package com.threatnexus.app.data.repo

import android.content.Context
import android.net.Uri
import com.threatnexus.app.core.security.EvidencePolicy
import com.threatnexus.app.data.db.ThreatNexusDatabase
import com.threatnexus.app.data.entity.IncidentEvidenceEntity
import com.threatnexus.app.domain.model.newId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

data class EvidenceItem(
    val evidenceId: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val sha256: String,
    val createdAt: Long,
)

class EvidenceRepository(
    private val context: Context,
    private val db: ThreatNexusDatabase,
    private val auth: AuthRepository,
    private val audit: AuditRepository,
) {
    fun observeEvidence(incidentId: String): Flow<List<EvidenceItem>> {
        val userId = auth.requireUserId()
        return db.incidentEvidenceDao().observe(incidentId, userId).let { flow ->
            kotlinx.coroutines.flow.flow {
                flow.collect { list -> emit(list.map { it.toItem() }) }
            }
        }
    }

    suspend fun attach(
        incidentId: String,
        uri: Uri,
        fileNameRaw: String,
        mimeTypeRaw: String?,
    ): Result<EvidenceItem> = withContext(Dispatchers.IO) {
        val userId = auth.requireUserId()
        db.incidentDao().getOwned(incidentId, userId)
            ?: return@withContext Result.failure(SecurityException("Incident not found or not owned by this account."))
        val fileName = sanitizeDisplayName(fileNameRaw)
        val mimeType = mimeTypeRaw?.lowercase()?.substringBefore(';')?.trim()
        val resolver = context.contentResolver
        val size = runCatching {
            resolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
        }.getOrDefault(-1L)
        val initial = EvidencePolicy.validate(fileName, mimeType, if (size > 0) size else 1L)
        if (!initial.accepted && size > 0) {
            return@withContext Result.failure(IllegalArgumentException(initial.reason ?: "Unsupported evidence file."))
        }
        val evidenceId = newId("evd")
        val dir = File(context.filesDir, "evidence/$userId/$incidentId")
        if (!dir.exists() && !dir.mkdirs()) {
            return@withContext Result.failure(IllegalStateException("Could not create private evidence storage."))
        }
        val target = File(dir, "$evidenceId.${EvidencePolicy.safeExtension(fileName)}")
        val temp = File(dir, "$evidenceId.part")
        val digest = MessageDigest.getInstance("SHA-256")
        var copied = 0L
        try {
            val input = resolver.openInputStream(uri)
                ?: return@withContext Result.failure(IllegalArgumentException("Could not open the selected file."))
            input.use { source ->
                temp.outputStream().use { sink ->
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        val read = source.read(buffer)
                        if (read < 0) break
                        copied += read
                        if (copied > EvidencePolicy.MAX_SIZE_BYTES) {
                            throw IllegalArgumentException("Evidence must be 5 MB or smaller.")
                        }
                        digest.update(buffer, 0, read)
                        sink.write(buffer, 0, read)
                    }
                }
            }
            val decision = EvidencePolicy.validate(fileName, mimeType, copied)
            if (!decision.accepted) throw IllegalArgumentException(decision.reason ?: "Unsupported evidence file.")
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
            val entity = IncidentEvidenceEntity(
                evidenceId = evidenceId,
                incidentId = incidentId,
                userId = userId,
                fileName = fileName,
                mimeType = mimeType ?: "application/octet-stream",
                sizeBytes = copied,
                sha256 = digest.digest().joinToString("") { "%02x".format(it) },
                localPath = target.absolutePath,
                createdAt = System.currentTimeMillis(),
            )
            db.incidentEvidenceDao().insert(entity)
            audit.log(userId, "evidence_attached", "incident_evidence", evidenceId, detail = "incident=$incidentId; bytes=$copied")
            Result.success(entity.toItem())
        } catch (e: Exception) {
            temp.delete()
            target.delete()
            Result.failure(IllegalArgumentException(e.message ?: "Could not attach evidence.", e))
        }
    }

    suspend fun deleteEvidence(evidenceId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val userId = auth.requireUserId()
        val item = db.incidentEvidenceDao().getOwned(evidenceId, userId)
            ?: return@withContext Result.failure(SecurityException("Evidence not found or not owned by this account."))
        db.incidentEvidenceDao().deleteOwned(evidenceId, userId)
        runCatching { File(item.localPath).delete() }
        audit.log(userId, "evidence_deleted", "incident_evidence", evidenceId, detail = "incident=${item.incidentId}")
        Result.success(Unit)
    }

    suspend fun fileFor(evidenceId: String): File? = withContext(Dispatchers.IO) {
        val userId = auth.requireUserId()
        val item = db.incidentEvidenceDao().getOwned(evidenceId, userId) ?: return@withContext null
        val file = File(item.localPath)
        if (file.exists() && file.canonicalPath.startsWith(context.filesDir.canonicalPath + File.separator)) file else null
    }

    suspend fun evidenceForShare(evidenceId: String): Pair<File, String>? {
        val userId = auth.requireUserId()
        val item = db.incidentEvidenceDao().getOwned(evidenceId, userId) ?: return null
        val file = File(item.localPath)
        if (!file.exists()) return null
        return file to item.mimeType
    }

    suspend fun deleteFilesForIncident(incidentId: String) = withContext(Dispatchers.IO) {
        val userId = auth.currentUserId ?: return@withContext
        val dir = File(context.filesDir, "evidence/$userId/$incidentId")
        if (dir.canonicalPath.startsWith(context.filesDir.canonicalPath + File.separator)) {
            dir.deleteRecursively()
        }
    }

    suspend fun deleteAllFilesForUser() = withContext(Dispatchers.IO) {
        val userId = auth.currentUserId ?: return@withContext
        val dir = File(context.filesDir, "evidence/$userId")
        if (dir.canonicalPath.startsWith(context.filesDir.canonicalPath + File.separator)) {
            dir.deleteRecursively()
        }
    }

    /**
     * Deletes all private evidence files for a known owner. Used during account
     * deletion after the database row has been removed and the session cleared.
     */
    suspend fun deleteAllFilesForOwner(userId: String) = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "evidence/$userId")
        if (dir.canonicalPath.startsWith(context.filesDir.canonicalPath + File.separator)) {
            dir.deleteRecursively()
        }
    }

    private fun sanitizeDisplayName(raw: String): String {
        val name = raw.substringAfterLast('/').substringAfterLast('\\')
            .replace(Regex("[\\u0000-\\u001F]"), "")
            .trim()
        return name.take(100).ifBlank { "evidence" }
    }
}

private fun IncidentEvidenceEntity.toItem() = EvidenceItem(
    evidenceId = evidenceId,
    fileName = fileName,
    mimeType = mimeType,
    sizeBytes = sizeBytes,
    sha256 = sha256,
    createdAt = createdAt,
)

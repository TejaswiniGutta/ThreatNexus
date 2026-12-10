package com.threatnexus.app.data.repo

import androidx.room.withTransaction
import com.threatnexus.app.core.security.AuthPolicy
import com.threatnexus.app.core.security.PasswordHasher
import com.threatnexus.app.core.security.SecureTokenStore
import com.threatnexus.app.data.db.ThreatNexusDatabase
import com.threatnexus.app.data.entity.AccountEntity
import com.threatnexus.app.data.entity.ProfileEntity
import com.threatnexus.app.data.entity.SessionEntity
import com.threatnexus.app.domain.model.Profile
import com.threatnexus.app.domain.model.newId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface AuthState {
    data object Loading : AuthState
    data object LoggedOut : AuthState
    data class LoggedIn(val profile: Profile, val sessionExpiresAt: Long) : AuthState
}

class NotAuthenticatedException : IllegalStateException("No active session")
class AuthorizationException(message: String) : SecurityException(message)

class AuthRepository(
    private val db: ThreatNexusDatabase,
    private val tokenStore: SecureTokenStore,
    private val audit: AuditRepository,
) {
    private val _state = MutableStateFlow<AuthState>(AuthState.Loading)
    val state: StateFlow<AuthState> = _state.asStateFlow()

    private var currentToken: String? = null

    val currentUserId: String?
        get() = (_state.value as? AuthState.LoggedIn)?.profile?.userId

    fun requireUserId(): String = currentUserId ?: throw NotAuthenticatedException()

    fun currentProfile(): Profile? = (_state.value as? AuthState.LoggedIn)?.profile

    suspend fun restoreSession() {
        val token = tokenStore.read()
        if (token == null) {
            _state.value = AuthState.LoggedOut
            return
        }
        val now = System.currentTimeMillis()
        db.sessionDao().purgeExpired(now)
        val hash = AuthPolicy.hashToken(token)
        val session = db.sessionDao().getByTokenHash(hash)
        if (session == null || !AuthPolicy.isSessionValid(now, session.createdAt, session.lastSeenAt)) {
            tokenStore.clear()
            currentToken = null
            _state.value = AuthState.LoggedOut
            return
        }
        val account = db.accountDao().get(session.userId)
        val profile = db.profileDao().get(session.userId)
        if (account == null || profile == null) {
            tokenStore.clear()
            _state.value = AuthState.LoggedOut
            return
        }
        val newExpiry = minOf(now + AuthPolicy.SESSION_IDLE_MS, session.createdAt + AuthPolicy.SESSION_ABSOLUTE_MS)
        db.sessionDao().touch(session.sessionId, now, newExpiry)
        currentToken = token
        _state.value = AuthState.LoggedIn(profile.toModel(), newExpiry)
    }

    suspend fun validateSession() {
        val loggedIn = _state.value as? AuthState.LoggedIn ?: return
        val token = currentToken ?: run {
            _state.value = AuthState.LoggedOut
            return
        }
        val now = System.currentTimeMillis()
        val hash = AuthPolicy.hashToken(token)
        val session = db.sessionDao().getByTokenHash(hash)
        if (session == null || !AuthPolicy.isSessionValid(now, session.createdAt, session.lastSeenAt)) {
            tokenStore.clear()
            currentToken = null
            _state.value = AuthState.LoggedOut
            return
        }
        val newExpiry = minOf(now + AuthPolicy.SESSION_IDLE_MS, session.createdAt + AuthPolicy.SESSION_ABSOLUTE_MS)
        db.sessionDao().touch(session.sessionId, now, newExpiry)
        if (loggedIn.sessionExpiresAt != newExpiry) {
            _state.value = loggedIn.copy(sessionExpiresAt = newExpiry)
        }
    }

    suspend fun register(emailRaw: String, displayNameRaw: String, password: CharArray): Result<Profile> {
        val email = AuthPolicy.normalizeEmail(emailRaw)
        val name = displayNameRaw.trim()
        AuthPolicy.validateEmail(email).let { if (!it.valid) return Result.failure(IllegalArgumentException(it.message)) }
        AuthPolicy.validateDisplayName(name).let { if (!it.valid) return Result.failure(IllegalArgumentException(it.message)) }
        AuthPolicy.validateRegistrationPassword(password, email).let {
            if (!it.valid) return Result.failure(IllegalArgumentException(it.message))
        }
        if (db.accountDao().getByEmail(email) != null || db.profileDao().getByEmail(email) != null) {
            return Result.failure(IllegalArgumentException("An account with this email already exists on this device."))
        }
        val stored = PasswordHasher.create(password)
        val now = System.currentTimeMillis()
        val userId = newId("usr")
        val profile = ProfileEntity(
            userId = userId,
            email = email,
            displayName = name,
            createdAt = now,
            updatedAt = now,
            isAdmin = false,
            privacyAcceptedAt = now,
        )
        val account = AccountEntity(
            userId = userId,
            email = email,
            passwordHash = stored.hashBase64,
            passwordSalt = stored.saltBase64,
            iterations = stored.iterations,
            createdAt = now,
        )
        db.withTransaction {
            db.profileDao().upsert(profile)
            db.accountDao().upsert(account)
        }
        audit.log(userId, "register", "account", userId)
        createSession(userId, profile)
        return Result.success(profile.toModel())
    }

    suspend fun login(emailRaw: String, password: CharArray): Result<Profile> {
        val email = AuthPolicy.normalizeEmail(emailRaw)
        if (email.isEmpty() || password.isEmpty()) {
            return Result.failure(IllegalArgumentException("Email and password are required."))
        }
        val account = db.accountDao().getByEmail(email)
            ?: return Result.failure(IllegalArgumentException("Invalid email or password."))
        val now = System.currentTimeMillis()
        if (account.lockedUntil != null && account.lockedUntil > now) {
            val seconds = ((account.lockedUntil - now) / 1000).coerceAtLeast(1)
            return Result.failure(IllegalStateException("Too many failed attempts. Try again in ${seconds}s."))
        }
        val stored = PasswordHasher.StoredPassword(account.passwordHash, account.passwordSalt, account.iterations)
        val ok = PasswordHasher.verify(password, stored)
        if (!ok) {
            val attempts = account.failedAttempts + 1
            val lockedUntil = if (attempts >= AuthPolicy.MAX_FAILED_ATTEMPTS) now + AuthPolicy.LOCKOUT_MS else null
            db.accountDao().updateLockout(account.userId, if (lockedUntil != null) 0 else attempts, lockedUntil)
            audit.log(account.userId, "login", "session", null, "failure", "invalid credentials")
            return Result.failure(IllegalArgumentException("Invalid email or password."))
        }
        db.accountDao().updateLockout(account.userId, 0, null)
        val profile = db.profileDao().get(account.userId)
            ?: return Result.failure(IllegalStateException("Account profile is unavailable."))
        createSession(account.userId, profile)
        return Result.success(profile.toModel())
    }

    /**
     * Resets the local password after the configured recovery service has
     * verified an OTP. The OTP itself is never stored or logged. All sessions
     * for the account are revoked and lockout counters are cleared.
     */
    suspend fun resetPasswordAfterOtp(emailRaw: String, newPassword: CharArray): Result<Unit> {
        val email = AuthPolicy.normalizeEmail(emailRaw)
        AuthPolicy.validateEmail(email).let {
            if (!it.valid) return Result.failure(IllegalArgumentException(it.message))
        }
        AuthPolicy.validateRegistrationPassword(newPassword, email).let {
            if (!it.valid) return Result.failure(IllegalArgumentException(it.message))
        }
        val account = db.accountDao().getByEmail(email)
            ?: return Result.failure(IllegalStateException("No local account exists for this email on this device."))
        db.profileDao().get(account.userId)
            ?: return Result.failure(IllegalStateException("Account profile is unavailable."))
        val stored = PasswordHasher.create(newPassword)
        db.withTransaction {
            db.accountDao().updatePassword(
                userId = account.userId,
                hash = stored.hashBase64,
                salt = stored.saltBase64,
                iterations = stored.iterations,
            )
            db.sessionDao().deleteAllForUser(account.userId)
        }
        if (currentUserId == account.userId) {
            tokenStore.clear()
            currentToken = null
            _state.value = AuthState.LoggedOut
        }
        audit.log(account.userId, "password_reset", "account", account.userId, detail = "recovery=otp")
        return Result.success(Unit)
    }

    private suspend fun createSession(userId: String, profile: ProfileEntity) {
        val token = AuthPolicy.newSessionToken()
        val now = System.currentTimeMillis()
        val expiresAt = now + AuthPolicy.SESSION_IDLE_MS
        val session = SessionEntity(
            sessionId = newId("ses"),
            userId = userId,
            tokenHash = AuthPolicy.hashToken(token),
            createdAt = now,
            lastSeenAt = now,
            expiresAt = expiresAt,
        )
        db.sessionDao().purgeExpired(now)
        db.sessionDao().insert(session)
        tokenStore.save(token)
        currentToken = token
        _state.value = AuthState.LoggedIn(profile.toModel(), expiresAt)
        audit.log(userId, "login", "session", session.sessionId)
    }

    suspend fun logout() {
        val userId = currentUserId
        currentToken?.let { db.sessionDao().deleteByTokenHash(AuthPolicy.hashToken(it)) }
        tokenStore.clear()
        currentToken = null
        _state.value = AuthState.LoggedOut
        if (userId != null) audit.log(userId, "logout", "session")
    }

    suspend fun logoutOtherSessions() {
        val token = currentToken ?: throw NotAuthenticatedException()
        val userId = requireUserId()
        db.sessionDao().deleteOthers(userId, AuthPolicy.hashToken(token))
        audit.log(userId, "logout_other_sessions", "session")
    }

    /**
     * Re-verifies the signed-in user's password for a destructive action.
     * Does not change lockout counters or create a session.
     */
    suspend fun verifyCurrentPassword(password: CharArray): Boolean {
        val userId = requireUserId()
        val account = db.accountDao().get(userId) ?: return false
        val stored = PasswordHasher.StoredPassword(account.passwordHash, account.passwordSalt, account.iterations)
        return PasswordHasher.verify(password, stored)
    }

    suspend fun deleteAccount(password: CharArray): Result<Unit> {
        val userId = requireUserId()
        val account = db.accountDao().get(userId)
            ?: return Result.failure(IllegalStateException("Account not found."))
        val stored = PasswordHasher.StoredPassword(account.passwordHash, account.passwordSalt, account.iterations)
        if (!PasswordHasher.verify(password, stored)) {
            return Result.failure(IllegalArgumentException("Password is incorrect."))
        }
        db.withTransaction {
            db.sessionDao().deleteAllForUser(userId)
            db.scanFindingDao().deleteAllForUser(userId)
            db.scanDao().deleteAllForUser(userId)
            db.incidentEvidenceDao().deleteAllForUser(userId)
            db.incidentEventDao().deleteAllForUser(userId)
            db.incidentDao().deleteAllForUser(userId)
            db.riskScoreDao().deleteAllForUser(userId)
            db.hardeningControlDao().deleteAllForUser(userId)
            db.notificationDao().deleteAllForUser(userId)
            db.auditLogDao().deleteAllForUser(userId)
            db.accountDao().delete(account)
            db.profileDao().delete(userId)
        }
        tokenStore.clear()
        currentToken = null
        _state.value = AuthState.LoggedOut
        return Result.success(Unit)
    }

    suspend fun auditLog(userId: String, action: String, resourceType: String, resourceId: String? = null, detail: String = "") {
        audit.log(userId, action, resourceType, resourceId, detail = detail)
    }
}

private fun ProfileEntity.toModel() = Profile(
    userId = userId,
    displayName = displayName,
    email = email,
    createdAt = createdAt,
    isAdmin = isAdmin,
)

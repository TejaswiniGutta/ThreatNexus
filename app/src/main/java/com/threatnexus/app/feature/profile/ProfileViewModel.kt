package com.threatnexus.app.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.threatnexus.app.core.di.AppContainer
import com.threatnexus.app.core.di.ThemeMode
import com.threatnexus.app.data.repo.AuthState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ProfileUi(
    val auth: AuthState = AuthState.Loading,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val busy: Boolean = false,
    val error: String? = null,
    val notice: String? = null,
)

class ProfileViewModel(private val container: AppContainer) : ViewModel() {
    private val auth = container.authRepository
    private val evidenceRepository = container.evidenceRepository
    private val preferences = container.preferences

    private val _busy = MutableStateFlow(false)
    private val _error = MutableStateFlow<String?>(null)
    private val _notice = MutableStateFlow<String?>(null)

    val ui: StateFlow<ProfileUi> = combine(
        auth.state,
        preferences.themeMode,
        _busy,
        _error,
        _notice,
    ) { authState, theme, busy, error, notice ->
        ProfileUi(authState, theme, busy, error, notice)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        ProfileUi(auth = auth.state.value, themeMode = preferences.themeMode.value),
    )

    fun setTheme(mode: ThemeMode) {
        preferences.setThemeMode(mode)
    }

    fun signOut() {
        if (_busy.value) return
        _busy.value = true
        viewModelScope.launch {
            auth.logout()
            container.clearTransientArtifacts()
            _busy.value = false
        }
    }

    fun signOutOtherSessions() {
        if (_busy.value) return
        _busy.value = true
        _error.value = null
        _notice.value = null
        viewModelScope.launch {
            runCatching { auth.logoutOtherSessions() }
                .onSuccess { _notice.value = "Other sessions on this device have been signed out." }
                .onFailure { _error.value = it.message ?: "Could not sign out other sessions." }
            _busy.value = false
        }
    }

    fun deleteAccount(password: CharArray) {
        if (_busy.value) {
            password.fill('\u0000')
            return
        }
        if (password.isEmpty()) {
            password.fill('\u0000')
            _error.value = "Enter your password to confirm account deletion."
            return
        }
        val userId = auth.currentUserId
        if (userId == null) {
            password.fill('\u0000')
            _error.value = "No active session."
            return
        }
        _busy.value = true
        _error.value = null
        _notice.value = null
        viewModelScope.launch {
            val verified = runCatching { auth.verifyCurrentPassword(password) }
                .getOrElse {
                    _error.value = it.message ?: "Could not verify the password."
                    false
                }
            if (!verified) {
                password.fill('\u0000')
                _error.value = "Password is incorrect. Account was not deleted."
                _busy.value = false
                return@launch
            }
            // Delete private files after the password check but before the
            // account row disappears, so cancellation of this scope cannot
            // leave orphaned evidence behind.
            evidenceRepository.deleteAllFilesForOwner(userId)
            container.clearTransientArtifacts()
            val result = runCatching { auth.deleteAccount(password) }
            password.fill('\u0000')
            result
                .onSuccess { outcome ->
                    outcome.onFailure {
                        _error.value = it.message ?: "Could not delete the account."
                    }
                }
                .onFailure {
                    _error.value = it.message ?: "Could not delete the account."
                }
            _busy.value = false
        }
    }

    fun clearMessages() {
        _error.value = null
        _notice.value = null
    }
}

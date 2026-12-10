package com.threatnexus.app.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.threatnexus.app.core.di.AppContainer
import com.threatnexus.app.core.security.AuthPolicy
import com.threatnexus.app.core.security.OtpChannel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AuthUiState(
    val loading: Boolean = false,
    val error: String? = null,
    val notice: String? = null,
    val otpSent: Boolean = false,
    val otpDestination: String = "",
    val resetComplete: Boolean = false,
)

class AuthViewModel(container: AppContainer) : ViewModel() {
    private val auth = container.authRepository
    private val otp = container.otpRepository
    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun login(email: String, password: CharArray) {
        if (_uiState.value.loading) return
        _uiState.value = AuthUiState(loading = true)
        viewModelScope.launch {
            val result = withContext(Dispatchers.Default) { auth.login(email, password) }
            password.fill('\u0000')
            result.onSuccess {
                _uiState.value = AuthUiState()
            }.onFailure {
                _uiState.value = AuthUiState(error = it.message ?: "Sign-in failed.")
            }
        }
    }

    fun register(email: String, displayName: String, password: CharArray, confirm: CharArray) {
        if (_uiState.value.loading) return
        if (!password.contentEquals(confirm)) {
            password.fill('\u0000')
            confirm.fill('\u0000')
            _uiState.value = AuthUiState(error = "Passwords do not match.")
            return
        }
        confirm.fill('\u0000')
        _uiState.value = AuthUiState(loading = true)
        viewModelScope.launch {
            val result = withContext(Dispatchers.Default) { auth.register(email, displayName, password) }
            password.fill('\u0000')
            result.onSuccess {
                _uiState.value = AuthUiState()
            }.onFailure {
                _uiState.value = AuthUiState(error = it.message ?: "Registration failed.")
            }
        }
    }

    /** Sends an OTP to an email address or an international phone number. */
    fun requestOtp(destinationRaw: String) {
        if (_uiState.value.loading) return
        val validation = AuthPolicy.validateOtpDestination(destinationRaw)
        val target = validation.target
        if (target == null) {
            _uiState.value = AuthUiState(error = validation.message ?: "Enter a valid email address or phone number.")
            return
        }
        if (!otp.isConfigured) {
            _uiState.value = AuthUiState(
                error = "Password reset is not configured in this build. The app administrator must set the OTP endpoints and public client key in local.properties, then rebuild.",
            )
            return
        }
        _uiState.value = AuthUiState(loading = true)
        viewModelScope.launch {
            val result = otp.request(target)
            result.onSuccess {
                _uiState.value = AuthUiState(
                    notice = if (target.channel == OtpChannel.EMAIL) {
                        "OTP request accepted. Check your email for the code."
                    } else {
                        "OTP request accepted. Check your SMS messages for the code."
                    },
                    otpSent = true,
                    otpDestination = target.destination,
                )
            }.onFailure {
                _uiState.value = AuthUiState(error = it.message ?: "Could not request an OTP.")
            }
        }
    }

    /**
     * Verifies the OTP with the recovery service, then updates the matching
     * local account password. The OTP is held only in the caller's String and
     * is never persisted.
     */
    fun verifyOtpAndReset(otpCode: String, password: CharArray, confirm: CharArray) {
        val snapshot = _uiState.value
        if (snapshot.loading) {
            password.fill('\u0000')
            confirm.fill('\u0000')
            return
        }
        if (!snapshot.otpSent || snapshot.otpDestination.isBlank()) {
            password.fill('\u0000')
            confirm.fill('\u0000')
            _uiState.value = snapshot.copy(error = "Request an OTP before setting a new password.")
            return
        }
        if (!password.contentEquals(confirm)) {
            password.fill('\u0000')
            confirm.fill('\u0000')
            _uiState.value = snapshot.copy(error = "Passwords do not match.")
            return
        }
        confirm.fill('\u0000')
        val validation = AuthPolicy.validateOtpDestination(snapshot.otpDestination)
        val target = validation.target
        if (target == null) {
            password.fill('\u0000')
            _uiState.value = snapshot.copy(error = validation.message ?: "The OTP destination is invalid.")
            return
        }
        val emailHint = if (target.channel == OtpChannel.EMAIL) target.destination else ""
        val passwordCheck = AuthPolicy.validateRegistrationPassword(password, emailHint)
        if (!passwordCheck.valid) {
            password.fill('\u0000')
            _uiState.value = snapshot.copy(error = passwordCheck.message)
            return
        }
        _uiState.value = snapshot.copy(loading = true, error = null, notice = null)
        viewModelScope.launch {
            var failure: String? = null
            try {
                otp.verify(target, otpCode.trim())
                    .onSuccess { verifiedEmail ->
                        auth.resetPasswordAfterOtp(verifiedEmail, password).onFailure {
                            failure = it.message ?: "Could not update the local password."
                        }
                    }
                    .onFailure {
                        failure = it.message ?: "The OTP could not be verified."
                    }
            } finally {
                password.fill('\u0000')
            }
            if (failure == null) {
                _uiState.value = AuthUiState(
                    notice = "Password reset complete. Sign in with your new password.",
                    resetComplete = true,
                )
            } else {
                // Keep the OTP step active so the user can retry without requesting a new code.
                _uiState.value = snapshot.copy(loading = false, error = failure, notice = null)
            }
        }
    }

    fun cancelReset() {
        _uiState.value = AuthUiState()
    }

    fun clearResetComplete() {
        _uiState.value = _uiState.value.copy(resetComplete = false)
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null, notice = null)
    }
}

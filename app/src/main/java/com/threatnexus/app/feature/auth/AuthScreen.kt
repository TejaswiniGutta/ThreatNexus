package com.threatnexus.app.feature.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.threatnexus.app.ui.appViewModel
import com.threatnexus.app.ui.components.ErrorBanner
import com.threatnexus.app.ui.components.NoticeBanner
import com.threatnexus.app.ui.components.SectionCard
import com.threatnexus.app.ui.components.ThreatNexusMark

private enum class AuthMode { SIGN_IN, REGISTER, RESET }

@Composable
fun AuthScreen(modifier: Modifier = Modifier) {
    val vm = appViewModel { AuthViewModel(it) }
    val state by vm.uiState.collectAsState()
    var mode by remember { mutableStateOf(AuthMode.SIGN_IN) }
    var email by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var acknowledged by remember { mutableStateOf(false) }
    var resetDestination by remember { mutableStateOf("") }
    var resetOtp by remember { mutableStateOf("") }
    var resetPassword by remember { mutableStateOf("") }
    var resetConfirm by remember { mutableStateOf("") }
    var showResetPassword by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current

    fun clearSecrets() {
        password = ""
        confirm = ""
        showPassword = false
        resetOtp = ""
        resetPassword = ""
        resetConfirm = ""
        showResetPassword = false
    }

    fun leaveReset() {
        mode = AuthMode.SIGN_IN
        resetOtp = ""
        resetPassword = ""
        resetConfirm = ""
        vm.cancelReset()
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) clearSecrets()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            clearSecrets()
        }
    }

    LaunchedEffect(state.resetComplete) {
        if (state.resetComplete) {
            mode = AuthMode.SIGN_IN
            resetDestination = ""
            clearSecrets()
            vm.clearResetComplete()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                        MaterialTheme.colorScheme.background,
                    ),
                ),
            )
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ThreatNexusMark(size = 72)
            Spacer(Modifier.height(16.dp))
            Text("ThreatNexus", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            Text(
                "Detect. Analyze. Defend.",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                letterSpacing = MaterialTheme.typography.titleMedium.letterSpacing,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "A private, on-device security operations workspace.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))

            SectionCard {
                if (mode == AuthMode.RESET) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Reset password", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { leaveReset(); clearSecrets() }) { Text("Back") }
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        if (mode == AuthMode.REGISTER) {
                            OutlinedButton(onClick = { mode = AuthMode.SIGN_IN; vm.clearError(); clearSecrets() }) { Text("Sign in") }
                            Spacer(Modifier.width(8.dp))
                            Button(onClick = {}) { Text("Create account") }
                        } else {
                            Button(onClick = {}) { Text("Sign in") }
                            Spacer(Modifier.width(8.dp))
                            OutlinedButton(onClick = { mode = AuthMode.REGISTER; vm.clearError(); clearSecrets() }) { Text("Create account") }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))

                when (mode) {
                    AuthMode.SIGN_IN -> {
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it; vm.clearError() },
                            label = { Text("Email") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                        )
                        Spacer(Modifier.height(10.dp))
                        PasswordField(
                            value = password,
                            onValueChange = { password = it; vm.clearError() },
                            label = "Password",
                            visible = showPassword,
                            onToggleVisibility = { showPassword = !showPassword },
                            imeAction = ImeAction.Done,
                            onDone = {
                                focus.clearFocus()
                                vm.login(email, password.toCharArray())
                            },
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(
                                onClick = {
                                    vm.clearError()
                                    resetDestination = email.trim()
                                    resetOtp = ""
                                    resetPassword = ""
                                    resetConfirm = ""
                                    mode = AuthMode.RESET
                                },
                            ) { Text("Forgot password?") }
                        }
                        if (state.error != null) ErrorBanner(state.error ?: "")
                        if (state.notice != null) {
                            Spacer(Modifier.height(8.dp))
                            NoticeBanner(state.notice ?: "")
                        }
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = {
                                focus.clearFocus()
                                vm.login(email, password.toCharArray())
                            },
                            enabled = !state.loading && email.isNotBlank() && password.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                        ) {
                            if (state.loading) {
                                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                Spacer(Modifier.width(10.dp))
                            }
                            Text("Sign in")
                        }
                    }

                    AuthMode.REGISTER -> {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it; vm.clearError() },
                            label = { Text("Display name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it; vm.clearError() },
                            label = { Text("Email") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                        )
                        Spacer(Modifier.height(10.dp))
                        PasswordField(
                            value = password,
                            onValueChange = { password = it; vm.clearError() },
                            label = "Password",
                            visible = showPassword,
                            onToggleVisibility = { showPassword = !showPassword },
                            imeAction = ImeAction.Next,
                            supportingText = "At least 12 characters. Prefer a unique passphrase.",
                        )
                        Spacer(Modifier.height(10.dp))
                        PasswordField(
                            value = confirm,
                            onValueChange = { confirm = it; vm.clearError() },
                            label = "Confirm password",
                            visible = showPassword,
                            onToggleVisibility = { showPassword = !showPassword },
                            imeAction = ImeAction.Done,
                            onDone = {
                                focus.clearFocus()
                                if (acknowledged) vm.register(email, name, password.toCharArray(), confirm.toCharArray())
                            },
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = acknowledged, onCheckedChange = { acknowledged = it })
                            Text(
                                "I understand this account is stored on this device. Password recovery uses a verified OTP when the recovery service is configured.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (state.error != null) {
                            Spacer(Modifier.height(12.dp))
                            ErrorBanner(state.error ?: "")
                        }
                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = {
                                focus.clearFocus()
                                vm.register(email, name, password.toCharArray(), confirm.toCharArray())
                            },
                            enabled = !state.loading && email.isNotBlank() && password.isNotEmpty() &&
                                name.isNotBlank() && confirm.isNotEmpty() && acknowledged,
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                        ) {
                            if (state.loading) {
                                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                Spacer(Modifier.width(10.dp))
                            }
                            Text("Create local account")
                        }
                    }

                    AuthMode.RESET -> {
                        if (!state.otpSent) {
                            Text(
                                "Enter the email address or international phone number linked to your local account. " +
                                    "The configured recovery service will send a one-time code.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = resetDestination,
                                onValueChange = { resetDestination = it; vm.clearError() },
                                label = { Text("Email or phone number") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Done),
                                supportingText = { Text("Phone example: +14155550123") },
                                keyboardActions = KeyboardActions(onDone = {
                                    focus.clearFocus()
                                    vm.requestOtp(resetDestination)
                                }),
                            )
                            if (state.error != null) {
                                Spacer(Modifier.height(12.dp))
                                ErrorBanner(state.error ?: "")
                            }
                            Spacer(Modifier.height(14.dp))
                            Button(
                                onClick = {
                                    focus.clearFocus()
                                    vm.requestOtp(resetDestination)
                                },
                                enabled = !state.loading && resetDestination.isNotBlank(),
                                modifier = Modifier.fillMaxWidth().height(50.dp),
                            ) {
                                if (state.loading) {
                                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                    Spacer(Modifier.width(10.dp))
                                }
                                Text("Send OTP")
                            }
                            TextButton(onClick = { leaveReset(); clearSecrets() }) { Text("Back to sign in") }
                        } else {
                            Text(
                                "OTP sent to ${state.otpDestination}. Enter the code and choose a new password.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = resetOtp,
                                onValueChange = { value ->
                                    resetOtp = value.filter { it.isDigit() }.take(10)
                                    vm.clearError()
                                },
                                label = { Text("One-time code") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Next),
                            )
                            Spacer(Modifier.height(10.dp))
                            PasswordField(
                                value = resetPassword,
                                onValueChange = { resetPassword = it; vm.clearError() },
                                label = "New password",
                                visible = showResetPassword,
                                onToggleVisibility = { showResetPassword = !showResetPassword },
                                imeAction = ImeAction.Next,
                                supportingText = "At least 12 characters. Prefer a unique passphrase.",
                            )
                            Spacer(Modifier.height(10.dp))
                            PasswordField(
                                value = resetConfirm,
                                onValueChange = { resetConfirm = it; vm.clearError() },
                                label = "Confirm new password",
                                visible = showResetPassword,
                                onToggleVisibility = { showResetPassword = !showResetPassword },
                                imeAction = ImeAction.Done,
                                onDone = {
                                    focus.clearFocus()
                                    vm.verifyOtpAndReset(resetOtp, resetPassword.toCharArray(), resetConfirm.toCharArray())
                                },
                            )
                            if (state.error != null) {
                                Spacer(Modifier.height(12.dp))
                                ErrorBanner(state.error ?: "")
                            }
                            Spacer(Modifier.height(14.dp))
                            Button(
                                onClick = {
                                    focus.clearFocus()
                                    vm.verifyOtpAndReset(resetOtp, resetPassword.toCharArray(), resetConfirm.toCharArray())
                                },
                                enabled = !state.loading && resetOtp.length >= 4 &&
                                    resetPassword.isNotEmpty() && resetConfirm.isNotEmpty(),
                                modifier = Modifier.fillMaxWidth().height(50.dp),
                            ) {
                                if (state.loading) {
                                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                    Spacer(Modifier.width(10.dp))
                                }
                                Text("Verify OTP & set password")
                            }
                            Row {
                                TextButton(
                                    onClick = {
                                        vm.cancelReset()
                                        resetOtp = ""
                                        resetPassword = ""
                                        resetConfirm = ""
                                    },
                                ) { Text("Use a different email or phone") }
                                TextButton(onClick = { leaveReset(); clearSecrets() }) { Text("Back to sign in") }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Lock, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Privacy by design", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Analysis, accounts, incidents, and reports stay on this device. Password reset is the only network feature: " +
                        "it sends your email address or phone number to the configured OTP service over HTTPS and verifies the code. " +
                        "OTPs and passwords are never stored or logged, and passwords are hashed with PBKDF2. " +
                        "If no recovery service is configured, no code can be sent.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun PasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    visible: Boolean,
    onToggleVisibility: () -> Unit,
    imeAction: ImeAction,
    supportingText: String? = null,
    onDone: () -> Unit = {},
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = onToggleVisibility) {
                Icon(
                    if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = if (visible) "Hide password" else "Show password",
                )
            }
        },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = imeAction),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        supportingText = supportingText?.let { { Text(it) } },
    )
}

package com.threatnexus.app.feature.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.threatnexus.app.BuildConfig
import com.threatnexus.app.core.di.ThemeMode
import com.threatnexus.app.core.util.formatDateTime
import com.threatnexus.app.data.repo.AuthState
import com.threatnexus.app.ui.appViewModel
import com.threatnexus.app.ui.components.ErrorBanner
import com.threatnexus.app.ui.components.InfoRow
import com.threatnexus.app.ui.components.NoticeBanner
import com.threatnexus.app.ui.components.PageHeader
import com.threatnexus.app.ui.components.SectionCard
import com.threatnexus.app.ui.theme.Danger
import com.threatnexus.app.ui.theme.Info
import com.threatnexus.app.ui.theme.Warn

@Composable
fun ProfileScreen() {
    val vm = appViewModel { ProfileViewModel(it) }
    val ui by vm.ui.collectAsState()
    val loggedIn = ui.auth as? AuthState.LoggedIn

    var showDeleteDialog by remember { mutableStateOf(false) }
    var deletePassword by remember { mutableStateOf("") }
    var showDeletePassword by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                deletePassword = ""
                showDeletePassword = false
                showDeleteDialog = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            deletePassword = ""
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            PageHeader(
                "Profile & Settings",
                "Manage this on-device account, appearance, and local data.",
            )
        }
        if (loggedIn == null) {
            item {
                SectionCard {
                    Text("No active session.", style = MaterialTheme.typography.bodyMedium)
                }
            }
            return@LazyColumn
        }

        if (ui.error != null) {
            item {
                Column {
                    ErrorBanner(ui.error ?: "")
                    TextButton(onClick = vm::clearMessages) { Text("Dismiss") }
                }
            }
        }
        if (ui.notice != null) {
            item {
                Column {
                    NoticeBanner(ui.notice ?: "")
                    TextButton(onClick = vm::clearMessages) { Text("Dismiss") }
                }
            }
        }

        item {
            SectionCard(title = "Account") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Person, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(loggedIn.profile.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(loggedIn.profile.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(12.dp))
                InfoRow("Member since", formatDateTime(loggedIn.profile.createdAt))
                InfoRow("Role", if (loggedIn.profile.isAdmin) "Administrator" else "Standard user")
                InfoRow("Session expires", formatDateTime(loggedIn.sessionExpiresAt))
                Spacer(Modifier.height(6.dp))
                Text(
                    "Local account. Password reset uses a verified OTP sent by the configured recovery service. Signing out does not delete data.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            SectionCard(title = "Sessions") {
                Text(
                    "Sessions expire after 60 minutes of inactivity or 24 hours in total. Signing out on this device removes its session token from the Android Keystore-backed store.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = vm::signOut, enabled = !ui.busy) {
                        if (ui.busy) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(6.dp))
                        } else {
                            Icon(Icons.Rounded.Logout, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                        }
                        Text("Sign out")
                    }
                    OutlinedButton(onClick = vm::signOutOtherSessions, enabled = !ui.busy) {
                        Text("Sign out other sessions")
                    }
                }
            }
        }

        item {
            SectionCard(title = "Appearance") {
                Text(
                    "The theme is stored locally. System follows the Android dark-mode setting.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = ui.themeMode == mode,
                            onClick = { vm.setTheme(mode) },
                            label = {
                                Text(
                                    when (mode) {
                                        ThemeMode.SYSTEM -> "System"
                                        ThemeMode.DARK -> "Dark"
                                        ThemeMode.LIGHT -> "Light"
                                    },
                                )
                            },
                        )
                    }
                }
            }
        }

        item {
            SectionCard(title = "Privacy & data retention") {
                PrivacyLine("Network access is used only for password-reset OTP. Accounts, scans, incidents, evidence, scores, and reports are processed on this device.")
                PrivacyLine("Application backup is disabled. There is no server-side copy of your records; password reset depends on the configured OTP service.")
                PrivacyLine("Message content is not stored by default. If you opt in, only a redacted preview is retained.")
                PrivacyLine("Evidence files are private to the app, limited to 5 MB, and hashed with SHA-256. Remove them when no longer needed.")
                PrivacyLine("Deleting your account removes its database records, private evidence files, and cached reports.")
                PrivacyLine("Reports you exported to Downloads/ThreatNexus are outside the app's control and remain until you delete them.")
            }
        }

        item {
            SectionCard(title = "Security model & limitations") {
                PrivacyLine("URL and message analysis is heuristic and explainable. No URL is opened or fetched; no message attachment is downloaded.")
                PrivacyLine("No threat-intelligence service is configured, so verdicts are not confirmed indicators of compromise.")
                PrivacyLine("No machine-learning model is used, and no accuracy, precision, or recall figure is claimed.")
                PrivacyLine("The Cyber Safety Score uses self-reported hardening controls. Its formula is provisional and not an audit or certification.")
                PrivacyLine("This app is not antivirus, EDR, a VPN, or a replacement for professional incident response.")
            }
        }

        item {
            SectionCard(title = "About") {
                InfoRow("Application", "ThreatNexus")
                InfoRow("Version", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                InfoRow("Package", BuildConfig.APPLICATION_ID)
                InfoRow("Network access", "Password-reset OTP only (HTTPS)")
                InfoRow("Administration", "Not included; no role escalation path")
            }
        }

        item {
            SectionCard(title = "Delete account") {
                Text(
                    "Deleting the account permanently removes all local records for this user. This action cannot be undone, and no recovery is possible.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { showDeleteDialog = true },
                    enabled = !ui.busy,
                ) {
                    Icon(Icons.Rounded.DeleteForever, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Delete my account")
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Security, null, tint = Info, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    "ThreatNexus · Detect. Analyze. Defend.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = {
                showDeleteDialog = false
                deletePassword = ""
                showDeletePassword = false
            },
            icon = { Icon(Icons.Rounded.DeleteForever, null, tint = Danger) },
            title = { Text("Delete account permanently?") },
            text = {
                Column {
                    Text(
                        "All scans, incidents, timeline events, evidence files, controls, scores, and audit records for this account will be removed. Exported reports in Downloads are not deleted.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = deletePassword,
                        onValueChange = { deletePassword = it },
                        label = { Text("Password") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        visualTransformation = if (showDeletePassword) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                        trailingIcon = {
                            IconButton(onClick = { showDeletePassword = !showDeletePassword }) {
                                Icon(
                                    if (showDeletePassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showDeletePassword) "Hide password" else "Show password",
                                )
                            }
                        },
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Lock, null, tint = Warn, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Enter your current password to confirm. It is verified locally and not stored.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.deleteAccount(deletePassword.toCharArray())
                        deletePassword = ""
                        showDeletePassword = false
                        showDeleteDialog = false
                    },
                    enabled = deletePassword.isNotEmpty() && !ui.busy,
                ) { Text("Delete account", color = Danger) }
            },
            dismissButton = {
                TextButton(onClick = {
                    deletePassword = ""
                    showDeletePassword = false
                    showDeleteDialog = false
                }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun PrivacyLine(text: String) {
    Row(Modifier.padding(vertical = 3.dp)) {
        Icon(Icons.Rounded.Info, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

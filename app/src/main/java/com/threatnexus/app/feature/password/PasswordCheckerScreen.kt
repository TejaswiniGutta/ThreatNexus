package com.threatnexus.app.feature.password

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import com.threatnexus.app.core.security.PasswordChecker
import com.threatnexus.app.core.security.PasswordResult
import com.threatnexus.app.ui.components.PageHeader
import com.threatnexus.app.ui.components.SectionCard
import com.threatnexus.app.ui.theme.Danger
import com.threatnexus.app.ui.theme.Safe
import com.threatnexus.app.ui.theme.Warn

@Composable
fun PasswordCheckerScreen(modifier: Modifier = Modifier) {
    var password by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    val result = remember(password) { if (password.isEmpty()) null else PasswordChecker.check(password) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                password = ""
                visible = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            password = ""
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            PageHeader(
                "Password Strength Checker",
                "Local-only evaluation. Nothing is transmitted, stored, logged, or exported.",
            )
        }
        item {
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Lock, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Your password never leaves this screen", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Evaluation happens in memory on this device. The field is cleared when the app is backgrounded or you leave this screen. " +
                        "The checker never writes the password to the database, logs, clipboard, or reports. Network access is used only for password-reset OTP over HTTPS and never receives this password.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
            SectionCard(title = "Evaluate a password") {
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    trailingIcon = {
                        IconButton(onClick = { visible = !visible }) {
                            Icon(
                                if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (visible) "Hide password" else "Show password",
                            )
                        }
                    },
                    supportingText = { Text("Use 12+ characters; a long, unique passphrase is usually best.") },
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { password = ""; visible = false }) { Text("Clear") }
                }
                Spacer(Modifier.height(14.dp))
                if (result == null) {
                    Text(
                        "Start typing to see local heuristic feedback. This is an estimate, not a safety guarantee.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    StrengthResult(result)
                }
            }
        }
        item {
            SectionCard(title = "Practical guidance") {
                listOf(
                    "Use a password manager to generate and remember unique passwords; protect it with a strong master passphrase and MFA.",
                    "Prefer long passphrases you can type accurately. Length matters more than clever character substitutions.",
                    "Enable multi-factor authentication, preferably a passkey or authenticator app rather than SMS.",
                    "Never reuse a password across important accounts, and change any password involved in a breach.",
                    "A high score here cannot detect reuse, breach exposure, phishing, or a compromised device.",
                ).forEach {
                    Row(Modifier.padding(vertical = 4.dp)) {
                        Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(it, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun StrengthResult(result: PasswordResult) {
    val color = when {
        result.score >= 85 -> Safe
        result.score >= 50 -> Warn
        else -> Danger
    }
    Text("${result.strengthLabel} · ${result.score}/100", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = color)
    Spacer(Modifier.height(8.dp))
    LinearProgressIndicator(
        progress = { result.score / 100f },
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp),
        color = color,
        trackColor = MaterialTheme.colorScheme.surfaceVariant,
    )
    Spacer(Modifier.height(12.dp))
    Box(
        Modifier
            .fillMaxWidth()
            .background(color.copy(alpha = 0.10f), RoundedCornerShape(10.dp))
            .padding(10.dp),
    ) {
        Text(
            "This estimate is based on length, character variety, common patterns, and repetition. A high score does not guarantee safety.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Spacer(Modifier.height(12.dp))
    Text("Findings", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    result.feedback.forEach {
        Text("• $it", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 2.dp))
    }
    if (result.suggestions.isNotEmpty()) {
        Spacer(Modifier.height(10.dp))
        Text("Suggestions", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        result.suggestions.forEach {
            Text("• $it", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 2.dp))
        }
    }
}

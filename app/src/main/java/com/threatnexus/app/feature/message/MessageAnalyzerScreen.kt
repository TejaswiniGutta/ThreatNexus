package com.threatnexus.app.feature.message

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.threatnexus.app.core.util.formatDateTime
import com.threatnexus.app.domain.model.ScanRecord
import com.threatnexus.app.domain.model.Verdict
import com.threatnexus.app.ui.appViewModel
import com.threatnexus.app.ui.components.AnalysisResultCard
import com.threatnexus.app.ui.components.EmptyState
import com.threatnexus.app.ui.components.ErrorBanner
import com.threatnexus.app.ui.components.FindingRow
import com.threatnexus.app.ui.components.PageHeader
import com.threatnexus.app.ui.components.SectionCard
import com.threatnexus.app.ui.components.VerdictPill

@Composable
fun MessageAnalyzerScreen(modifier: Modifier = Modifier) {
    val vm = appViewModel { MessageAnalyzerViewModel(it) }
    val ui by vm.ui.collectAsState()
    val history by vm.history.collectAsState()
    val filter by vm.filter.collectAsState()
    val query by vm.query.collectAsState()
    var input by remember { mutableStateOf("") }
    var storePreview by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<ScanRecord?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            PageHeader(
                "Suspicious Message Analyzer",
                "Rule-based detection of urgency, impersonation, credential, and payment lures.",
            )
        }
        item {
            SectionCard(title = "Privacy before you paste") {
                Text(
                    "Analysis runs entirely on this device. Message content is never sent to a server, logged, or included in reports. " +
                        "By default, only scan metadata is stored; if you enable the option below, a short preview is stored with links, email addresses, and long numbers redacted.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = storePreview, onCheckedChange = { storePreview = it })
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("Store a redacted preview in history", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Off by default. Full message content is never stored.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        item {
            SectionCard(title = "Analyze a message") {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it; vm.clearError() },
                    label = { Text("Paste the suspicious message") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                    isError = ui.error != null,
                )
                if (ui.error != null) {
                    Spacer(Modifier.height(10.dp))
                    ErrorBanner(ui.error ?: "")
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Heuristics only — no trained machine-learning model is used or claimed. Detection cannot confirm intent; it highlights patterns that warrant verification.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = { vm.analyze(input, storePreview) },
                        enabled = !ui.loading && input.isNotBlank(),
                    ) {
                        if (ui.loading) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text("Analyze")
                    }
                    OutlinedButton(
                        onClick = {
                            input = ""
                            vm.clearResult()
                        },
                        enabled = !ui.loading,
                    ) { Text("Clear") }
                }
            }
        }
        if (ui.outcome != null) {
            item { AnalysisResultCard(ui.outcome!!.result, analyzedAt = System.currentTimeMillis()) }
            item {
                SectionCard(title = "Recommended actions") {
                    val malicious = ui.outcome!!.result.verdict == Verdict.MALICIOUS
                    val items = if (malicious) {
                        listOf(
                            "Do not click links, reply, call numbers in the message, or send money or codes.",
                            "Preserve the message as evidence, then report and delete it.",
                            "If you already interacted, change affected passwords from a trusted device, revoke sessions, and enable MFA.",
                            "Contact the impersonated organization using a number or app you obtained independently.",
                        )
                    } else {
                        listOf(
                            "Verify unexpected requests through an official app or a known phone number.",
                            "Never share passwords, one-time codes, or recovery codes by message.",
                            "Treat payment-method changes and urgency as reasons to slow down.",
                        )
                    }
                    items.forEach {
                        Row(Modifier.padding(vertical = 4.dp)) {
                            Text("•", color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text(it, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
        item {
            SectionCard(title = "Message history") {
                OutlinedTextField(
                    value = query,
                    onValueChange = vm::setQuery,
                    label = { Text("Search previews") },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = filter == null, onClick = { vm.setFilter(null) }, label = { Text("All") })
                    FilterChip(selected = filter == Verdict.SAFE, onClick = { vm.setFilter(Verdict.SAFE) }, label = { Text("Low") })
                    FilterChip(selected = filter == Verdict.SUSPICIOUS, onClick = { vm.setFilter(Verdict.SUSPICIOUS) }, label = { Text("Suspicious") })
                    FilterChip(selected = filter == Verdict.MALICIOUS, onClick = { vm.setFilter(Verdict.MALICIOUS) }, label = { Text("Malicious") })
                }
                Spacer(Modifier.height(8.dp))
                if (history.isEmpty()) {
                    EmptyState(
                        title = if (query.isBlank() && filter == null) "No message scans yet" else "No matching scans",
                        message = if (query.isBlank() && filter == null) {
                            "Paste a suspicious message to create a rule-based assessment. Full content is not stored."
                        } else {
                            "Adjust the search text or verdict filter."
                        },
                        icon = Icons.Rounded.Sms,
                    )
                } else {
                    history.forEach { scan ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { vm.openScan(scan.scanId) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(scan.inputPreview, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                                Text(
                                    "${formatDateTime(scan.createdAt)} · risk ${scan.riskLevel.name}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            VerdictPill(scan.verdict)
                            IconButton(onClick = { deleteTarget = scan }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete scan")
                            }
                        }
                    }
                }
            }
        }
        item {
            Text(
                "This analyzer never replies, clicks links, downloads attachments, or performs any action on the message. Verdicts are heuristic indicators, not measured model accuracy.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 12.dp),
            )
        }
    }

    if (ui.selectedScan != null) {
        val scan = ui.selectedScan!!
        AlertDialog(
            onDismissRequest = vm::dismissScan,
            title = { Text("Scan detail") },
            text = {
                Column {
                    Text(scan.inputPreview, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    VerdictPill(scan.verdict)
                    Spacer(Modifier.height(8.dp))
                    Text(scan.explanation, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    if (scan.findings.isEmpty()) {
                        Text("No stored findings.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        scan.findings.forEach { FindingRow(it) }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(formatDateTime(scan.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = { TextButton(onClick = vm::dismissScan) { Text("Close") } },
        )
    }

    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete scan record?") },
            text = { Text("This removes the scan and its indicators from your history. It cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    deleteTarget?.let { vm.deleteScan(it.scanId) }
                    deleteTarget = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } },
        )
    }
}

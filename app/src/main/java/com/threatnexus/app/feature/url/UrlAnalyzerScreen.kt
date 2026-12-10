package com.threatnexus.app.feature.url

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.threatnexus.app.core.util.formatDateTime
import com.threatnexus.app.domain.model.ScanRecord
import com.threatnexus.app.domain.model.Verdict
import com.threatnexus.app.ui.appViewModel
import com.threatnexus.app.ui.components.AnalysisResultCard
import com.threatnexus.app.ui.components.EmptyState
import com.threatnexus.app.ui.components.ErrorBanner
import com.threatnexus.app.ui.components.FindingRow
import com.threatnexus.app.ui.components.LoadingState
import com.threatnexus.app.ui.components.PageHeader
import com.threatnexus.app.ui.components.SectionCard
import com.threatnexus.app.ui.components.VerdictPill

@Composable
fun UrlAnalyzerScreen(modifier: Modifier = Modifier) {
    val vm = appViewModel { UrlAnalyzerViewModel(it) }
    val ui by vm.ui.collectAsState()
    val history by vm.history.collectAsState()
    val filter by vm.filter.collectAsState()
    val query by vm.query.collectAsState()
    var input by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<ScanRecord?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            PageHeader(
                "URL Threat Analyzer",
                "Passive, explainable analysis. Submitted URLs are never opened or fetched.",
            )
        }
        item {
            SectionCard(title = "Analyze a link") {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it; vm.clearError() },
                    label = { Text("URL (http/https or host)") },
                    placeholder = { Text("https://example.com/login") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = false,
                    maxLines = 3,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                    isError = ui.error != null,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Only http and https are evaluated. The input is normalized and checked for encoding, IDN/lookalike, structure, and social-engineering patterns. No page content is downloaded.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (ui.error != null) {
                    Spacer(Modifier.height(10.dp))
                    ErrorBanner(ui.error ?: "")
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = { vm.analyze(input) },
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
            item {
                AnalysisResultCard(ui.outcome!!.result, analyzedAt = System.currentTimeMillis())
            }
        }
        item {
            SectionCard(title = "Scan history") {
                OutlinedTextField(
                    value = query,
                    onValueChange = vm::setQuery,
                    label = { Text("Search history") },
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
                        title = if (query.isBlank() && filter == null) "No URL scans yet" else "No matching scans",
                        message = if (query.isBlank() && filter == null) {
                            "Analyze a URL to create your first evidence-based record. Results and indicators appear here."
                        } else {
                            "Adjust the search text or verdict filter."
                        },
                        icon = Icons.Rounded.Link,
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
                "Evidence note: heuristic indicators are not confirmed threat intelligence. " +
                    "No external service is configured in this build, so every verdict is based on transparent local rules and must be interpreted with that limitation.",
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VerdictPill(scan.verdict)
                        Text("Risk ${scan.riskLevel.name}", style = MaterialTheme.typography.labelMedium)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(scan.explanation, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    Text(formatDateTime(scan.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(12.dp))
                    if (scan.findings.isEmpty()) {
                        Text("No findings stored for this scan.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        scan.findings.forEach { FindingRow(it) }
                    }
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

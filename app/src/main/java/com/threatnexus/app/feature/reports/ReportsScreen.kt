package com.threatnexus.app.feature.reports

import android.content.Intent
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.threatnexus.app.core.security.ReportFormatter
import com.threatnexus.app.core.util.formatDateTime
import com.threatnexus.app.domain.model.ReportData
import com.threatnexus.app.feature.incident.IncidentStatusPill
import com.threatnexus.app.ui.appViewModel
import com.threatnexus.app.ui.components.EmptyState
import com.threatnexus.app.ui.components.ErrorBanner
import com.threatnexus.app.ui.components.IncidentSeverityPill
import com.threatnexus.app.ui.components.InfoRow
import com.threatnexus.app.ui.components.LoadingState
import com.threatnexus.app.ui.components.NoticeBanner
import com.threatnexus.app.ui.components.PageHeader
import com.threatnexus.app.ui.components.SectionCard
import com.threatnexus.app.ui.components.VerdictPill
import com.threatnexus.app.ui.theme.Info
import com.threatnexus.app.ui.theme.Safe
import com.threatnexus.app.ui.theme.Warn

@Composable
fun ReportsScreen() {
    val vm = appViewModel { ReportsViewModel(it) }
    val ui by vm.ui.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        vm.shareRequests.collect { (file, mimeType) ->
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share ThreatNexus report"))
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            PageHeader(
                "Security Reports",
                "Generate an evidence summary from your own local records. Export or share it only with people you trust.",
            )
        }
        if (ui.loading && ui.report == null) {
            item { LoadingState("Building your report from local records…") }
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
        if (ui.report == null) {
            if (!ui.loading) {
                item {
                    SectionCard {
                        ErrorBanner("No report could be generated from the current session.")
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = vm::load) { Text("Try again") }
                    }
                }
            }
        } else {
            val report = ui.report!!
            item { ReportSummary(report) }
            item {
                SectionCard(title = "Export") {
                    Text(
                        "HTML is a readable, self-contained report. CSV is suitable for spreadsheets. Downloads are written to Downloads/ThreatNexus; sharing uses the system share sheet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = vm::downloadHtml, enabled = ui.busy == null) {
                            Icon(Icons.Rounded.Download, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("HTML")
                        }
                        OutlinedButton(onClick = vm::downloadCsv, enabled = ui.busy == null) {
                            Icon(Icons.Rounded.Download, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("CSV")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = vm::shareHtml, enabled = ui.busy == null) {
                            Icon(Icons.Rounded.Share, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share HTML")
                        }
                        OutlinedButton(onClick = vm::shareCsv, enabled = ui.busy == null) {
                            Icon(Icons.Rounded.Share, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share CSV")
                        }
                    }
                    if (ui.busy != null) {
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Preparing ${ui.busy}…", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = vm::load, enabled = !ui.loading && ui.busy == null) {
                        Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Regenerate from latest records")
                    }
                }
            }
            item { ScoreSection(report) }
            item { RecommendationsSection(report) }
            item {
                SectionCard(title = "Scan summary (${report.scans.size})") {
                    if (report.scans.isEmpty()) {
                        EmptyState(
                            title = "No scans in this report",
                            message = "Analyze a URL or message to add heuristic evidence before exporting.",
                            icon = Icons.Rounded.Description,
                        )
                    } else {
                        report.scans.take(12).forEach { scan ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(scan.inputPreview, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                                    Text(
                                        "${scan.type.name} · ${formatDateTime(scan.createdAt)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                VerdictPill(scan.verdict)
                            }
                        }
                        if (report.scans.size > 12) {
                            Text(
                                "Showing 12 of ${report.scans.size} scans. The exported file contains all records.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            item {
                SectionCard(title = "Incident summary (${report.incidents.size})") {
                    if (report.incidents.isEmpty()) {
                        EmptyState(
                            title = "No incidents in this report",
                            message = "Incident records, status history, and recommendations will appear here.",
                        )
                    } else {
                        report.incidents.forEach { incident ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(incident.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                                    Text(
                                        "${incident.category.name} · ${formatDateTime(incident.updatedAt)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IncidentStatusPill(incident.status)
                                Spacer(Modifier.width(6.dp))
                                IncidentSeverityPill(incident.severity)
                            }
                        }
                    }
                }
            }
            item {
                SectionCard(title = "Report contents & privacy") {
                    Text(
                        "The report includes scan previews and explanations, incident records, hardening-checklist score categories, and your account email. " +
                            "It never includes passwords, authentication tokens, OTPs, session identifiers, or service secrets. Attached evidence files are not embedded.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Message content is excluded unless you explicitly opted to store a redacted preview. CSV cells are quoted and formula-leading characters are neutralized.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Heuristic scan results are indicators, not confirmed threat intelligence. The score formula is provisional and not externally validated.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Warn,
                    )
                }
            }
        }
    }
}

@Composable
private fun ReportSummary(report: ReportData) {
    SectionCard(title = "Report summary") {
        InfoRow("Report ID", report.reportId)
        InfoRow("Generated", formatDateTime(report.generatedAt))
        InfoRow("Account", report.userEmail)
        InfoRow("Cyber Safety Score", report.score?.total?.let { "$it / 100" } ?: "Not assessed")
        InfoRow("Assessment coverage", "${report.score?.coverage ?: 0}%")
        InfoRow("Formula", report.score?.formulaVersion ?: "not assessed", if (report.score == null) MaterialTheme.colorScheme.onSurfaceVariant else Warn)
        Spacer(Modifier.height(8.dp))
        Text(
            "Generated locally from ${report.scans.size} scans and ${report.incidents.size} incidents, plus your hardening checklist.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ScoreSection(report: ReportData) {
    val score = report.score
    SectionCard(title = "Score breakdown") {
        if (score == null) {
            Text("No score was generated.", style = MaterialTheme.typography.bodySmall)
            return@SectionCard
        }
        score.categories.forEachIndexed { index, category ->
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(category.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        category.evidence,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    category.score?.toString() ?: "Unknown",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        category.score == null -> MaterialTheme.colorScheme.onSurfaceVariant
                        category.score >= 80 -> Safe
                        category.score >= 50 -> Warn
                        else -> MaterialTheme.colorScheme.error
                    },
                )
            }
            if (index < score.categories.lastIndex) Spacer(Modifier.height(8.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(
            score.explanation,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun RecommendationsSection(report: ReportData) {
    val recommendations = ReportFormatter.recommendations(report)
    SectionCard(title = "Recommendations") {
        if (recommendations.isEmpty()) {
            Text("No recommendations were generated.", style = MaterialTheme.typography.bodySmall)
        } else {
            recommendations.forEach {
                Row(Modifier.padding(vertical = 3.dp)) {
                    Text("•", color = Info)
                    Spacer(Modifier.width(8.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

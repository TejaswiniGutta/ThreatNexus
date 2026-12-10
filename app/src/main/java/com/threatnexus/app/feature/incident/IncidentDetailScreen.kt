package com.threatnexus.app.feature.incident

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.threatnexus.app.core.util.formatBytes
import com.threatnexus.app.core.util.formatDateTime
import com.threatnexus.app.data.repo.EvidenceItem
import com.threatnexus.app.domain.model.IncidentEvent
import com.threatnexus.app.domain.model.IncidentStatus
import com.threatnexus.app.ui.appViewModel
import com.threatnexus.app.ui.components.DividerLine
import com.threatnexus.app.ui.components.EmptyState
import com.threatnexus.app.ui.components.ErrorBanner
import com.threatnexus.app.ui.components.IncidentSeverityPill
import com.threatnexus.app.ui.components.InfoRow
import com.threatnexus.app.ui.components.LoadingState
import com.threatnexus.app.ui.components.NoticeBanner
import com.threatnexus.app.ui.components.PageHeader
import com.threatnexus.app.ui.components.SectionCard
import com.threatnexus.app.ui.theme.Danger
import com.threatnexus.app.ui.theme.Warn

@Composable
fun IncidentDetailScreen(
    incidentId: String,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onDeleted: () -> Unit,
) {
    val vm = appViewModel(key = "incident-detail-$incidentId") { IncidentDetailViewModel(it, incidentId) }
    val ui by vm.ui.collectAsState()
    val context = LocalContext.current
    var deleteTargetEvidence by remember { mutableStateOf<EvidenceItem?>(null) }
    var confirmIncidentDelete by remember { mutableStateOf(false) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            vm.attachEvidence(
                uri = uri,
                fileName = displayName(context, uri),
                mimeType = context.contentResolver.getType(uri),
            )
        }
    }

    LaunchedEffect(Unit) {
        vm.deleted.collect { onDeleted() }
    }
    LaunchedEffect(Unit) {
        vm.shareRequests.collect { (file, mimeType) ->
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share evidence"))
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = "Back")
                }
                Spacer(Modifier.width(4.dp))
                Text("Incident detail", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
        }
        if (ui.loading) {
            item { LoadingState("Loading incident…") }
        } else if (ui.incident == null) {
            item {
                SectionCard {
                    ErrorBanner(ui.error ?: "Incident not found.")
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = onBack) { Text("Back to incidents") }
                }
            }
        } else {
            val incident = ui.incident!!
            item {
                PageHeader(incident.title, "${incident.category.displayLabel()} incident")
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IncidentStatusPill(incident.status)
                    IncidentSeverityPill(incident.severity)
                    Spacer(Modifier.weight(1f))
                    OutlinedButton(onClick = { onEdit(incident.incidentId) }) {
                        Icon(Icons.Rounded.Edit, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Edit")
                    }
                }
            }
            if (ui.error != null) {
                item {
                    Column {
                        ErrorBanner(ui.error ?: "")
                        TextButton(onClick = vm::clearError) { Text("Dismiss") }
                    }
                }
            }
            if (ui.notice != null) {
                item {
                    Column {
                        NoticeBanner(ui.notice ?: "")
                        TextButton(onClick = vm::clearNotice) { Text("Dismiss") }
                    }
                }
            }
            item {
                SectionCard(title = "Response status") {
                    Text(
                        "Changing status appends an event to the timeline. Status is a record of your own response, not a claim that the threat is gone.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IncidentStatus.entries.forEach { status ->
                            FilterChip(
                                selected = incident.status == status,
                                onClick = { vm.changeStatus(status) },
                                enabled = !ui.busy,
                                label = { Text(status.displayLabel()) },
                            )
                        }
                    }
                    if (ui.busy) {
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Working…", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            item {
                SectionCard(title = "Summary") {
                    InfoRow("Category", incident.category.displayLabel())
                    InfoRow("Severity", incident.severity.name.lowercase().replaceFirstChar { it.uppercase() })
                    InfoRow("Created", formatDateTime(incident.createdAt))
                    InfoRow("Last updated", formatDateTime(incident.updatedAt))
                    Spacer(Modifier.height(8.dp))
                    DividerLine()
                    Spacer(Modifier.height(10.dp))
                    Text("What happened", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        incident.description.ifBlank { "No description recorded." },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(14.dp))
                    Text("Recommended response", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        incident.recommendedResponse.ifBlank { "No response plan recorded." },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            item {
                SectionCard(
                    title = "Evidence",
                    action = {
                        OutlinedButton(
                            onClick = {
                                filePicker.launch(
                                    arrayOf(
                                        "image/jpeg",
                                        "image/png",
                                        "image/webp",
                                        "application/pdf",
                                        "text/plain",
                                    ),
                                )
                            },
                            enabled = !ui.busy,
                        ) {
                            Icon(Icons.Rounded.AttachFile, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Attach")
                        }
                    },
                ) {
                    Text(
                        "Files are copied into private app storage, hashed with SHA-256, and never uploaded. JPEG, PNG, WebP, PDF, TXT, and LOG up to 5 MB are accepted.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    if (ui.evidence.isEmpty()) {
                        EmptyState(
                            title = "No evidence attached",
                            message = "Screenshots, PDFs, and text logs can support your incident record. Do not attach files containing passwords or authentication codes.",
                            icon = Icons.Rounded.Description,
                        )
                    } else {
                        ui.evidence.forEachIndexed { index, item ->
                            EvidenceRow(
                                item = item,
                                onShare = { vm.shareEvidence(item.evidenceId) },
                                onDelete = { deleteTargetEvidence = item },
                            )
                            if (index < ui.evidence.lastIndex) {
                                Spacer(Modifier.height(6.dp))
                                DividerLine()
                                Spacer(Modifier.height(6.dp))
                            }
                        }
                    }
                }
            }
            item {
                SectionCard(title = "Timeline") {
                    if (ui.events.isEmpty()) {
                        Text("No timeline events yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        ui.events.forEachIndexed { index, event ->
                            TimelineRow(event)
                            if (index < ui.events.lastIndex) {
                                Spacer(Modifier.height(6.dp))
                                DividerLine()
                                Spacer(Modifier.height(6.dp))
                            }
                        }
                    }
                }
            }
            item {
                SectionCard(title = "Danger zone") {
                    Text(
                        "Deleting this incident also deletes its timeline and private evidence files. Export a report first if you need the record.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { confirmIncidentDelete = true },
                        enabled = !ui.busy,
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Delete incident")
                    }
                }
            }
        }
    }

    if (deleteTargetEvidence != null) {
        val target = deleteTargetEvidence!!
        AlertDialog(
            onDismissRequest = { deleteTargetEvidence = null },
            title = { Text("Remove evidence?") },
            text = { Text("This deletes the private copy of \"${target.fileName}\". It cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteEvidence(target.evidenceId)
                    deleteTargetEvidence = null
                }) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { deleteTargetEvidence = null }) { Text("Cancel") } },
        )
    }

    if (confirmIncidentDelete) {
        AlertDialog(
            onDismissRequest = { confirmIncidentDelete = false },
            title = { Text("Delete this incident?") },
            text = { Text("The incident, timeline, evidence records, and private evidence files will be permanently removed.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmIncidentDelete = false
                    vm.deleteIncident()
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmIncidentDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun EvidenceRow(item: EvidenceItem, onShare: () -> Unit, onDelete: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Description, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(item.fileName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(
                "${formatBytes(item.sizeBytes)} · ${formatDateTime(item.createdAt)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "SHA-256 ${item.sha256.take(24)}…",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onShare) {
            Icon(Icons.Rounded.Share, contentDescription = "Share evidence")
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove evidence", tint = Danger)
        }
    }
}

@Composable
private fun TimelineRow(event: IncidentEvent) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(
            Icons.Rounded.History,
            null,
            tint = if (event.eventType == "status_changed") Warn else MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp),
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                event.eventType.replace('_', ' ').replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(event.note, style = MaterialTheme.typography.bodySmall)
            Text(
                formatDateTime(event.createdAt),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun displayName(context: Context, uri: Uri): String {
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst() && !cursor.isNull(0)) return cursor.getString(0)
        }
    }
    return uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { "evidence" } ?: "evidence"
}

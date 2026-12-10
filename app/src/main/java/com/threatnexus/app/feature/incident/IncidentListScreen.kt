package com.threatnexus.app.feature.incident

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.threatnexus.app.core.util.formatDateTime
import com.threatnexus.app.domain.model.Incident
import com.threatnexus.app.domain.model.IncidentCategory
import com.threatnexus.app.domain.model.IncidentSeverity
import com.threatnexus.app.domain.model.IncidentStatus
import com.threatnexus.app.ui.appViewModel
import com.threatnexus.app.ui.components.EmptyState
import com.threatnexus.app.ui.components.ErrorBanner
import com.threatnexus.app.ui.components.IncidentSeverityPill
import com.threatnexus.app.ui.components.PageHeader
import com.threatnexus.app.ui.components.SectionCard
import com.threatnexus.app.ui.navigation.Routes
import com.threatnexus.app.ui.theme.Danger
import com.threatnexus.app.ui.theme.Info
import com.threatnexus.app.ui.theme.Warn

@Composable
fun IncidentListScreen(onNavigate: (String) -> Unit) {
    val vm = appViewModel { IncidentListViewModel(it) }
    val incidents by vm.incidents.collectAsState()
    val query by vm.query.collectAsState()
    val status by vm.status.collectAsState()
    val severity by vm.severity.collectAsState()
    val category by vm.category.collectAsState()
    val error by vm.error.collectAsState()
    var deleteTarget by remember { mutableStateOf<Incident?>(null) }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                PageHeader(
                    "Incident Register",
                    "Document, triage, and track response to security events on this device.",
                )
            }
            item {
                SectionCard(title = "Overview") {
                    Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                        SummaryValue("Recorded", incidents.size.toString(), MaterialTheme.colorScheme.primary)
                        SummaryValue("Open", incidents.count { it.status == IncidentStatus.OPEN }.toString(), Warn)
                        SummaryValue("Investigating", incidents.count { it.status == IncidentStatus.INVESTIGATING }.toString(), Info)
                        SummaryValue("Critical", incidents.count { it.severity == IncidentSeverity.CRITICAL }.toString(), Danger)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Counts reflect the filters below. Every status change creates an append-only timeline event.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item {
                SectionCard(title = "Find an incident") {
                    OutlinedTextField(
                        value = query,
                        onValueChange = vm::setQuery,
                        label = { Text("Search title or description") },
                        leadingIcon = { Icon(Icons.Rounded.Search, null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    FilterRow(label = "Status") {
                        FilterChip(selected = status == null, onClick = { vm.setStatus(null) }, label = { Text("All") })
                        IncidentStatus.entries.forEach { value ->
                            FilterChip(
                                selected = status == value,
                                onClick = { vm.setStatus(if (status == value) null else value) },
                                label = { Text(value.displayLabel()) },
                            )
                        }
                    }
                    FilterRow(label = "Severity") {
                        FilterChip(selected = severity == null, onClick = { vm.setSeverity(null) }, label = { Text("All") })
                        IncidentSeverity.entries.forEach { value ->
                            FilterChip(
                                selected = severity == value,
                                onClick = { vm.setSeverity(if (severity == value) null else value) },
                                label = { Text(value.name.lowercase().replaceFirstChar { it.uppercase() }) },
                            )
                        }
                    }
                    FilterRow(label = "Category") {
                        FilterChip(selected = category == null, onClick = { vm.setCategory(null) }, label = { Text("All") })
                        IncidentCategory.entries.forEach { value ->
                            FilterChip(
                                selected = category == value,
                                onClick = { vm.setCategory(if (category == value) null else value) },
                                label = { Text(value.displayLabel()) },
                            )
                        }
                    }
                    if (query.isNotBlank() || status != null || severity != null || category != null) {
                        TextButton(onClick = vm::clearFilters) { Text("Clear all filters") }
                    }
                }
            }
            if (error != null) {
                item {
                    Column {
                        ErrorBanner(error ?: "")
                        TextButton(onClick = vm::clearError) { Text("Dismiss") }
                    }
                }
            }
            if (incidents.isEmpty()) {
                item {
                    SectionCard {
                        EmptyState(
                            title = if (query.isBlank() && status == null && severity == null && category == null) {
                                "No incidents recorded"
                            } else {
                                "No matching incidents"
                            },
                            message = if (query.isBlank() && status == null && severity == null && category == null) {
                                "Create an incident when something suspicious happens. You can attach evidence, follow suggested response steps, and record each status change."
                            } else {
                                "Adjust or clear the search and filters to see more records."
                            },
                            icon = Icons.Rounded.GppMaybe,
                            actionLabel = if (query.isBlank() && status == null && severity == null && category == null) "New incident" else null,
                            onAction = if (query.isBlank() && status == null && severity == null && category == null) {
                                { onNavigate(Routes.incidentEdit()) }
                            } else {
                                null
                            },
                        )
                    }
                }
            } else {
                items(incidents, key = { it.incidentId }) { incident ->
                    IncidentCard(
                        incident = incident,
                        onOpen = { onNavigate(Routes.incidentDetail(incident.incidentId)) },
                        onDelete = { deleteTarget = incident },
                    )
                }
            }
            item {
                Text(
                    "Suggested response text is general guidance, not legal, financial, or forensic advice. Preserve evidence before deleting anything.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
        }

        ExtendedFloatingActionButton(
            onClick = { onNavigate(Routes.incidentEdit()) },
            icon = { Icon(Icons.Rounded.Add, null) },
            text = { Text("New incident") },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
        )
    }

    if (deleteTarget != null) {
        val target = deleteTarget!!
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete incident?") },
            text = {
                Text(
                    "This permanently removes \"${target.title}\", its timeline, database evidence records, and private evidence files. " +
                        "Export a report first if you need to keep the details.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.delete(target.incidentId)
                    deleteTarget = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SummaryValue(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Column {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = color)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun FilterRow(label: String, content: @Composable () -> Unit) {
    Column(Modifier.padding(top = 4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            content()
        }
    }
}

@Composable
private fun IncidentCard(incident: Incident, onOpen: () -> Unit, onDelete: () -> Unit) {
    Card(
        onClick = onOpen,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(incident.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "Updated ${formatDateTime(incident.updatedAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IncidentSeverityPill(incident.severity)
                Spacer(Modifier.width(2.dp))
                IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete incident")
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IncidentStatusPill(incident.status)
                IncidentCategoryPill(incident.category)
            }
            if (incident.description.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    incident.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                )
            }
        }
    }
}

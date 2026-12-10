package com.threatnexus.app.feature.incident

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
import androidx.compose.material.icons.rounded.AutoAwesome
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.threatnexus.app.data.repo.IncidentPlaybooks
import com.threatnexus.app.domain.model.IncidentCategory
import com.threatnexus.app.domain.model.IncidentSeverity
import com.threatnexus.app.domain.model.IncidentStatus
import com.threatnexus.app.ui.appViewModel
import com.threatnexus.app.ui.components.ErrorBanner
import com.threatnexus.app.ui.components.InfoRow
import com.threatnexus.app.ui.components.LoadingState
import com.threatnexus.app.ui.components.PageHeader
import com.threatnexus.app.ui.components.SectionCard
import com.threatnexus.app.ui.navigation.Routes

@Composable
fun IncidentEditScreen(
    incidentId: String?,
    onBack: () -> Unit,
    onSaved: (String) -> Unit,
) {
    val vm = appViewModel(key = "incident-edit-${incidentId.orEmpty()}") {
        IncidentEditViewModel(it, incidentId)
    }
    val ui by vm.ui.collectAsState()

    LaunchedEffect(Unit) {
        vm.saved.collect { savedId -> onSaved(savedId) }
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
                Text(
                    if (incidentId == null) "New incident" else "Edit incident",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        if (ui.loading) {
            item { LoadingState("Loading incident…") }
        } else {
            item {
                PageHeader(
                    if (incidentId == null) "Record a security incident" else "Update incident details",
                    "Only record facts you can verify. This register stays on this device.",
                )
            }
            item {
                SectionCard(title = "Incident details") {
                    OutlinedTextField(
                        value = ui.title,
                        onValueChange = vm::setTitle,
                        label = { Text("Title") },
                        placeholder = { Text("Unexpected sign-in alert") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        isError = ui.error != null && ui.title.trim().length < 3,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("Category", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        IncidentCategory.entries.forEach { category ->
                            FilterChip(
                                selected = ui.category == category,
                                onClick = { vm.setCategory(category) },
                                label = { Text(category.displayLabel()) },
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Severity", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IncidentSeverity.entries.forEach { severity ->
                            FilterChip(
                                selected = ui.severity == severity,
                                onClick = { vm.setSeverity(severity) },
                                label = { Text(severity.name.lowercase().replaceFirstChar { it.uppercase() }) },
                            )
                        }
                    }
                    if (incidentId != null) {
                        Spacer(Modifier.height(6.dp))
                        Text("Status", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            IncidentStatus.entries.forEach { status ->
                                FilterChip(
                                    selected = ui.status == status,
                                    onClick = { vm.setStatus(status) },
                                    label = { Text(status.displayLabel()) },
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = ui.description,
                        onValueChange = vm::setDescription,
                        label = { Text("What happened?") },
                        placeholder = { Text("What you observed, when, which accounts or devices were involved, and what you did next.") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp),
                        supportingText = { Text("${ui.description.length}/4,000 characters") },
                    )
                }
            }
            item {
                SectionCard(title = "Response plan") {
                    Text(
                        "Add your own response steps. The playbook is generic guidance for the selected category; review it before saving.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = vm::applyPlaybook) {
                        Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Use suggested response")
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = ui.recommendedResponse,
                        onValueChange = vm::setRecommendedResponse,
                        label = { Text("Recommended response") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp),
                        supportingText = { Text("${ui.recommendedResponse.length}/3,000 characters") },
                    )
                }
            }
            item {
                SectionCard(title = "Playbook preview") {
                    Text(
                        IncidentPlaybooks.suggestedResponse(ui.category),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    InfoRow("Evidence", "Attach files after saving the incident")
                    InfoRow("Audit", "Each status change is recorded")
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
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = vm::save,
                        enabled = !ui.saving && ui.title.trim().length >= 3,
                    ) {
                        if (ui.saving) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(if (incidentId == null) "Create incident" else "Save changes")
                    }
                    OutlinedButton(onClick = onBack, enabled = !ui.saving) { Text("Cancel") }
                }
            }
            item {
                Text(
                    "Incidents are scoped to your signed-in account. Deleting your account removes this record from the local database.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(bottom = 12.dp)
                        .fillMaxWidth(),
                )
            }
        }
    }
}

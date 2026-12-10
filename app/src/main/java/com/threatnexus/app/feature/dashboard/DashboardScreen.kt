package com.threatnexus.app.feature.dashboard

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.GppGood
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.threatnexus.app.core.util.formatDateTime
import com.threatnexus.app.domain.model.DashboardData
import com.threatnexus.app.ui.appViewModel
import com.threatnexus.app.ui.components.EmptyState
import com.threatnexus.app.ui.components.IncidentSeverityPill
import com.threatnexus.app.ui.components.LoadingState
import com.threatnexus.app.ui.components.PageHeader
import com.threatnexus.app.ui.components.ScoreGauge
import com.threatnexus.app.ui.components.SectionCard
import com.threatnexus.app.ui.components.StatCard
import com.threatnexus.app.ui.components.VerdictPill
import com.threatnexus.app.ui.navigation.Routes
import com.threatnexus.app.ui.theme.Danger
import com.threatnexus.app.ui.theme.Info
import com.threatnexus.app.ui.theme.Safe
import com.threatnexus.app.ui.theme.Warn

@Composable
fun DashboardScreen(onNavigate: (String) -> Unit, modifier: Modifier = Modifier) {
    val vm = appViewModel { DashboardViewModel(it) }
    val data by vm.data.collectAsState()

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            PageHeader(
                "Welcome, ${vm.profileName}",
                "Detect. Analyze. Defend. · ${formatDateTime(System.currentTimeMillis())}",
            )
        }
        val dashboard = data
        if (dashboard == null) {
            item { LoadingState("Loading your security workspace…") }
        } else {
            if (dashboard.totalScans == 0 && dashboard.incidentCount == 0) {
                item {
                    SectionCard(title = "Your workspace is empty") {
                        Text(
                            "No scans or incidents have been recorded yet. Start with the URL analyzer or document an incident; " +
                                "every number below is calculated from your own records.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onNavigate(Routes.URL) }) { Text("Analyze a URL") }
                            TextButton(onClick = { onNavigate(Routes.INCIDENTS) }) { Text("Record an incident") }
                        }
                    }
                }
            }
            item { ScoreOverview(dashboard, onNavigate) }
            item { StatGrid(dashboard) }
            item { QuickActions(onNavigate) }
            item {
                SectionCard(
                    title = "Recent activity",
                    action = {
                        TextButton(onClick = { onNavigate(Routes.URL) }) { Text("Analyze") }
                    },
                ) {
                    if (dashboard.recentScans.isEmpty()) {
                        EmptyState(
                            title = "No scans yet",
                            message = "Submitted URLs and messages appear here with their verdicts. Message content is not stored unless you opt in.",
                            actionLabel = "Run a scan",
                            onAction = { onNavigate(Routes.URL) },
                        )
                    } else {
                        dashboard.recentScans.forEachIndexed { index, scan ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onNavigate(if (scan.type.name == "MESSAGE") Routes.MESSAGE else Routes.URL) }
                                    .padding(vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    if (scan.type.name == "MESSAGE") Icons.Rounded.Sms else Icons.Rounded.Link,
                                    null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(scan.inputPreview, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                                    Text(
                                        formatDateTime(scan.createdAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                VerdictPill(scan.verdict)
                            }
                            if (index < dashboard.recentScans.lastIndex) {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .padding(start = 28.dp)
                                        .then(Modifier),
                                )
                            }
                        }
                    }
                }
            }
            item {
                SectionCard(title = "Recent incidents") {
                    if (dashboard.recentIncidents.isEmpty()) {
                        EmptyState(
                            title = "No incidents recorded",
                            message = "Document suspicious events with severity, response guidance, and an audited status timeline.",
                            actionLabel = "Open incident register",
                            onAction = { onNavigate(Routes.INCIDENTS) },
                        )
                    } else {
                        dashboard.recentIncidents.forEach { incident ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onNavigate(Routes.incidentDetail(incident.incidentId)) }
                                    .padding(vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.GppBad, null, tint = Warn, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(incident.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                                    Text(
                                        "${incident.status.name} · ${formatDateTime(incident.updatedAt)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IncidentSeverityPill(incident.severity)
                                Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScoreOverview(data: DashboardData, onNavigate: (String) -> Unit) {
    SectionCard(title = "Cyber Safety Score") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ScoreGauge(score = data.score, coverage = data.scoreCoverage)
            Spacer(Modifier.width(18.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (data.score == null) "No assessment yet" else if (data.score >= 80) "Strong evidence base" else if (data.score >= 50) "Room to improve" else "Attention needed",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    if (data.score == null) {
                        "Answer the hardening checklist to establish a score. Unknown categories award no points."
                    } else {
                        "Based only on assessed categories and verified controls. ${data.scoreCoverage}% of the model's weight is covered."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Text("Formula ${data.formulaVersion} · provisional", style = MaterialTheme.typography.labelSmall, color = Warn)
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = { onNavigate(Routes.SCORE) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                    Text("View assessment")
                    Icon(Icons.Rounded.ArrowForward, null, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun StatGrid(data: DashboardData) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val wide = maxWidth >= 620.dp
        val cards = listOf<Triple<String, String, Triple<ImageVector, Color, String?>>>(
            Triple("Total scans", data.totalScans.toString(), Triple(Icons.Rounded.Link, Info, "URL + message")),
            Triple("Low risk", data.safeFindings.toString(), Triple(Icons.Rounded.GppGood, Safe, "heuristic verdicts")),
            Triple("Suspicious", data.suspiciousFindings.toString(), Triple(Icons.Rounded.WarningAmber, Warn, "review evidence")),
            Triple("Potentially malicious", data.maliciousFindings.toString(), Triple(Icons.Rounded.GppBad, Danger, "do not interact")),
            Triple("Open incidents", data.openIncidents.toString(), Triple(Icons.Rounded.GppBad, Warn, "${data.incidentCount} total")),
        )
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            cards.chunked(if (wide) 3 else 2).forEach { rowCards ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    rowCards.forEach { item ->
                        val (label, value, meta) = item
                        val (icon, color, caption) = meta
                        StatCard(
                            label = label,
                            value = value,
                            icon = icon,
                            color = color,
                            caption = caption,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (rowCards.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun QuickActions(onNavigate: (String) -> Unit) {
    val actions = listOf(
        QuickAction("URL analyzer", "Check links safely", Icons.Rounded.Link, Routes.URL),
        QuickAction("Message analyzer", "Spot social engineering", Icons.Rounded.Sms, Routes.MESSAGE),
        QuickAction("Password checker", "Local-only evaluation", Icons.Rounded.Password, Routes.PASSWORD),
        QuickAction("Incidents", "Document and respond", Icons.Rounded.GppBad, Routes.INCIDENTS),
        QuickAction("Reports", "Export your own data", Icons.Rounded.Description, Routes.REPORTS),
        QuickAction("Safety score", "See evidence coverage", Icons.Rounded.Speed, Routes.SCORE),
    )
    SectionCard(title = "Quick access") {
        actions.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { action ->
                    QuickActionCard(action, Modifier.weight(1f)) { onNavigate(action.route) }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

private data class QuickAction(val title: String, val subtitle: String, val icon: ImageVector, val route: String)

@Composable
private fun QuickActionCard(action: QuickAction, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(Modifier.padding(14.dp)) {
            Icon(action.icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(8.dp))
            Text(action.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(action.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

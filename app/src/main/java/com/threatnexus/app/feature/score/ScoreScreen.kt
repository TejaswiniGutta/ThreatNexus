package com.threatnexus.app.feature.score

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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.threatnexus.app.core.security.SafetyScoreCalculator
import com.threatnexus.app.domain.model.ControlStatus
import com.threatnexus.app.domain.model.ScoreCategory
import com.threatnexus.app.ui.appViewModel
import com.threatnexus.app.ui.components.ErrorBanner
import com.threatnexus.app.ui.components.InfoRow
import com.threatnexus.app.ui.components.PageHeader
import com.threatnexus.app.ui.components.ScoreGauge
import com.threatnexus.app.ui.components.SectionCard
import com.threatnexus.app.ui.components.StatusPill
import com.threatnexus.app.ui.theme.Danger
import com.threatnexus.app.ui.theme.Info
import com.threatnexus.app.ui.theme.Safe
import com.threatnexus.app.ui.theme.Warn

@Composable
fun ScoreScreen() {
    val vm = appViewModel { ScoreViewModel(it) }
    val ui by vm.ui.collectAsState()
    val score = ui.score

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            PageHeader("Cyber Safety Score", "Provisional, evidence-based score from on-device data.")
        }
        item {
            SectionCard(title = "Assessment") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ScoreGauge(score = score?.total, coverage = score?.coverage ?: 0, size = 132)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            when {
                                score == null -> "Loading…"
                                score.total == null -> "Not enough evidence"
                                score.total >= 80 -> "Strong"
                                score.total >= 50 -> "Needs improvement"
                                else -> "Attention needed"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { (score?.coverage ?: 0) / 100f },
                            modifier = Modifier.fillMaxWidth().height(6.dp),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "${score?.coverage ?: 0}% coverage · ${score?.formulaVersion ?: SafetyScoreCalculator.FORMULA_VERSION}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            "Provisional, not a certification or audit.",
                            style = MaterialTheme.typography.labelSmall,
                            color = Warn,
                        )
                    }
                }
            }
        }

        item {
            SectionCard(title = "Category evidence") {
                score?.categories?.forEachIndexed { index, category ->
                    CategoryRow(category)
                    if (index < score.categories.lastIndex) Spacer(Modifier.height(8.dp))
                }
                Spacer(Modifier.height(8.dp))
                InfoRow("Last calculated", score?.let { com.threatnexus.app.core.util.formatDateTime(it.calculatedAt) } ?: "—")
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
            SectionCard(title = "Hardening checklist") {
                Text(
                    "Unknown controls are excluded from scoring.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                ControlGroup(
                    title = "Account & password practices · ${SafetyScoreCalculator.CREDENTIAL_WEIGHT}%",
                    keys = SafetyScoreCalculator.credentialControls,
                    ui = ui,
                    onSet = vm::setControl,
                )
                Spacer(Modifier.height(10.dp))
                ControlGroup(
                    title = "Privacy & device hygiene · ${SafetyScoreCalculator.HYGIENE_WEIGHT}%",
                    keys = SafetyScoreCalculator.hygieneControls,
                    ui = ui,
                    onSet = vm::setControl,
                )
            }
        }
    }
}

@Composable
private fun CategoryRow(category: ScoreCategory) {
    val color = when {
        category.score == null -> MaterialTheme.colorScheme.onSurfaceVariant
        category.score >= 80 -> Safe
        category.score >= 50 -> Warn
        else -> Danger
    }
    Row(verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text(category.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(category.evidence, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(10.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                category.score?.toString() ?: "Unknown",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = color,
            )
            Text("weight ${category.weight}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        StatusPill(if (category.assessed) "Assessed" else "Not assessed", if (category.assessed) Info else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ControlGroup(
    title: String,
    keys: List<String>,
    ui: ScoreUi,
    onSet: (String, ControlStatus) -> Unit,
) {
    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(4.dp))
    keys.forEach { key ->
        val label = SafetyScoreCalculator.controlLabels[key] ?: key
        val current = ui.controls[key] ?: ControlStatus.UNKNOWN
        Column(Modifier.padding(vertical = 5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                if (ui.busyControl == key) {
                    CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(6.dp))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ControlStatus.entries.forEach { status ->
                    FilterChip(
                        selected = current == status,
                        onClick = { onSet(key, status) },
                        enabled = ui.busyControl == null,
                        label = { Text(labelForStatus(status)) },
                    )
                }
            }
        }
    }
}

private fun labelForStatus(status: ControlStatus): String = when (status) {
    ControlStatus.YES -> "Yes"
    ControlStatus.NO -> "No"
    ControlStatus.UNKNOWN -> "Not assessed"
}

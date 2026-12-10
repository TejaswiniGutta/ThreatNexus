package com.threatnexus.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.threatnexus.app.core.util.formatDateTime
import com.threatnexus.app.domain.model.AnalysisResult
import com.threatnexus.app.domain.model.ScanFinding
import com.threatnexus.app.ui.theme.Info
import com.threatnexus.app.ui.theme.Warn

@Composable
fun AnalysisResultCard(
    result: AnalysisResult,
    analyzedAt: Long,
    modifier: Modifier = Modifier,
) {
    SectionCard(title = "Analysis result", modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            VerdictPill(result.verdict)
            Spacer(Modifier.width(8.dp))
            RiskPill(result.riskLevel)
            Spacer(Modifier.weight(1f))
            Text("${result.riskScore}/100", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(10.dp))
        Text(result.explanation, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            "${result.engineName} v${result.engineVersion} · ${formatDateTime(analyzedAt)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Info, null, tint = Info, modifier = Modifier.padding(end = 6.dp).height(16.dp).width(16.dp))
            Text(
                "Threat intelligence: ${if (result.threatIntelStatus == "not_configured") "not configured — heuristic evidence only" else result.threatIntelStatus}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (result.findings.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Text("Indicators (${result.findings.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            result.findings.forEach { finding ->
                FindingRow(finding)
            }
        } else {
            Spacer(Modifier.height(12.dp))
            Text(
                "No heuristic indicators were triggered. This is not proof that the target is safe.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Warn.copy(alpha = 0.10f), RoundedCornerShape(10.dp))
                .padding(10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(Icons.Rounded.Info, null, tint = Warn, modifier = Modifier.height(16.dp).width(16.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                "Limitations: ${result.limitations} This tool never opens, executes, or fetches the submitted target.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun FindingRow(finding: ScanFinding) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SeverityPill(finding.severity)
            Spacer(Modifier.width(8.dp))
            Text(finding.indicator, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(2.dp))
        Text(
            finding.detail,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 2.dp),
        )
    }
}

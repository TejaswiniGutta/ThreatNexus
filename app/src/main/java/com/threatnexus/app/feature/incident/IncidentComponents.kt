package com.threatnexus.app.feature.incident

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.threatnexus.app.domain.model.IncidentCategory
import com.threatnexus.app.domain.model.IncidentStatus
import com.threatnexus.app.ui.components.StatusPill
import com.threatnexus.app.ui.theme.Info
import com.threatnexus.app.ui.theme.Safe
import com.threatnexus.app.ui.theme.Teal
import com.threatnexus.app.ui.theme.Warn

fun IncidentCategory.displayLabel(): String = when (this) {
    IncidentCategory.PHISHING -> "Phishing"
    IncidentCategory.MALWARE -> "Malware"
    IncidentCategory.DATA_BREACH -> "Data breach"
    IncidentCategory.ACCOUNT_TAKEOVER -> "Account takeover"
    IncidentCategory.FRAUD -> "Fraud"
    IncidentCategory.PRIVACY -> "Privacy"
    IncidentCategory.OTHER -> "Other"
}

fun IncidentStatus.displayLabel(): String = when (this) {
    IncidentStatus.OPEN -> "Open"
    IncidentStatus.INVESTIGATING -> "Investigating"
    IncidentStatus.CONTAINED -> "Contained"
    IncidentStatus.RESOLVED -> "Resolved"
    IncidentStatus.CLOSED -> "Closed"
}

@Composable
fun IncidentStatusPill(status: IncidentStatus) {
    val color = when (status) {
        IncidentStatus.OPEN -> Warn
        IncidentStatus.INVESTIGATING -> Info
        IncidentStatus.CONTAINED -> Teal
        IncidentStatus.RESOLVED -> Safe
        IncidentStatus.CLOSED -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    StatusPill(status.displayLabel(), color)
}

@Composable
fun IncidentCategoryPill(category: IncidentCategory) {
    StatusPill(category.displayLabel(), MaterialTheme.colorScheme.primary)
}

@Composable
fun statusColor(status: IncidentStatus): Color = when (status) {
    IncidentStatus.OPEN -> Warn
    IncidentStatus.INVESTIGATING -> Info
    IncidentStatus.CONTAINED -> Teal
    IncidentStatus.RESOLVED -> Safe
    IncidentStatus.CLOSED -> MaterialTheme.colorScheme.onSurfaceVariant
}

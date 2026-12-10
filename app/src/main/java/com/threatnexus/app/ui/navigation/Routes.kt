package com.threatnexus.app.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.ui.graphics.vector.ImageVector

object Routes {
    const val DASHBOARD = "dashboard"
    const val URL = "url"
    const val MESSAGE = "message"
    const val PASSWORD = "password"
    const val INCIDENTS = "incidents"
    const val SCORE = "score"
    const val REPORTS = "reports"
    const val PROFILE = "profile"
    const val INCIDENT_DETAIL = "incident/{incidentId}"
    const val INCIDENT_EDIT = "incident-edit?incidentId={incidentId}"
    fun incidentDetail(id: String) = "incident/$id"
    fun incidentEdit(id: String? = null) = "incident-edit?incidentId=${id.orEmpty()}"
}

data class NavItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val group: String,
)

val navItems = listOf(
    NavItem(Routes.DASHBOARD, "Dashboard", Icons.Rounded.Dashboard, "Overview"),
    NavItem(Routes.URL, "URL analyzer", Icons.Rounded.Link, "Analyze"),
    NavItem(Routes.MESSAGE, "Message analyzer", Icons.Rounded.Sms, "Analyze"),
    NavItem(Routes.PASSWORD, "Password checker", Icons.Rounded.Password, "Learn"),
    NavItem(Routes.INCIDENTS, "Incidents", Icons.Rounded.GppMaybe, "Respond"),
    NavItem(Routes.SCORE, "Cyber Safety Score", Icons.Rounded.Speed, "Respond"),
    NavItem(Routes.REPORTS, "Security reports", Icons.Rounded.Description, "Respond"),
    NavItem(Routes.PROFILE, "Profile & settings", Icons.Rounded.Person, "Account"),
)

fun titleForRoute(route: String?): String = when {
    route == null -> "ThreatNexus"
    route == Routes.DASHBOARD -> "Dashboard"
    route == Routes.URL -> "URL Threat Analyzer"
    route == Routes.MESSAGE -> "Suspicious Message Analyzer"
    route == Routes.PASSWORD -> "Password Strength"
    route == Routes.INCIDENTS -> "Incident Management"
    route.startsWith("incident/") -> "Incident Detail"
    route.startsWith("incident-edit") -> "Incident"
    route == Routes.SCORE -> "Cyber Safety Score"
    route == Routes.REPORTS -> "Security Reports"
    route == Routes.PROFILE -> "Profile & Settings"
    else -> "ThreatNexus"
}

val fallbackIcon: ImageVector = Icons.Rounded.SupportAgent

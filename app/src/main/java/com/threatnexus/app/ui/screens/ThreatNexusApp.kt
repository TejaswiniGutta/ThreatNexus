package com.threatnexus.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.threatnexus.app.BuildConfig
import com.threatnexus.app.feature.dashboard.DashboardScreen
import com.threatnexus.app.feature.incident.IncidentDetailScreen
import com.threatnexus.app.feature.incident.IncidentEditScreen
import com.threatnexus.app.feature.incident.IncidentListScreen
import com.threatnexus.app.feature.message.MessageAnalyzerScreen
import com.threatnexus.app.feature.password.PasswordCheckerScreen
import com.threatnexus.app.feature.profile.ProfileScreen
import com.threatnexus.app.feature.reports.ReportsScreen
import com.threatnexus.app.feature.score.ScoreScreen
import com.threatnexus.app.feature.url.UrlAnalyzerScreen
import com.threatnexus.app.ui.components.ThreatNexusMark
import com.threatnexus.app.ui.navigation.NavItem
import com.threatnexus.app.ui.navigation.Routes
import com.threatnexus.app.ui.navigation.navItems
import com.threatnexus.app.ui.navigation.titleForRoute
import kotlinx.coroutines.launch

private val topLevelRoutes: Set<String> = navItems.map { it.route }.toSet()

@Composable
fun ThreatNexusApp() {
    val navController = rememberNavController()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    fun select(route: String) {
        scope.launch { drawerState.close() }
        if (route == currentRoute) return
        if (route in topLevelRoutes) {
            navController.navigate(route) {
                popUpTo(navController.graph.startDestinationId) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        } else {
            navController.navigate(route)
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 840.dp
        if (wide) {
            Row(Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .width(286.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surface),
                ) {
                    DrawerContent(currentRoute = currentRoute, onSelect = ::select)
                }
                androidx.compose.material3.VerticalDivider(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(1.dp),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
                MainScaffold(
                    navController = navController,
                    currentRoute = currentRoute,
                    wide = true,
                    onOpenDrawer = {},
                    onSelect = ::select,
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet {
                        DrawerContent(currentRoute = currentRoute, onSelect = ::select)
                    }
                },
            ) {
                MainScaffold(
                    navController = navController,
                    currentRoute = currentRoute,
                    wide = false,
                    onOpenDrawer = { scope.launch { drawerState.open() } },
                    onSelect = ::select,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScaffold(
    navController: NavHostController,
    currentRoute: String?,
    wide: Boolean,
    onOpenDrawer: () -> Unit,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isTopLevel = currentRoute == null || currentRoute in topLevelRoutes

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
                navigationIcon = {
                    if (!wide) {
                        if (isTopLevel) {
                            IconButton(onClick = onOpenDrawer) {
                                Icon(Icons.Rounded.Menu, contentDescription = "Open navigation")
                            }
                        } else {
                            IconButton(onClick = { navController.navigateUp() }) {
                                Icon(Icons.Rounded.ArrowBack, contentDescription = "Back")
                            }
                        }
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (wide) {
                            ThreatNexusMark(size = 30)
                            Spacer(Modifier.width(10.dp))
                        }
                        Text(
                            titleForRoute(currentRoute),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                },
            )
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Routes.DASHBOARD,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            composable(Routes.DASHBOARD) {
                DashboardScreen(onNavigate = onSelect)
            }
            composable(Routes.URL) {
                UrlAnalyzerScreen()
            }
            composable(Routes.MESSAGE) {
                MessageAnalyzerScreen()
            }
            composable(Routes.PASSWORD) {
                PasswordCheckerScreen()
            }
            composable(Routes.INCIDENTS) {
                IncidentListScreen(onNavigate = onSelect)
            }
            composable(
                route = Routes.INCIDENT_DETAIL,
                arguments = listOf(navArgument("incidentId") { type = NavType.StringType }),
            ) { entry ->
                val incidentId = entry.arguments?.getString("incidentId").orEmpty()
                IncidentDetailScreen(
                    incidentId = incidentId,
                    onBack = { navController.navigateUp() },
                    onEdit = { onSelect(Routes.incidentEdit(it)) },
                    onDeleted = {
                        if (!navController.popBackStack()) {
                            onSelect(Routes.INCIDENTS)
                        }
                    },
                )
            }
            composable(
                route = Routes.INCIDENT_EDIT,
                arguments = listOf(
                    navArgument("incidentId") {
                        type = NavType.StringType
                        defaultValue = ""
                    },
                ),
            ) { entry ->
                val incidentId = entry.arguments?.getString("incidentId")?.takeIf { it.isNotBlank() }
                IncidentEditScreen(
                    incidentId = incidentId,
                    onBack = { navController.navigateUp() },
                    onSaved = { savedId ->
                        navController.navigate(Routes.incidentDetail(savedId)) {
                            popUpTo(Routes.INCIDENTS) { inclusive = false }
                            launchSingleTop = true
                        }
                    },
                )
            }
            composable(Routes.SCORE) {
                ScoreScreen()
            }
            composable(Routes.REPORTS) {
                ReportsScreen()
            }
            composable(Routes.PROFILE) {
                ProfileScreen()
            }
        }
    }
}

@Composable
private fun DrawerContent(currentRoute: String?, onSelect: (String) -> Unit) {
    Column(Modifier.fillMaxHeight()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ThreatNexusMark(size = 42)
            Spacer(Modifier.width(12.dp))
            Column {
                Text("ThreatNexus", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Detect. Analyze. Defend.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 10.dp),
        ) {
            navItems.groupBy { it.group }.forEach { (group, items) ->
                item(key = "group-$group") {
                    Text(
                        group.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 28.dp, top = 12.dp, bottom = 4.dp),
                    )
                }
                items(items, key = { it.route }) { item ->
                    DrawerItem(item, currentRoute == item.route) { onSelect(item.route) }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(Modifier.padding(20.dp)) {
            Text(
                "ON-DEVICE BUILD",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Records stay on-device. Network access is used only for password-reset OTP when configured.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "v${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DrawerItem(item: NavItem, selected: Boolean, onClick: () -> Unit) {
    NavigationDrawerItem(
        label = { Text(item.label) },
        icon = { Icon(item.icon, contentDescription = null) },
        selected = selected,
        onClick = onClick,
        modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding),
    )
}

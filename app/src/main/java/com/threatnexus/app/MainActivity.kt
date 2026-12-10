package com.threatnexus.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.threatnexus.app.data.repo.AuthState
import com.threatnexus.app.feature.auth.AuthScreen
import com.threatnexus.app.ui.LocalAppContainer
import com.threatnexus.app.ui.components.ThreatNexusMark
import com.threatnexus.app.ui.screens.ThreatNexusApp
import com.threatnexus.app.ui.theme.ThreatNexusTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as ThreatNexusApplication
        setContent {
            val themeMode by app.container.preferences.themeMode.collectAsState()
            CompositionLocalProvider(LocalAppContainer provides app.container) {
                ThreatNexusTheme(mode = themeMode) {
                    Root(app = app)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val app = application as ThreatNexusApplication
        app.container.applicationScope.launch {
            runCatching { app.container.authRepository.validateSession() }
        }
    }
}

@Composable
private fun Root(app: ThreatNexusApplication) {
    val state by app.container.authRepository.state.collectAsState()
    when (state) {
        is AuthState.Loading -> Splash()
        is AuthState.LoggedOut -> AuthScreen()
        is AuthState.LoggedIn -> ThreatNexusApp()
    }
}

@Composable
private fun Splash() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            ThreatNexusMark(size = 76)
            Spacer(Modifier.height(18.dp))
            Text("ThreatNexus", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                "Detect. Analyze. Defend.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(24.dp))
            CircularProgressIndicator()
        }
    }
}

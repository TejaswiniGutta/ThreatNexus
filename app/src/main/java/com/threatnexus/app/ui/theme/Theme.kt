package com.threatnexus.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.threatnexus.app.core.di.ThemeMode

private val DarkScheme = darkColorScheme(
    primary = Cyan,
    onPrimary = Color(0xFF001218),
    primaryContainer = Color(0xFF083344),
    onPrimaryContainer = Color(0xFFCFFAFE),
    secondary = Teal,
    onSecondary = Color(0xFF00211F),
    tertiary = Info,
    background = NavyBg,
    onBackground = TextPrimary,
    surface = Surface,
    onSurface = TextPrimary,
    surfaceVariant = CardBg,
    onSurfaceVariant = TextSecondary,
    outline = Border,
    outlineVariant = Color(0xFF1E344D),
    error = Danger,
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF4C1111),
    onErrorContainer = Color(0xFFFECACA),
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF00677A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB8EBF4),
    onPrimaryContainer = Color(0xFF001F26),
    secondary = Color(0xFF00695F),
    onSecondary = Color.White,
    tertiary = Color(0xFF245D9C),
    background = Color(0xFFF2F7FA),
    onBackground = Color(0xFF0B1F2A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0B1F2A),
    surfaceVariant = Color(0xFFE4EEF3),
    onSurfaceVariant = Color(0xFF3F5563),
    outline = Color(0xFF8AA3B2),
    outlineVariant = Color(0xFFC5D6DF),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

@Composable
fun ThreatNexusTheme(mode: ThemeMode = ThemeMode.DARK, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (dark) DarkScheme else LightScheme,
        typography = Typography,
        content = content,
    )
}

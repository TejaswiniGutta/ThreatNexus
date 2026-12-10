package com.threatnexus.app.core.di

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class ThemeMode { SYSTEM, DARK, LIGHT }

class AppPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("tn_prefs", Context.MODE_PRIVATE)
    private val _theme = MutableStateFlow(readTheme())
    val themeMode: StateFlow<ThemeMode> = _theme

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.name).apply()
        _theme.value = mode
    }

    private fun readTheme(): ThemeMode =
        runCatching { ThemeMode.valueOf(prefs.getString(KEY_THEME, ThemeMode.DARK.name) ?: "DARK") }
            .getOrDefault(ThemeMode.DARK)

    companion object {
        private const val KEY_THEME = "theme_mode"
    }
}

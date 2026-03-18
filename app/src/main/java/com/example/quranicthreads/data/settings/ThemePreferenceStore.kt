package com.example.quranicthreads.data.settings

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.quranicthreads.data.model.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.themePreferenceDataStore by preferencesDataStore(name = "theme_preferences")

class ThemePreferenceStore(private val context: Context) {
    private object Keys {
        val selectedTheme = stringPreferencesKey("selected_theme")
        val lastDarkTheme = stringPreferencesKey("last_dark_theme")
    }

    val selectedTheme: Flow<ThemePreference> = context.themePreferenceDataStore.data.map { prefs ->
        prefs[Keys.selectedTheme]?.toThemePreference() ?: ThemePreference.DEEP_OCEAN
    }

    suspend fun setTheme(themePreference: ThemePreference) {
        context.themePreferenceDataStore.edit { prefs ->
            prefs[Keys.selectedTheme] = themePreference.name
            if (themePreference.isDark) {
                prefs[Keys.lastDarkTheme] = themePreference.name
            }
        }
    }

    suspend fun toggleLightDark() {
        val prefs = context.themePreferenceDataStore.data.first()
        val currentTheme = prefs[Keys.selectedTheme]?.toThemePreference() ?: ThemePreference.DEEP_OCEAN
        val lastDarkTheme = prefs[Keys.lastDarkTheme]?.toThemePreference()?.takeIf { it.isDark } ?: ThemePreference.DEEP_OCEAN
        val nextTheme = if (currentTheme == ThemePreference.LIGHT) lastDarkTheme else ThemePreference.LIGHT
        setTheme(nextTheme)
    }

    private fun String.toThemePreference(): ThemePreference? {
        return when (this) {
            "QUIET_NAVY" -> ThemePreference.TRUE_DARK
            else -> runCatching { ThemePreference.valueOf(this) }.getOrNull()
        }
    }
}

package com.example.quranicthreads.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

// ─── Minimal M3 schemes (just to satisfy Scaffold/ripples) ───────────────────
private val m3Dark = darkColorScheme(
    background = DarkAppColors.bg,
    surface    = DarkAppColors.surface,
    primary    = DarkAppColors.primary,
)

private val m3Light = lightColorScheme(
    background = LightAppColors.bg,
    surface    = LightAppColors.surface,
    primary    = LightAppColors.primary,
)

// ─── App Theme ────────────────────────────────────────────────────────────────
@Composable
fun AppTheme(
    isDark: Boolean = true,
    content: @Composable () -> Unit,
) {
    val appColors = if (isDark) DarkAppColors else LightAppColors
    CompositionLocalProvider(LocalAppColors provides appColors) {
        MaterialTheme(
            colorScheme = if (isDark) m3Dark else m3Light,
            content     = content,
        )
    }
}

// Keep the existing name so nothing breaks if referenced elsewhere
@Composable
fun QuranicThreadsTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) = AppTheme(isDark = darkTheme, content = content)

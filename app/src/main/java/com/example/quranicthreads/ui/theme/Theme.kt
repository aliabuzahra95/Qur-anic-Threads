package com.example.quranicthreads.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.example.quranicthreads.data.model.ThemePreference

// ─── Minimal M3 schemes (just to satisfy Scaffold/ripples) ───────────────────
private val m3DeepOcean = darkColorScheme(
    background = DeepOceanAppColors.bg,
    surface    = DeepOceanAppColors.surface,
    primary    = DeepOceanAppColors.primary,
)

private val m3TrueDark = darkColorScheme(
    background = TrueDarkAppColors.bg,
    surface    = TrueDarkAppColors.surface,
    primary    = TrueDarkAppColors.primary,
)

private val m3Light = lightColorScheme(
    background = LightAppColors.bg,
    surface    = LightAppColors.surface,
    primary    = LightAppColors.primary,
)

// ─── App Theme ────────────────────────────────────────────────────────────────
@Composable
fun AppTheme(
    themePreference: ThemePreference = ThemePreference.DEEP_OCEAN,
    content: @Composable () -> Unit,
) {
    val appColors = when (themePreference) {
        ThemePreference.LIGHT -> LightAppColors
        ThemePreference.DEEP_OCEAN -> DeepOceanAppColors
        ThemePreference.TRUE_DARK -> TrueDarkAppColors
    }
    val colorScheme = when (themePreference) {
        ThemePreference.LIGHT -> m3Light
        ThemePreference.DEEP_OCEAN -> m3DeepOcean
        ThemePreference.TRUE_DARK -> m3TrueDark
    }
    CompositionLocalProvider(LocalAppColors provides appColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            content     = content,
        )
    }
}

// Keep the existing name so nothing breaks if referenced elsewhere
@Composable
fun QuranicThreadsTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) = AppTheme(
    themePreference = if (darkTheme) ThemePreference.DEEP_OCEAN else ThemePreference.LIGHT,
    content = content,
)

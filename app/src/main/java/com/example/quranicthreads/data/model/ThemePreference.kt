package com.example.quranicthreads.data.model

enum class ThemePreference(
    val label: String,
) {
    LIGHT("Light"),
    DEEP_OCEAN("Deep Ocean"),
    TRUE_DARK("True Dark");

    val isDark: Boolean
        get() = this != LIGHT
}

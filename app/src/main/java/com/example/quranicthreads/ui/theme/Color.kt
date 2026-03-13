package com.example.quranicthreads.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// ─── AppColors data class ─────────────────────────────────────────────────────
data class AppColors(
    val isDark: Boolean,
    // Backgrounds
    val bg: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val surfaceHigh: Color,
    // Borders
    val border: Color,
    val borderSoft: Color,
    val borderMid: Color,
    val heroBorder: Color,
    // Primary (Blue)
    val primary: Color,
    val primaryDim: Color,
    val primaryGlow: Color,
    val primaryText: Color,
    val primaryBorder: Color,
    val accentBar: Color,
    // Text
    val textPrimary: Color,
    val textBody: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val sectionLabel: Color,
    // Amber
    val amber: Color,
    val amberDim: Color,
    val amberBorder: Color,
    val amberGlow: Color,
    val amberBar: Color,
    // Green
    val green: Color,
    val greenDim: Color,
    val greenBorder: Color,
    val greenBar: Color,
    // Violet
    val violet: Color,
    val violetDim: Color,
    val violetBorder: Color,
    val violetBar: Color,
    // Rose
    val rose: Color,
    val roseDim: Color,
    val roseBar: Color,
    // Misc
    val tensionBg: Color,
    val tensionQuoteBg: Color,
    val progressTrack: Color,
    val arabicOpacity: Color,
    val pillDefault: Color,
    val pillBorderDef: Color,
    val dividerLine: Color,
    val iconBtnBg: Color,
    val iconBtnBorder: Color,
    // Thread tints
    val threadBlueTint: Color,
    val threadGreenTint: Color,
    val threadVioletTint: Color,
)

// ─── Dark Theme ───────────────────────────────────────────────────────────────
val DarkAppColors = AppColors(
    isDark          = true,
    bg              = Color(0xFF090F1D),
    surface         = Color(0xFF101A28),
    surfaceRaised   = Color(0xFF152030),
    surfaceHigh     = Color(0xFF1B2A3C),

    border          = Color(0x12FFFFFF), // rgba(255,255,255,0.07)
    borderSoft      = Color(0x1AFFFFFF), // rgba(255,255,255,0.10)
    borderMid       = Color(0x21FFFFFF), // rgba(255,255,255,0.13)
    heroBorder      = Color(0x21FFFFFF),

    primary         = Color(0xFF5595F0),
    primaryDim      = Color(0x1F5595F0), // rgba(85,149,240,0.12)
    primaryGlow     = Color(0x0F5595F0), // rgba(85,149,240,0.06)
    primaryText     = Color(0xFF78AAFF),
    primaryBorder   = Color(0x475595F0), // rgba(85,149,240,0.28)
    accentBar       = Color(0xB35595F0), // rgba(85,149,240,0.70)

    textPrimary     = Color(0xFFEDF3FC),
    textBody        = Color(0xFFB8CFE6),
    textSecondary   = Color(0xFF8AAAC8),
    textMuted       = Color(0xFF526880),
    sectionLabel    = Color(0xFF7A9ABB),

    amber           = Color(0xFFECAA2E),
    amberDim        = Color(0x1AECAA2E), // rgba(236,170,46,0.10)
    amberBorder     = Color(0x47ECAA2E), // rgba(236,170,46,0.28)
    amberGlow       = Color(0x0DECAA2E), // rgba(236,170,46,0.05)
    amberBar        = Color(0xA6ECAA2E), // rgba(236,170,46,0.65)

    green           = Color(0xFF3ECF96),
    greenDim        = Color(0x173ECF96), // rgba(62,207,150,0.09)
    greenBorder     = Color(0x383ECF96), // rgba(62,207,150,0.22)
    greenBar        = Color(0x8C3ECF96), // rgba(62,207,150,0.55)

    violet          = Color(0xFFA48CF5),
    violetDim       = Color(0x17A48CF5), // rgba(164,140,245,0.09)
    violetBorder    = Color(0x33A48CF5), // rgba(164,140,245,0.20)
    violetBar       = Color(0x99A48CF5), // rgba(164,140,245,0.60)

    rose            = Color(0xFFF07070),
    roseDim         = Color(0x17F07070), // rgba(240,112,112,0.09)
    roseBar         = Color(0x8CF07070), // rgba(240,112,112,0.55)

    tensionBg       = Color(0xF5100A02), // rgba(16,10,2,0.96)
    tensionQuoteBg  = Color(0x06FFFFFF), // rgba(255,255,255,0.025)
    progressTrack   = Color(0x14FFFFFF), // rgba(255,255,255,0.08)
    arabicOpacity   = Color(0x2EFFFFFF), // rgba(255,255,255,0.18)
    pillDefault     = Color(0x0DFFFFFF), // rgba(255,255,255,0.05)
    pillBorderDef   = Color(0x17FFFFFF), // rgba(255,255,255,0.09)
    dividerLine     = Color(0x0FFFFFFF), // rgba(255,255,255,0.06)
    iconBtnBg       = Color(0x0AFFFFFF), // rgba(255,255,255,0.04)
    iconBtnBorder   = Color(0x14FFFFFF), // rgba(255,255,255,0.08)

    threadBlueTint  = Color(0x0E5595F0), // rgba(85,149,240,0.055)
    threadGreenTint = Color(0x0E3ECF96), // rgba(62,207,150,0.055)
    threadVioletTint= Color(0x0DA48CF5), // rgba(164,140,245,0.05)
)

// ─── Light Theme ──────────────────────────────────────────────────────────────
val LightAppColors = AppColors(
    isDark          = false,
    bg              = Color(0xFFF0E9DC),
    surface         = Color(0xFFFDF8F1),
    surfaceRaised   = Color(0xFFF5EDE0),
    surfaceHigh     = Color(0xFFEDE4D5),

    border          = Color(0x2164461E), // rgba(100,70,30,0.13)
    borderSoft      = Color(0x2B64461E), // rgba(100,70,30,0.17)
    borderMid       = Color(0x3864461E), // rgba(100,70,30,0.22)
    heroBorder      = Color(0x3864461E),

    primary         = Color(0xFF2860C8),
    primaryDim      = Color(0x1A2860C8), // rgba(40,96,200,0.10)
    primaryGlow     = Color(0x0D2860C8), // rgba(40,96,200,0.05)
    primaryText     = Color(0xFF1F56B8),
    primaryBorder   = Color(0x402860C8), // rgba(40,96,200,0.25)
    accentBar       = Color(0x8C2860C8), // rgba(40,96,200,0.55)

    textPrimary     = Color(0xFF1C2A3A),
    textBody        = Color(0xFF374D64),
    textSecondary   = Color(0xFF516D88),
    textMuted       = Color(0xFF7A96B0),
    sectionLabel    = Color(0xFF60829E),

    amber           = Color(0xFFB87E00),
    amberDim        = Color(0x17B87E00), // rgba(184,126,0,0.09)
    amberBorder     = Color(0x42B87E00), // rgba(184,126,0,0.26)
    amberGlow       = Color(0x0FB87E00), // rgba(184,126,0,0.06)
    amberBar        = Color(0x8CB87E00), // rgba(184,126,0,0.55)

    green           = Color(0xFF1A9E6E),
    greenDim        = Color(0x171A9E6E), // rgba(26,158,110,0.09)
    greenBorder     = Color(0x381A9E6E), // rgba(26,158,110,0.22)
    greenBar        = Color(0x7F1A9E6E), // rgba(26,158,110,0.50)

    violet          = Color(0xFF7050C8),
    violetDim       = Color(0x177050C8), // rgba(112,80,200,0.09)
    violetBorder    = Color(0x337050C8), // rgba(112,80,200,0.20)
    violetBar       = Color(0x7F7050C8), // rgba(112,80,200,0.50)

    rose            = Color(0xFFCC4444),
    roseDim         = Color(0x17CC4444), // rgba(204,68,68,0.09)
    roseBar         = Color(0x7FCC4444), // rgba(204,68,68,0.50)

    tensionBg       = Color(0xFFFFFAF0),
    tensionQuoteBg  = Color(0x0A64461E), // rgba(100,70,30,0.04)
    progressTrack   = Color(0x2664461E), // rgba(100,70,30,0.15)
    arabicOpacity   = Color(0x331E140A), // rgba(30,20,10,0.20)
    pillDefault     = Color(0x1464461E), // rgba(100,70,30,0.08)
    pillBorderDef   = Color(0x2B64461E), // rgba(100,70,30,0.17)
    dividerLine     = Color(0x2164461E), // rgba(100,70,30,0.13)
    iconBtnBg       = Color(0x1464461E), // rgba(100,70,30,0.08)
    iconBtnBorder   = Color(0x2964461E), // rgba(100,70,30,0.16)

    threadBlueTint  = Color(0x0D2860C8), // rgba(40,96,200,0.05)
    threadGreenTint = Color(0x0D1A9E6E), // rgba(26,158,110,0.05)
    threadVioletTint= Color(0x0D7050C8), // rgba(112,80,200,0.05)
)

// ─── CompositionLocal ─────────────────────────────────────────────────────────
val LocalAppColors = staticCompositionLocalOf { DarkAppColors }

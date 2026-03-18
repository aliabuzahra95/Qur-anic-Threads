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
    val usesNeutralTafsirStyling: Boolean,
    val usesNeutralToolbarStyling: Boolean,
    val editorEyebrow: Color,
)

// ─── Dark Theme ───────────────────────────────────────────────────────────────
val DeepOceanAppColors = AppColors(
    isDark          = true,
    bg              = Color(0xFF050B16),
    surface         = Color(0xFF162233),
    surfaceRaised   = Color(0xFF1C2A3D),
    surfaceHigh     = Color(0xFF23354B),

    border          = Color(0x17FFFFFF), // rgba(255,255,255,0.09)
    borderSoft      = Color(0x24FFFFFF), // rgba(255,255,255,0.14)
    borderMid       = Color(0x30FFFFFF), // rgba(255,255,255,0.19)
    heroBorder      = Color(0x30FFFFFF),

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
    usesNeutralTafsirStyling = false,
    usesNeutralToolbarStyling = false,
    editorEyebrow   = Color(0xFF7A9ABB),
)

val TrueDarkAppColors = AppColors(
    isDark          = true,
    bg              = Color(0xFF080808),
    surface         = Color(0xFF141414),
    surfaceRaised   = Color(0xFF1C1C1C),
    surfaceHigh     = Color(0xFF242424),

    border          = Color(0x12FFFFFF),
    borderSoft      = Color(0x12FFFFFF),
    borderMid       = Color(0x1FFFFFFF),
    heroBorder      = Color(0x0DFFFFFF),

    primary         = Color(0xFF5080D0),
    primaryDim      = Color(0x1A5080D0),
    primaryGlow     = Color(0x115080D0),
    primaryText     = Color(0xFF6D96DE),
    primaryBorder   = Color(0x475080D0),
    accentBar       = Color(0x455080D0),

    textPrimary     = Color(0xFFF0F0F0),
    textBody        = Color(0xFFF0F0F0),
    textSecondary   = Color(0xFF9A9A9A),
    textMuted       = Color(0xFF666666),
    sectionLabel    = Color(0xFF666666),

    amber           = Color(0xFFECAA2E),
    amberDim        = Color(0x1AECAA2E),
    amberBorder     = Color(0x47ECAA2E),
    amberGlow       = Color(0x0DECAA2E),
    amberBar        = Color(0xA6ECAA2E),

    green           = Color(0xFF5CBB8E),
    greenDim        = Color(0x175CBB8E),
    greenBorder     = Color(0x385CBB8E),
    greenBar        = Color(0x8C5CBB8E),

    violet          = Color(0xFF9E8BD1),
    violetDim       = Color(0x179E8BD1),
    violetBorder    = Color(0x339E8BD1),
    violetBar       = Color(0x999E8BD1),

    rose            = Color(0xFFE07D8B),
    roseDim         = Color(0x17E07D8B),
    roseBar         = Color(0x8CE07D8B),

    tensionBg       = Color(0xFF101010),
    tensionQuoteBg  = Color(0x06FFFFFF),
    progressTrack   = Color(0x0FFFFFFF),
    arabicOpacity   = Color(0x309A9A9A),
    pillDefault     = Color(0x0FFFFFFF),
    pillBorderDef   = Color(0x12FFFFFF),
    dividerLine     = Color(0x0FFFFFFF),
    iconBtnBg       = Color(0xFF1C1C1C),
    iconBtnBorder   = Color(0x12FFFFFF),

    threadBlueTint  = Color(0x0A5080D0),
    threadGreenTint = Color(0x0A5CBB8E),
    threadVioletTint= Color(0x0A9E8BD1),
    usesNeutralTafsirStyling = true,
    usesNeutralToolbarStyling = true,
    editorEyebrow   = Color(0xFF6D96DE),
)

val DarkAppColors = DeepOceanAppColors

// ─── Light Theme ──────────────────────────────────────────────────────────────
val LightAppColors = AppColors(
    isDark          = false,
    bg              = Color(0xFFF4F5F7),
    surface         = Color(0xFFFFFFFF),
    surfaceRaised   = Color(0xFFFFFFFF),
    surfaceHigh     = Color(0xFFFFFFFF),

    border          = Color(0x1A1F2937), // rgba(31,41,55,0.10)
    borderSoft      = Color(0x1F1F2937), // rgba(31,41,55,0.12)
    borderMid       = Color(0x291F2937), // rgba(31,41,55,0.16)
    heroBorder      = Color(0x291F2937),

    primary         = Color(0xFF2860C8),
    primaryDim      = Color(0x1A2860C8), // rgba(40,96,200,0.10)
    primaryGlow     = Color(0x0D2860C8), // rgba(40,96,200,0.05)
    primaryText     = Color(0xFF1F56B8),
    primaryBorder   = Color(0x402860C8), // rgba(40,96,200,0.25)
    accentBar       = Color(0x8C2860C8), // rgba(40,96,200,0.55)

    textPrimary     = Color(0xFF161C24),
    textBody        = Color(0xFF2F3945),
    textSecondary   = Color(0xFF465363),
    textMuted       = Color(0xFF687587),
    sectionLabel    = Color(0xFF536173),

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

    tensionBg       = Color(0xFFFFFFFF),
    tensionQuoteBg  = Color(0x081F2937), // rgba(31,41,55,0.03)
    progressTrack   = Color(0x1F1F2937), // rgba(31,41,55,0.12)
    arabicOpacity   = Color(0x2B161C24), // rgba(22,28,36,0.17)
    pillDefault     = Color(0x0F1F2937), // rgba(31,41,55,0.06)
    pillBorderDef   = Color(0x1F1F2937), // rgba(31,41,55,0.12)
    dividerLine     = Color(0x171F2937), // rgba(31,41,55,0.09)
    iconBtnBg       = Color(0x0A1F2937), // rgba(31,41,55,0.04)
    iconBtnBorder   = Color(0x171F2937), // rgba(31,41,55,0.09)

    threadBlueTint  = Color(0x0D2860C8), // rgba(40,96,200,0.05)
    threadGreenTint = Color(0x0D1A9E6E), // rgba(26,158,110,0.05)
    threadVioletTint= Color(0x0D7050C8), // rgba(112,80,200,0.05)
    usesNeutralTafsirStyling = false,
    usesNeutralToolbarStyling = false,
    editorEyebrow   = Color(0xFF536173),
)

// ─── CompositionLocal ─────────────────────────────────────────────────────────
val LocalAppColors = staticCompositionLocalOf { DarkAppColors }

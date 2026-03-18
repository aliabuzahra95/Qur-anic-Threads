package com.example.quranicthreads.ui.theme

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.googlefonts.Font
import androidx.compose.ui.text.googlefonts.GoogleFont
import com.example.quranicthreads.data.model.ArabicFontSizeOption
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.example.quranicthreads.R

// ─── Google Fonts Provider ───────────────────────────────────────────────────
val googleFontProvider = GoogleFont.Provider(
    providerAuthority = "com.google.android.gms.fonts",
    providerPackage   = "com.google.android.gms",
    certificates      = R.array.com_google_android_gms_fonts_certs,
)

// ─── Font Families ────────────────────────────────────────────────────────────
val DmSansFamily = FontFamily(
    Font(googleFont = GoogleFont("DM Sans"), fontProvider = googleFontProvider, weight = FontWeight.Normal),
    Font(googleFont = GoogleFont("DM Sans"), fontProvider = googleFontProvider, weight = FontWeight.Medium),
    Font(googleFont = GoogleFont("DM Sans"), fontProvider = googleFontProvider, weight = FontWeight.SemiBold),
    Font(googleFont = GoogleFont("DM Sans"), fontProvider = googleFontProvider, weight = FontWeight.Bold),
)

val PlayfairFamily = FontFamily(
    Font(googleFont = GoogleFont("Playfair Display"), fontProvider = googleFontProvider, weight = FontWeight.SemiBold),
    Font(googleFont = GoogleFont("Playfair Display"), fontProvider = googleFontProvider, weight = FontWeight.Bold),
)

val AmiriFamily = FontFamily(
    Font(googleFont = GoogleFont("Amiri"), fontProvider = googleFontProvider, weight = FontWeight.Normal),
    Font(googleFont = GoogleFont("Amiri"), fontProvider = googleFontProvider, weight = FontWeight.Normal, style = FontStyle.Italic),
)

val UthmaniHafsFamily = FontFamily(
    androidx.compose.ui.text.font.Font(R.font.uthmani_hafs, weight = FontWeight.Normal),
)

// ─── Type Scale (sp values from spec) ────────────────────────────────────────
object AppType {
    // Screen titles — Playfair Display
    val screenTitle     = androidx.compose.ui.text.TextStyle(fontFamily = PlayfairFamily, fontWeight = FontWeight.Bold, fontSize = 27.sp, letterSpacing = (-0.3).sp)
    val quranTopBar     = androidx.compose.ui.text.TextStyle(fontFamily = PlayfairFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp, letterSpacing = (-0.3).sp)
    val threadDetailTitle = androidx.compose.ui.text.TextStyle(fontFamily = PlayfairFamily, fontWeight = FontWeight.Bold, fontSize = 19.sp, letterSpacing = (-0.2).sp)

    // DM Sans
    val heroName        = androidx.compose.ui.text.TextStyle(fontFamily = DmSansFamily, fontWeight = FontWeight.Bold, fontSize = 24.sp, letterSpacing = (-0.3).sp)
    val cardTitle       = androidx.compose.ui.text.TextStyle(fontFamily = DmSansFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
    val cardSubtitle    = androidx.compose.ui.text.TextStyle(fontFamily = DmSansFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    val bodyText        = androidx.compose.ui.text.TextStyle(fontFamily = DmSansFamily, fontWeight = FontWeight.Normal, fontSize = 13.sp)
    val secondaryText   = androidx.compose.ui.text.TextStyle(fontFamily = DmSansFamily, fontWeight = FontWeight.Normal, fontSize = 12.sp)
    val smallText       = androidx.compose.ui.text.TextStyle(fontFamily = DmSansFamily, fontWeight = FontWeight.Normal, fontSize = 11.sp)
    val sectionHeader   = androidx.compose.ui.text.TextStyle(fontFamily = DmSansFamily, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.1.sp)
    val pillLabel       = androidx.compose.ui.text.TextStyle(fontFamily = DmSansFamily, fontWeight = FontWeight.Medium, fontSize = 11.sp, letterSpacing = 0.2.sp)
    val navLabel        = androidx.compose.ui.text.TextStyle(fontFamily = DmSansFamily, fontWeight = FontWeight.Bold, fontSize = 9.sp, letterSpacing = 0.54.sp)
    val ayahNumber      = androidx.compose.ui.text.TextStyle(fontFamily = DmSansFamily, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, letterSpacing = 0.1.sp)
    val actionPill      = androidx.compose.ui.text.TextStyle(fontFamily = DmSansFamily, fontWeight = FontWeight.Medium, fontSize = 10.5.sp)

    // Amiri
    val arabicAyah      = androidx.compose.ui.text.TextStyle(fontFamily = UthmaniHafsFamily, fontWeight = FontWeight.Normal, fontSize = 26.sp)
    val arabicBismillah = androidx.compose.ui.text.TextStyle(fontFamily = UthmaniHafsFamily, fontWeight = FontWeight.Normal, fontSize = 26.sp)
    val arabicDecorative = androidx.compose.ui.text.TextStyle(fontFamily = AmiriFamily, fontWeight = FontWeight.Normal, fontSize = 28.sp)
    val arabicRoot      = androidx.compose.ui.text.TextStyle(fontFamily = AmiriFamily, fontWeight = FontWeight.Normal, fontSize = 46.sp)
    val arabicSurahName = androidx.compose.ui.text.TextStyle(fontFamily = AmiriFamily, fontWeight = FontWeight.Normal, fontSize = 20.sp)

    fun arabicAyah(size: ArabicFontSizeOption) = arabicAyah.copy(fontSize = size.textSize)
    fun arabicAyah(size: TextUnit): TextStyle = arabicAyah.copy(fontSize = size)
    fun translationBody(size: TextUnit): TextStyle = bodyText.copy(fontSize = size)
}

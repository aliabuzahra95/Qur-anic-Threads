package com.example.quranicthreads.data.model

import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

enum class ArabicFontSizeOption(val label: String, val textSize: TextUnit) {
    XS("XS", 18.sp),
    S("S", 22.sp),
    M("M", 26.sp),
    L("L", 30.sp),
    XL("XL", 34.sp),
    ;

    companion object {
        fun fromPercent(percent: Int): ArabicFontSizeOption {
            return when {
                percent < 78 -> XS
                percent < 93 -> S
                percent < 108 -> M
                percent < 123 -> L
                else -> XL
            }
        }
    }
}

data class ReaderSettings(
    val arabicFontPercent: Int = DEFAULT_FONT_PERCENT,
    val translationFontPercent: Int = DEFAULT_FONT_PERCENT,
    val showTranslation: Boolean = true,
    val tajweedEnabled: Boolean = true,
) {
    val fontSize: ArabicFontSizeOption
        get() = ArabicFontSizeOption.fromPercent(arabicFontPercent)

    val arabicTextSize: TextUnit
        get() = (26f * arabicFontPercent / 100f).sp

    val translationTextSize: TextUnit
        get() = (13f * translationFontPercent / 100f).sp

    companion object {
        const val MIN_FONT_PERCENT = 70
        const val MAX_FONT_PERCENT = 140
        const val DEFAULT_FONT_PERCENT = 100

        fun clampPercent(percent: Int): Int {
            return percent.coerceIn(MIN_FONT_PERCENT, MAX_FONT_PERCENT)
        }
    }
}

data class TajweedAnnotation(
    val start: Int,
    val end: Int,
    val rule: String,
)

data class TajweedDownloadUiState(
    val isCacheReady: Boolean = false,
    val isDownloading: Boolean = false,
    val downloadedCount: Int = 0,
    val totalCount: Int = 0,
    val shouldPromptDownload: Boolean = false,
    val hasRequestedFullDownload: Boolean = false,
) {
    val progressPercent: Int
        get() = if (totalCount <= 0) 0 else ((downloadedCount * 100f) / totalCount).toInt().coerceIn(0, 100)
}

data class AyahContent(
    val verseKey: String,
    val surahNumber: Int,
    val ayahNumber: Int,
    val pageNumber: Int,
    val arabicText: String,
    val translation: String,
    val tafsir: String,
    val tajweedAnnotations: List<TajweedAnnotation>,
)

data class AyahUiModel(
    val verseKey: String,
    val ayahNumber: Int,
    val pageNumber: Int,
    val arabicText: String,
    val translation: String,
    val tafsir: String,
    val tajweedAnnotations: List<TajweedAnnotation>,
    val isTafsirExpanded: Boolean,
    val isTafsirLoading: Boolean,
    val tafsirSources: List<TafsirSourceUiModel> = emptyList(),
    val selectedTafsirSourceId: Int? = null,
    val isTafsirTextExpanded: Boolean = false,
    val isAudioPlaying: Boolean = false,
    val isAudioLoading: Boolean = false,
    val isAudioActive: Boolean = false,
)

data class TafsirSourceUiModel(
    val id: Int,
    val name: String,
)

data class AudioReciterUiModel(
    val id: Int,
    val name: String,
)

data class AudioPickerAyah(
    val verseKey: String,
    val ayahNumber: Int,
)

data class AudioDownloadPrompt(
    val reciter: AudioReciterUiModel,
    val ayah: AudioPickerAyah,
)

data class AudioMiniPlayerUiState(
    val verseKey: String,
    val ayahNumber: Int,
    val reciterName: String,
    val isPlaying: Boolean,
    val playbackSpeed: Float,
    val progressMs: Long,
    val durationMs: Long,
)

data class QuranReaderUiState(
    val selectedSurah: SurahInfo = sampleSurahs.first(),
    val settings: ReaderSettings = ReaderSettings(),
    val restoredAyah: Int = 1,
    val jumpToAyahVersion: Int = 0,
    val ayahs: List<AyahUiModel> = emptyList(),
    val availableReciters: List<AudioReciterUiModel> = emptyList(),
    val reciterPickerAyah: AudioPickerAyah? = null,
    val pendingAudioDownload: AudioDownloadPrompt? = null,
    val playingVerseKey: String? = null,
    val activeReciterName: String? = null,
    val lastSelectedReciterName: String? = null,
    val miniPlayer: AudioMiniPlayerUiState? = null,
    val isLoadingReciters: Boolean = false,
    val audioLoadingVerseKey: String? = null,
    val audioStatusMessage: String? = null,
    val audioStatusIsError: Boolean = false,
    val isLoading: Boolean = true,
)

data class QuranSurahSearchResult(
    val surahNumber: Int,
    val surahName: String,
    val surahArabic: String,
    val ayahCount: Int,
)

data class QuranAyahSearchResult(
    val surahNumber: Int,
    val ayahNumber: Int,
    val surahName: String,
    val surahArabic: String,
    val arabicText: String,
    val translation: String,
)

data class QuranSearchResults(
    val surahs: List<QuranSurahSearchResult> = emptyList(),
    val ayahs: List<QuranAyahSearchResult> = emptyList(),
)

package com.example.quranicthreads.data.model

data class StudyActivityAyah(
    val verseKey: String,
    val surahNumber: Int,
    val ayahNumber: Int,
    val surahName: String,
    val ayahText: String,
    val translation: String,
    val notePreview: String?,
    val isBookmarked: Boolean,
    val isReflected: Boolean,
    val sortTimestamp: Long,
)

data class SimilarAyahMatch(
    val verseKey: String,
    val score: Int,
    val coverage: Int,
    val matchedWordsCount: Int,
)

data class SimilarAyahDiscovery(
    val sourceAyah: StudyActivityAyah,
    val relatedAyahs: List<StudyActivityAyah>,
    val label: String,
)

data class ThemeDiscovery(
    val theme: String,
    val ayahs: List<StudyActivityAyah>,
)

data class RootDiscoveryAyah(
    val ayah: StudyActivityAyah,
    val locations: List<String>,
    val matchedWords: List<String>,
)

data class RootDiscovery(
    val rootArabic: String,
    val rootTransliteration: String,
    val rootEnglish: String,
    val ayahs: List<RootDiscoveryAyah>,
)

data class MutashabihatDiscovery(
    val phraseId: String,
    val phraseText: String,
    val sourceVerseKey: String,
    val totalAyahCount: Int,
    val relatedAyahs: List<StudyActivityAyah>,
    val allAyahs: List<StudyActivityAyah>,
)

data class ThreadsDashboardUiState(
    val isLoading: Boolean = true,
    val hasStudyContent: Boolean = false,
    val similarAyahs: List<SimilarAyahDiscovery> = emptyList(),
    val themes: List<ThemeDiscovery> = emptyList(),
    val roots: List<RootDiscovery> = emptyList(),
    val mutashabihat: List<MutashabihatDiscovery> = emptyList(),
)

data class HomeDiscoveryPreview(
    val title: String,
    val summary: String,
    val dataPoints: List<String>,
)

sealed interface ThreadDetailContent {
    data class SimilarAyahs(val discovery: SimilarAyahDiscovery) : ThreadDetailContent
    data class Theme(val discovery: ThemeDiscovery) : ThreadDetailContent
    data class Root(val discovery: RootDiscovery) : ThreadDetailContent
    data class Mutashabihat(val discovery: MutashabihatDiscovery) : ThreadDetailContent
}

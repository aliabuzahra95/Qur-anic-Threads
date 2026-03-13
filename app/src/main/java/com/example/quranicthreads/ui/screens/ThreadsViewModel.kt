package com.example.quranicthreads.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.quranicthreads.data.model.HomeDiscoveryPreview
import com.example.quranicthreads.data.model.MutashabihatDiscovery
import com.example.quranicthreads.data.model.RootDiscovery
import com.example.quranicthreads.data.model.RootDiscoveryAyah
import com.example.quranicthreads.data.model.SimilarAyahDiscovery
import com.example.quranicthreads.data.model.StudyActivityAyah
import com.example.quranicthreads.data.model.ThemeDiscovery
import com.example.quranicthreads.data.model.ThreadsDashboardUiState
import com.example.quranicthreads.data.model.quranCatalog
import com.example.quranicthreads.data.repository.AyahThemesRepository
import com.example.quranicthreads.data.repository.BookmarkRepository
import com.example.quranicthreads.data.repository.MutashabihatRepository
import com.example.quranicthreads.data.repository.QuranAssetRepository
import com.example.quranicthreads.data.repository.ReflectionRepository
import com.example.quranicthreads.data.repository.SimilarAyahRepository
import com.example.quranicthreads.data.repository.WordRootRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn

class ThreadsViewModel(
    private val reflectionRepository: ReflectionRepository,
    private val bookmarkRepository: BookmarkRepository,
    private val quranRepository: QuranAssetRepository,
    private val similarAyahRepository: SimilarAyahRepository,
    private val ayahThemesRepository: AyahThemesRepository,
    private val wordRootRepository: WordRootRepository,
    private val mutashabihatRepository: MutashabihatRepository,
) : ViewModel() {

    private val studyAyahs: StateFlow<List<StudyActivityAyah>> = combine(
        reflectionRepository.observeAllReflections(),
        bookmarkRepository.observeAllBookmarks(),
    ) { reflections, bookmarks ->
        buildStudyAyahs(reflections, bookmarks)
    }.mapLatest { rawStudyAyahs ->
        rawStudyAyahs.mapNotNull { entry ->
            val ayah = quranRepository.getAyah(entry.surahNumber, entry.ayahNumber) ?: return@mapNotNull null
            entry.copy(
                ayahText = ayah.arabicText,
                translation = ayah.translation,
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val dashboardState: StateFlow<ThreadsDashboardUiState> = studyAyahs
        .mapLatest { study ->
            if (study.isEmpty()) {
                ThreadsDashboardUiState(
                    isLoading = false,
                    hasStudyContent = false,
                )
            } else {
                val verseKeys = study.map { it.verseKey }.toSet()
                val studyByVerse = study.associateBy { it.verseKey }
                ThreadsDashboardUiState(
                    isLoading = false,
                    hasStudyContent = true,
                    similarAyahs = buildSimilarAyahs(study, studyByVerse, verseKeys),
                    themes = buildThemes(study, studyByVerse, verseKeys),
                    roots = buildRoots(studyByVerse, verseKeys),
                    mutashabihat = buildMutashabihat(study, studyByVerse, verseKeys),
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ThreadsDashboardUiState(),
        )

    val homePreview: StateFlow<HomeDiscoveryPreview?> = dashboardState
        .mapLatest { dashboard ->
            when {
                dashboard.similarAyahs.isNotEmpty() -> {
                    val discovery = dashboard.similarAyahs.first()
                    HomeDiscoveryPreview(
                        title = "Related Ayahs",
                        summary = "${discovery.sourceAyah.reference()} is connected to ${discovery.relatedAyahs.take(2).joinToString(" and ") { it.reference() }}.",
                        dataPoints = listOf(
                            discovery.label,
                            "${discovery.relatedAyahs.size} connected ayahs",
                        ),
                    )
                }

                dashboard.roots.isNotEmpty() -> {
                    val discovery = dashboard.roots.first()
                    HomeDiscoveryPreview(
                        title = "Root Discovery",
                        summary = "${discovery.rootArabic} appears in ${discovery.ayahs.size} ayahs from your study.",
                        dataPoints = listOf(
                            discovery.rootTransliteration,
                            discovery.ayahs.take(2).joinToString(" · ") { it.ayah.reference() },
                        ),
                    )
                }

                dashboard.themes.isNotEmpty() -> {
                    val discovery = dashboard.themes.first()
                    HomeDiscoveryPreview(
                        title = "Theme Discovery",
                        summary = "${discovery.theme} appears across ${discovery.ayahs.size} ayahs in your study.",
                        dataPoints = discovery.ayahs.take(3).map { it.reference() },
                    )
                }

                dashboard.mutashabihat.isNotEmpty() -> {
                    val discovery = dashboard.mutashabihat.first()
                    HomeDiscoveryPreview(
                        title = "Mutashabihat",
                        summary = "A repeated phrase links ${discovery.relatedAyahs.size} ayahs you studied.",
                        dataPoints = listOf(discovery.phraseText).plus(discovery.relatedAyahs.take(2).map { it.reference() }),
                    )
                }

                else -> null
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null,
        )

    private suspend fun buildSimilarAyahs(
        study: List<StudyActivityAyah>,
        studyByVerse: Map<String, StudyActivityAyah>,
        verseKeys: Set<String>,
    ): List<SimilarAyahDiscovery> {
        val matchesByVerse = similarAyahRepository.getMatchesForVerses(verseKeys)
        return study.mapNotNull { sourceAyah ->
            val related = matchesByVerse[sourceAyah.verseKey]
                .orEmpty()
                .sortedByDescending { it.score }
                .mapNotNull { match ->
                    studyByVerse[match.verseKey] ?: loadExternalAyah(match.verseKey)
                }
                .filter { it.verseKey != sourceAyah.verseKey }
                .distinctBy { it.verseKey }
                .take(3)

            if (related.isEmpty()) null else SimilarAyahDiscovery(
                sourceAyah = sourceAyah,
                relatedAyahs = related,
                label = "Related in meaning",
            )
        }.take(4)
    }

    private suspend fun buildThemes(
        study: List<StudyActivityAyah>,
        studyByVerse: Map<String, StudyActivityAyah>,
        verseKeys: Set<String>,
    ): List<ThemeDiscovery> {
        return ayahThemesRepository.getThemesForVerses(verseKeys)
            .map { (theme, matchingVerses) ->
                ThemeDiscovery(
                    theme = theme,
                    ayahs = matchingVerses.mapNotNull { studyByVerse[it] }
                        .sortedByDescending { it.sortTimestamp },
                )
            }
            .filter { it.ayahs.isNotEmpty() }
            .sortedByDescending { it.ayahs.size }
            .take(6)
    }

    private suspend fun buildRoots(
        studyByVerse: Map<String, StudyActivityAyah>,
        verseKeys: Set<String>,
    ): List<RootDiscovery> {
        return wordRootRepository.getRootsForVerses(verseKeys)
            .values
            .map { root ->
                RootDiscovery(
                    rootArabic = root.arabicRoot,
                    rootTransliteration = transliterateRoot(root.arabicRoot),
                    rootEnglish = root.englishRoot,
                    ayahs = root.verseLocations.mapNotNull { (verseKey, locations) ->
                        val ayah = studyByVerse[verseKey] ?: return@mapNotNull null
                        RootDiscoveryAyah(
                            ayah = ayah,
                            locations = locations,
                            matchedWords = locations.mapNotNull { location ->
                                extractWordFromAyah(
                                    ayahText = ayah.ayahText,
                                    wordLocation = location,
                                )
                            }.distinct(),
                        )
                    }.sortedByDescending { it.ayah.sortTimestamp },
                )
            }
            .filter { it.ayahs.isNotEmpty() }
            .sortedByDescending { it.ayahs.size }
            .take(6)
    }

    private suspend fun buildMutashabihat(
        study: List<StudyActivityAyah>,
        studyByVerse: Map<String, StudyActivityAyah>,
        verseKeys: Set<String>,
    ): List<MutashabihatDiscovery> {
        val phraseIdsByVerse = mutashabihatRepository.getPhraseIdsForVerses(verseKeys)
        val phraseDetails = mutashabihatRepository.getPhraseDetails(
            phraseIdsByVerse.values.flatten().toSet(),
        )

        val userVerseCountByPhrase = linkedMapOf<String, MutableSet<String>>()
        phraseIdsByVerse.forEach { (verseKey, phraseIds) ->
            phraseIds.forEach { phraseId ->
                userVerseCountByPhrase.getOrPut(phraseId) { linkedSetOf() }.add(verseKey)
            }
        }

        return userVerseCountByPhrase.entries
            .mapNotNull { (phraseId, ownedVerses) ->
                val details = phraseDetails[phraseId] ?: return@mapNotNull null
                val relatedAyahs = details.verseKeys.mapNotNull { studyByVerse[it] }
                    .sortedByDescending { it.sortTimestamp }
                if (relatedAyahs.isEmpty()) return@mapNotNull null
                val allAyahs = details.verseKeys.mapNotNull { verseKey ->
                    studyByVerse[verseKey] ?: loadExternalAyah(verseKey)
                }.distinctBy { it.verseKey }
                val sourceAyah = studyByVerse[details.sourceVerseKey] ?: loadExternalAyah(details.sourceVerseKey)
                val phraseText = buildPhraseText(
                    sourceAyahText = sourceAyah?.ayahText.orEmpty(),
                    from = details.sourceFrom,
                    to = details.sourceTo,
                )

                MutashabihatDiscovery(
                    phraseId = phraseId,
                    phraseText = phraseText.ifBlank { "Repeated phrase" },
                    sourceVerseKey = ownedVerses.first(),
                    totalAyahCount = details.totalAyahCount,
                    relatedAyahs = relatedAyahs,
                    allAyahs = allAyahs.sortedWith(
                        compareByDescending<StudyActivityAyah> { it.isBookmarked || it.isReflected }
                            .thenByDescending { it.sortTimestamp },
                    ),
                )
            }
            .sortedWith(compareByDescending<MutashabihatDiscovery> { it.relatedAyahs.size }.thenByDescending { it.totalAyahCount })
            .take(6)
    }

    private suspend fun loadExternalAyah(verseKey: String): StudyActivityAyah? {
        val surahNumber = verseKey.substringBefore(':').toIntOrNull() ?: return null
        val ayahNumber = verseKey.substringAfter(':').toIntOrNull() ?: return null
        val ayah = quranRepository.getAyah(surahNumber, ayahNumber) ?: return null
        val surah = quranCatalog.firstOrNull { it.num == surahNumber } ?: return null
        return StudyActivityAyah(
            verseKey = verseKey,
            surahNumber = surahNumber,
            ayahNumber = ayahNumber,
            surahName = surah.name,
            ayahText = ayah.arabicText,
            translation = ayah.translation,
            notePreview = null,
            isBookmarked = false,
            isReflected = false,
            sortTimestamp = 0L,
        )
    }

    private fun buildStudyAyahs(
        reflections: List<com.example.quranicthreads.data.model.ReflectionRecord>,
        bookmarks: List<com.example.quranicthreads.data.model.BookmarkRecord>,
    ): List<StudyActivityAyah> {
        val bookmarkByVerse = bookmarks.associateBy { "${it.surahNumber}:${it.ayahNumber}" }
        val reflectionByVerse = reflections.associateBy { "${it.surahNumber}:${it.ayahNumber}" }
        val verseKeys = (bookmarkByVerse.keys + reflectionByVerse.keys)

        return verseKeys.mapNotNull { verseKey ->
            val surahNumber = verseKey.substringBefore(':').toIntOrNull() ?: return@mapNotNull null
            val ayahNumber = verseKey.substringAfter(':').toIntOrNull() ?: return@mapNotNull null
            val surah = quranCatalog.firstOrNull { it.num == surahNumber } ?: return@mapNotNull null
            val reflection = reflectionByVerse[verseKey]
            val bookmark = bookmarkByVerse[verseKey]
            StudyActivityAyah(
                verseKey = verseKey,
                surahNumber = surahNumber,
                ayahNumber = ayahNumber,
                surahName = surah.name,
                ayahText = "",
                translation = "",
                notePreview = reflection?.content?.trim()?.takeIf { it.isNotBlank() }?.take(160),
                isBookmarked = bookmark != null,
                isReflected = reflection != null,
                sortTimestamp = maxOf(reflection?.updatedAt ?: 0L, bookmark?.createdAt ?: 0L),
            )
        }.sortedByDescending { it.sortTimestamp }
    }

    private fun StudyActivityAyah.reference(): String = "$surahNumber:$ayahNumber"

    private fun extractWordFromAyah(
        ayahText: String,
        wordLocation: String,
    ): String? {
        val wordIndex = wordLocation.substringAfterLast(':').toIntOrNull() ?: return null
        return ayahText.wordAt(wordIndex)
    }

    private fun buildPhraseText(
        sourceAyahText: String,
        from: Int,
        to: Int,
    ): String {
        if (sourceAyahText.isBlank()) return ""
        return sourceAyahText.wordsFromRange(from, to)
    }

    private fun String.wordAt(index: Int): String? {
        val words = split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return null
        val oneBased = index - 1
        return when {
            oneBased in words.indices -> words[oneBased]
            index in words.indices -> words[index]
            else -> null
        }
    }

    private fun String.wordsFromRange(
        from: Int,
        to: Int,
    ): String {
        val words = split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return ""
        val oneBasedStart = (from - 1).coerceAtLeast(0)
        val oneBasedEnd = (to - 1).coerceAtMost(words.lastIndex)
        if (oneBasedStart <= oneBasedEnd && oneBasedStart in words.indices) {
            return words.subList(oneBasedStart, oneBasedEnd + 1).joinToString(" ")
        }
        val zeroBasedStart = from.coerceAtLeast(0)
        val zeroBasedEnd = to.coerceAtMost(words.lastIndex)
        return if (zeroBasedStart <= zeroBasedEnd && zeroBasedStart in words.indices) {
            words.subList(zeroBasedStart, zeroBasedEnd + 1).joinToString(" ")
        } else {
            ""
        }
    }

    private fun transliterateRoot(root: String): String {
        val map = mapOf(
            'ا' to "a", 'أ' to "a", 'إ' to "i", 'آ' to "aa",
            'ب' to "b", 'ت' to "t", 'ث' to "th", 'ج' to "j",
            'ح' to "h", 'خ' to "kh", 'د' to "d", 'ذ' to "dh",
            'ر' to "r", 'ز' to "z", 'س' to "s", 'ش' to "sh",
            'ص' to "s", 'ض' to "d", 'ط' to "t", 'ظ' to "z",
            'ع' to "`", 'غ' to "gh", 'ف' to "f", 'ق' to "q",
            'ك' to "k", 'ل' to "l", 'م' to "m", 'ن' to "n",
            'ه' to "h", 'و' to "w", 'ي' to "y", 'ء' to "'",
            'ى' to "a", 'ة' to "h"
        )
        return root.mapNotNull { map[it] ?: it.takeIf { ch -> ch.isWhitespace() }?.toString() }
            .joinToString("")
            .trim()
    }

    companion object {
        fun factory(
            reflectionRepository: ReflectionRepository,
            bookmarkRepository: BookmarkRepository,
            quranRepository: QuranAssetRepository,
            similarAyahRepository: SimilarAyahRepository,
            ayahThemesRepository: AyahThemesRepository,
            wordRootRepository: WordRootRepository,
            mutashabihatRepository: MutashabihatRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ThreadsViewModel(
                    reflectionRepository = reflectionRepository,
                    bookmarkRepository = bookmarkRepository,
                    quranRepository = quranRepository,
                    similarAyahRepository = similarAyahRepository,
                    ayahThemesRepository = ayahThemesRepository,
                    wordRootRepository = wordRootRepository,
                    mutashabihatRepository = mutashabihatRepository,
                ) as T
            }
        }
    }
}

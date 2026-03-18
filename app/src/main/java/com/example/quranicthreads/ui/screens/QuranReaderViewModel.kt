package com.example.quranicthreads.ui.screens

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.quranicthreads.data.audio.QuranAudioPlayer
import com.example.quranicthreads.data.audio.QuranWordAudioPlayer
import com.example.quranicthreads.data.model.AudioDownloadPrompt
import com.example.quranicthreads.data.model.AudioMiniPlayerUiState
import com.example.quranicthreads.data.model.AudioPickerAyah
import com.example.quranicthreads.data.model.AudioReciterUiModel
import com.example.quranicthreads.data.model.AyahUiModel
import com.example.quranicthreads.data.model.QuranMdWordAudioEntry
import com.example.quranicthreads.data.model.QuranSearchResults
import com.example.quranicthreads.data.model.QuranWordPopupUiState
import com.example.quranicthreads.data.model.QuranReaderUiState
import com.example.quranicthreads.data.model.ReaderSettings
import com.example.quranicthreads.data.model.SurahInfo
import com.example.quranicthreads.data.model.TafsirSourceUiModel
import com.example.quranicthreads.data.model.TajweedAnnotation
import com.example.quranicthreads.data.model.TajweedDownloadUiState
import com.example.quranicthreads.data.model.quranCatalog
import com.example.quranicthreads.data.repository.QuranAssetRepository
import com.example.quranicthreads.data.repository.QuranAudioRepository
import com.example.quranicthreads.data.repository.QuranMdWordAudioRepository
import com.example.quranicthreads.data.repository.QuranWordRootsRepository
import com.example.quranicthreads.data.settings.ReadingPositionStore
import com.example.quranicthreads.data.settings.ReaderSettingsStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class QuranReaderViewModel(
    private val repository: QuranAssetRepository,
    private val audioRepository: QuranAudioRepository,
    private val quranMdWordAudioRepository: QuranMdWordAudioRepository,
    private val audioPlayer: QuranAudioPlayer,
    private val wordAudioPlayer: QuranWordAudioPlayer,
    private val settingsStore: ReaderSettingsStore,
    private val readingPositionStore: ReadingPositionStore,
) : ViewModel() {
    private val defaultSurah = quranCatalog.first { it.num == 1 }
    private val selectedSurah = MutableStateFlow(defaultSurah)
    private val restoredAyah = MutableStateFlow(1)
    private val jumpToAyahVersion = MutableStateFlow(0)
    private val expandedTafsirKeys = MutableStateFlow<Set<String>>(emptySet())
    private val loadingTafsirKeys = MutableStateFlow<Set<String>>(emptySet())
    private val tafsirByVerse = MutableStateFlow<Map<String, String>>(emptyMap())
    private val tajweedByVerse = MutableStateFlow<Map<String, List<TajweedAnnotation>>>(emptyMap())
    private val loadingTajweedKeys = MutableStateFlow<Set<String>>(emptySet())
    private val tajweedDownloadState = MutableStateFlow(TajweedDownloadUiState())
    private val availableTafsirSources = MutableStateFlow<List<TafsirSourceUiModel>>(emptyList())
    private val selectedTafsirSourceByVerse = MutableStateFlow<Map<String, Int>>(emptyMap())
    private val expandedTafsirTextKeys = MutableStateFlow<Set<String>>(emptySet())
    private val searchQuery = MutableStateFlow("")
    private val availableReciters = MutableStateFlow<List<AudioReciterUiModel>>(emptyList())
    private val reciterPickerAyah = MutableStateFlow<AudioPickerAyah?>(null)
    private val pendingAudioDownload = MutableStateFlow<AudioDownloadPrompt?>(null)
    private val isLoadingReciters = MutableStateFlow(false)
    private val audioLoadingVerseKey = MutableStateFlow<String?>(null)
    private val playingVerseKey = MutableStateFlow<String?>(null)
    private val activeReciterName = MutableStateFlow<String?>(null)
    private val isAudioPlaying = MutableStateFlow(false)
    private val audioStatusMessage = MutableStateFlow<String?>(null)
    private val audioStatusIsError = MutableStateFlow(false)
    private val playbackSpeed = MutableStateFlow(1f)
    private val audioProgressMs = MutableStateFlow(0L)
    private val audioDurationMs = MutableStateFlow(0L)
    private val lastSelectedReciter = MutableStateFlow<AudioReciterUiModel?>(null)
    private val wordPopupState = MutableStateFlow<QuranWordPopupUiState?>(null)
    private var pendingChapterAudio: QuranAudioRepository.ChapterAudioMetadata? = null
    private var activeChapterAudio: QuranAudioRepository.ChapterAudioMetadata? = null
    private var activeVerseOrder: List<String> = emptyList()
    private var progressJob: Job? = null
    private var tajweedPrefetchJob: Job? = null
    private var globalTajweedWarmupJob: Job? = null
    private var playbackTransitionInFlight = false
    private var activeWordAudioKey: String? = null

    private val ayahs = selectedSurah.flatMapLatest { surah ->
        flow { emit(repository.getSurahAyahs(surah.num)) }
    }
    private val tafsirState = combine(
        loadingTafsirKeys,
        tafsirByVerse,
        availableTafsirSources,
        selectedTafsirSourceByVerse,
        expandedTafsirTextKeys,
    ) { loadingKeys, tafsirMap, sources, selectedSources, expandedTextKeys ->
        TafsirState(
            loadingKeys = loadingKeys,
            tafsirMap = tafsirMap,
            sources = sources,
            selectedSources = selectedSources,
            expandedTextKeys = expandedTextKeys,
        )
    }
    private val audioPickerState = combine(
        availableReciters,
        reciterPickerAyah,
        pendingAudioDownload,
        isLoadingReciters,
    ) { reciters, pickerAyah, downloadPrompt, loadingReciters ->
        AudioPickerState(
            reciters = reciters,
            pickerAyah = pickerAyah,
            downloadPrompt = downloadPrompt,
            isLoadingReciters = loadingReciters,
        )
    }
    private val audioStatusState = combine(
        audioLoadingVerseKey,
        playingVerseKey,
        activeReciterName,
        isAudioPlaying,
    ) { loadingVerseKey, currentPlayingVerseKey, currentReciterName, isPlaying ->
        AudioStatusState(
            loadingVerseKey = loadingVerseKey,
            playingVerseKey = currentPlayingVerseKey,
            activeReciterName = currentReciterName,
            isPlaying = isPlaying,
        )
    }
    private val audioTransportState = combine(
        playbackSpeed,
        audioProgressMs,
        audioDurationMs,
    ) { speed, progressMs, durationMs ->
        AudioTransportState(
            playbackSpeed = speed,
            progressMs = progressMs,
            durationMs = durationMs,
        )
    }
    private val audioReaderState = combine(
        audioPickerState,
        audioStatusState,
    ) { pickerState, statusState ->
        AudioReaderState(
            reciters = pickerState.reciters,
            pickerAyah = pickerState.pickerAyah,
            downloadPrompt = pickerState.downloadPrompt,
            isLoadingReciters = pickerState.isLoadingReciters,
            loadingVerseKey = statusState.loadingVerseKey,
            playingVerseKey = statusState.playingVerseKey,
            activeReciterName = statusState.activeReciterName,
            isPlaying = statusState.isPlaying,
        )
    }
    val miniPlayerState: StateFlow<AudioMiniPlayerUiState?> = combine(
        playingVerseKey,
        activeReciterName,
        isAudioPlaying,
        audioTransportState,
    ) { verseKey, reciterName, isPlaying, transportState ->
        verseKey?.let {
            AudioMiniPlayerUiState(
                verseKey = it,
                ayahNumber = it.substringAfter(':').toIntOrNull() ?: 1,
                reciterName = reciterName.orEmpty(),
                isPlaying = isPlaying,
                playbackSpeed = transportState.playbackSpeed,
                progressMs = transportState.progressMs,
                durationMs = transportState.durationMs,
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null,
    )
    val tajweedDownloadUiState: StateFlow<TajweedDownloadUiState> = tajweedDownloadState.asStateFlow()
    val wordPopupUiState: StateFlow<QuranWordPopupUiState?> = wordPopupState.asStateFlow()
    private val readerMetaState = combine(selectedSurah, settingsStore.settings, restoredAyah, jumpToAyahVersion) { surah, settings, targetAyah, jumpVersion ->
        ReaderMetaState(surah, settings, targetAyah, jumpVersion)
    }

    init {
        restoreFromPersistence(incrementJumpVersion = false)
        viewModelScope.launch {
            val reciters = audioRepository.getSupportedReciters()
            availableReciters.value = reciters
            val persistedReciterId = settingsStore.getLastAudioReciterId()
            lastSelectedReciter.value = reciters.firstOrNull { it.id == persistedReciterId }
        }
        viewModelScope.launch {
            tajweedDownloadState.value = TajweedDownloadUiState(
                isCacheReady = repository.isTajweedCacheReady(),
                hasRequestedFullDownload = settingsStore.isTajweedFullDownloadRequested(),
            )
        }
        viewModelScope.launch {
            audioPlayer.playbackState.collect { state ->
                if (!state.hasActiveMedia && playingVerseKey.value != null) {
                    if (!playbackTransitionInFlight) {
                        clearPlaybackUi()
                    }
                } else if (playingVerseKey.value != null) {
                    isAudioPlaying.value = state.isPlaying
                    audioProgressMs.value = state.currentPositionMs
                    audioDurationMs.value = state.durationMs
                    if (state.isPlaying) {
                        startProgressUpdates()
                    } else {
                        progressJob?.cancel()
                    }
                }
            }
        }
    }

    fun reloadFromPersistence() {
        restoreFromPersistence(incrementJumpVersion = true)
    }

    private fun restoreFromPersistence(incrementJumpVersion: Boolean) {
        viewModelScope.launch {
            val savedPosition = readingPositionStore.readingPosition.first()
            val restoredSurah = quranCatalog.firstOrNull { it.num == savedPosition.surahNumber } ?: defaultSurah
            selectedSurah.value = restoredSurah
            restoredAyah.value = clampAyah(restoredSurah, savedPosition.ayahNumber)
            if (incrementJumpVersion) {
                jumpToAyahVersion.update { it + 1 }
            }
        }
    }

    private val readerContentState = combine(
        readerMetaState,
        ayahs,
        expandedTafsirKeys,
        tafsirState,
        audioReaderState,
    ) { readerMeta, ayahsForSurah, expandedKeys, tafsirState, audioState ->
        ReaderContentState(
            readerMeta = readerMeta,
            ayahsForSurah = ayahsForSurah,
            expandedKeys = expandedKeys,
            tafsirState = tafsirState,
            audioState = audioState,
        )
    }

    val uiState: StateFlow<QuranReaderUiState> = combine(
        readerContentState,
        tajweedByVerse,
        audioStatusMessage,
        audioStatusIsError,
    ) { contentState, remoteTajweed, currentAudioStatusMessage, currentAudioStatusIsError ->
        val readerMeta = contentState.readerMeta
        val ayahsForSurah = contentState.ayahsForSurah
        val expandedKeys = contentState.expandedKeys
        val tafsirState = contentState.tafsirState
        val audioState = contentState.audioState
        val surah = readerMeta.surah
        val settings = readerMeta.settings
        val targetAyah = readerMeta.targetAyah
        val defaultTafsirSourceId = tafsirState.sources.firstOrNull()?.id
        QuranReaderUiState(
            selectedSurah = surah,
            settings = settings,
            restoredAyah = targetAyah,
            jumpToAyahVersion = readerMeta.jumpVersion,
            ayahs = ayahsForSurah.map { ayah ->
                AyahUiModel(
                    verseKey = ayah.verseKey,
                    ayahNumber = ayah.ayahNumber,
                    pageNumber = ayah.pageNumber,
                    arabicText = ayah.arabicText,
                    translation = ayah.translation,
                    tafsir = tafsirState.tafsirMap[tafsirCacheKey(
                        ayah.verseKey,
                        tafsirState.selectedSources[ayah.verseKey] ?: defaultTafsirSourceId,
                    )].orEmpty(),
                    tajweedAnnotations = remoteTajweed[ayah.verseKey] ?: ayah.tajweedAnnotations,
                    isTafsirExpanded = ayah.verseKey in expandedKeys,
                    isTafsirLoading = tafsirRequestKey(
                        ayah.verseKey,
                        tafsirState.selectedSources[ayah.verseKey] ?: defaultTafsirSourceId,
                    ) in tafsirState.loadingKeys,
                    tafsirSources = tafsirState.sources,
                    selectedTafsirSourceId = tafsirState.selectedSources[ayah.verseKey] ?: defaultTafsirSourceId,
                    isTafsirTextExpanded = tafsirTextKey(
                        ayah.verseKey,
                        tafsirState.selectedSources[ayah.verseKey] ?: defaultTafsirSourceId,
                    ) in tafsirState.expandedTextKeys,
                    isAudioPlaying = ayah.verseKey == audioState.playingVerseKey && audioState.isPlaying,
                    isAudioLoading = ayah.verseKey == audioState.loadingVerseKey,
                    isAudioActive = ayah.verseKey == audioState.playingVerseKey,
                )
            },
            availableReciters = audioState.reciters,
            reciterPickerAyah = audioState.pickerAyah,
            pendingAudioDownload = audioState.downloadPrompt,
            playingVerseKey = audioState.playingVerseKey,
            activeReciterName = audioState.activeReciterName,
            lastSelectedReciterName = lastSelectedReciter.value?.name,
            miniPlayer = null,
            isLoadingReciters = audioState.isLoadingReciters,
            audioLoadingVerseKey = audioState.loadingVerseKey,
            audioStatusMessage = currentAudioStatusMessage,
            audioStatusIsError = currentAudioStatusIsError,
            isLoading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = QuranReaderUiState(
            selectedSurah = defaultSurah,
            settings = ReaderSettings(),
            restoredAyah = 1,
            jumpToAyahVersion = 0,
            isLoading = true,
        ),
    )

    val quranSearchQuery: StateFlow<String> = searchQuery.asStateFlow()

    val quranSearchResults: StateFlow<QuranSearchResults> = searchQuery
        .debounce(250)
        .distinctUntilChanged()
        .mapLatest { query ->
            repository.search(query)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = QuranSearchResults(),
        )

    fun selectSurah(surah: SurahInfo) {
        selectedSurah.value = surah
        restoredAyah.value = 1
        expandedTafsirKeys.value = emptySet()
        expandedTafsirTextKeys.value = emptySet()
        jumpToAyahVersion.update { it + 1 }
    }

    fun openAyah(surahNumber: Int, ayahNumber: Int) {
        val surah = quranCatalog.firstOrNull { it.num == surahNumber } ?: defaultSurah
        selectedSurah.value = surah
        restoredAyah.value = clampAyah(surah, ayahNumber)
        expandedTafsirKeys.value = emptySet()
        expandedTafsirTextKeys.value = emptySet()
        jumpToAyahVersion.update { it + 1 }
    }

    fun updateLastReadPosition(surahNumber: Int, ayahNumber: Int) {
        val surah = quranCatalog.firstOrNull { it.num == surahNumber } ?: defaultSurah
        val clampedAyah = clampAyah(surah, ayahNumber)
        restoredAyah.value = clampedAyah
        viewModelScope.launch {
            readingPositionStore.updateReadingPosition(surahNumber = surah.num, ayahNumber = clampedAyah)
        }
    }

    fun preloadWordRoots(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { QuranWordRootsRepository.preload(context.applicationContext) }
        }
    }

    fun onArabicWordTapped(
        context: Context,
        surahNumber: Int,
        ayahNumber: Int,
        wordIndex: Int,
        arabicWord: String,
        verseText: String,
    ) {
        viewModelScope.launch {
            stopWordAudio()
            val entry = runCatching {
                QuranWordRootsRepository.lookup(
                    context = context.applicationContext,
                    surah = surahNumber,
                    ayah = ayahNumber,
                    wordIndex = wordIndex,
                )
            }.getOrNull()
            val wordTranslation = runCatching {
                resolveQuranMdWordEntry(
                    popup = QuranWordPopupUiState(
                        surahNumber = surahNumber,
                        ayahNumber = ayahNumber,
                        wordIndex = wordIndex,
                        arabicWord = arabicWord,
                        verseText = verseText,
                    ),
                )?.wordEn
            }.getOrNull()
            wordPopupState.value = QuranWordPopupUiState(
                surahNumber = surahNumber,
                ayahNumber = ayahNumber,
                wordIndex = wordIndex,
                arabicWord = arabicWord,
                verseText = verseText,
                root = entry?.root,
                lemma = entry?.lemma,
                translation = wordTranslation,
            )
        }
    }

    fun dismissWordPopup() {
        stopWordAudio()
        wordPopupState.value = null
    }

    fun dismissAudioStatus() {
        audioStatusMessage.value = null
        audioStatusIsError.value = false
    }

    fun toggleWordAudioPlayback() {
        val popup = wordPopupState.value ?: return
        val targetKey = popup.audioKey()
        if (targetKey == activeWordAudioKey && (popup.isAudioLoading || popup.isAudioPlaying)) {
            stopWordAudio()
            return
        }

        viewModelScope.launch {
            setWordPopupAudioState(targetKey = targetKey, isLoading = true, isPlaying = false)
            runCatching {
                val quranMdWord = resolveQuranMdWordEntry(
                    popup = popup,
                )
                val verseKey = "${popup.surahNumber}:${popup.ayahNumber}"
                val quranMdAudio = quranMdWord?.let { quranMdWordAudioRepository.resolveAudioUrl(it) }
                val source = if (quranMdAudio != null) {
                    quranMdAudio
                } else {
                    val verseWords = audioRepository.getVerseWords(verseKey)
                    val directWordAudio = resolveWordAudioClip(
                        verseWords = verseWords,
                        popup = popup,
                    )?.audioUrl
                    if (directWordAudio != null) {
                        directWordAudio
                    } else {
                        val reciter = resolveWordAudioReciter()
                            ?: error("No reciter available for fallback word playback")
                        val metadata = audioRepository.getChapterAudio(
                            reciter = reciter,
                            surahNumber = popup.surahNumber,
                        )
                        val timing = metadata.wordSegments[verseKey]?.get(popup.wordIndex)
                            ?: error("Missing timing for $verseKey word ${popup.wordIndex}")
                        activeWordAudioKey = targetKey
                        wordAudioPlayer.play(
                            source = audioRepository.wordPlaybackSource(metadata)
                                ?: error("Missing chapter audio source for word playback"),
                            startMs = timing.startMs,
                            endMs = timing.endMs,
                            onStarted = {
                                setWordPopupAudioState(targetKey = targetKey, isLoading = false, isPlaying = true)
                            },
                            onCompleted = {
                                activeWordAudioKey = null
                                setWordPopupAudioState(targetKey = targetKey, isLoading = false, isPlaying = false)
                            },
                            onError = {
                                activeWordAudioKey = null
                                setWordPopupAudioState(targetKey = targetKey, isLoading = false, isPlaying = false)
                            },
                        )
                        return@runCatching
                    }
                }
                activeWordAudioKey = targetKey
                wordAudioPlayer.play(
                    source = source,
                    startMs = 0L,
                    endMs = Long.MAX_VALUE,
                    onStarted = {
                        setWordPopupAudioState(targetKey = targetKey, isLoading = false, isPlaying = true)
                    },
                    onCompleted = {
                        activeWordAudioKey = null
                        setWordPopupAudioState(targetKey = targetKey, isLoading = false, isPlaying = false)
                    },
                    onError = {
                        activeWordAudioKey = null
                        setWordPopupAudioState(targetKey = targetKey, isLoading = false, isPlaying = false)
                    },
                )
            }.onFailure { throwable ->
                Log.w(TAG, "Unable to play word audio for ${popup.surahNumber}:${popup.ayahNumber}:${popup.wordIndex}", throwable)
                activeWordAudioKey = null
                setWordPopupAudioState(targetKey = targetKey, isLoading = false, isPlaying = false)
                showAudioStatus("Word audio couldn't be played right now.", isError = true)
            }
        }
    }

    fun setArabicFontPercent(percent: Int) {
        viewModelScope.launch { settingsStore.updateArabicFontPercent(percent) }
    }

    fun setTranslationFontPercent(percent: Int) {
        viewModelScope.launch { settingsStore.updateTranslationFontPercent(percent) }
    }

    fun setShowTranslation(enabled: Boolean) {
        viewModelScope.launch { settingsStore.updateShowTranslation(enabled) }
    }

    fun setTajweedEnabled(enabled: Boolean) {
        if (enabled) {
            requestEnableTajweed()
            return
        }

        viewModelScope.launch { settingsStore.updateTajweed(false) }
    }

    fun requestEnableTajweed() {
        if (tajweedDownloadState.value.isCacheReady) {
            viewModelScope.launch { settingsStore.updateTajweed(true) }
        } else {
            tajweedDownloadState.update { it.copy(shouldPromptDownload = true) }
        }
    }

    fun dismissTajweedDownloadPrompt() {
        tajweedDownloadState.update { it.copy(shouldPromptDownload = false) }
    }

    fun enableTajweedWithoutFullDownload() {
        tajweedDownloadState.update { it.copy(shouldPromptDownload = false) }
        viewModelScope.launch {
            settingsStore.updateTajweed(true)
            settingsStore.setTajweedFullDownloadRequested(false)
            tajweedDownloadState.update { current ->
                current.copy(hasRequestedFullDownload = false)
            }
        }
    }

    fun confirmFullTajweedDownload() {
        tajweedDownloadState.update { it.copy(shouldPromptDownload = false) }
        viewModelScope.launch {
            settingsStore.updateTajweed(true)
            settingsStore.setTajweedFullDownloadRequested(true)
            tajweedDownloadState.update { current ->
                current.copy(hasRequestedFullDownload = true)
            }
            startGlobalTajweedWarmup(force = true)
        }
    }

    fun ensureTajweedLoaded(verseKey: String, localText: String) {
        if (verseKey in tajweedByVerse.value || verseKey in loadingTajweedKeys.value) return

        loadingTajweedKeys.update { it + verseKey }
        viewModelScope.launch {
            try {
                val annotations = repository.getRemoteTajweedAnnotations(
                    verseKey = verseKey,
                    localText = localText,
                )
                tajweedByVerse.update { current -> current + (verseKey to annotations) }
            } catch (throwable: Throwable) {
                Log.w(TAG, "Unable to load tajweed for $verseKey", throwable)
            } finally {
                loadingTajweedKeys.update { it - verseKey }
            }
        }
    }

    fun prefetchTajweedForSurah(surahNumber: Int, ayahs: List<AyahUiModel>) {
        if (ayahs.isEmpty()) return

        tajweedPrefetchJob?.cancel()
        tajweedPrefetchJob = viewModelScope.launch {
            val cached = repository.getCachedTajweedForSurah(surahNumber)
            if (cached.isNotEmpty()) {
                tajweedByVerse.update { current -> current + cached }
            }

            val missingAyahs = ayahs.filter { ayah ->
                ayah.verseKey !in tajweedByVerse.value && ayah.verseKey !in loadingTajweedKeys.value
            }
            if (missingAyahs.isEmpty()) return@launch

            val priorityAyahs = missingAyahs.take(TAJWEED_PREFETCH_PRIORITY_COUNT)
            val remainingAyahs = missingAyahs.drop(TAJWEED_PREFETCH_PRIORITY_COUNT)

            fetchTajweedBatch(priorityAyahs)
            remainingAyahs.chunked(TAJWEED_PREFETCH_BATCH_SIZE).forEach { chunk ->
                fetchTajweedBatch(chunk)
            }
        }
    }

    fun startGlobalTajweedWarmup(force: Boolean = false) {
        if (globalTajweedWarmupJob?.isActive == true) return

        globalTajweedWarmupJob = viewModelScope.launch {
            val cacheReady = repository.isTajweedCacheReady()
            if (cacheReady) {
                tajweedDownloadState.update {
                    it.copy(isCacheReady = true, isDownloading = false, downloadedCount = it.totalCount)
                }
                return@launch
            }

            val requested = settingsStore.isTajweedFullDownloadRequested()
            if (!force && !requested) return@launch

            val allAyahs = repository.getAllAyahTexts()
            if (allAyahs.isEmpty()) return@launch

            val cachedKeys = repository.getCachedTajweedVerseKeys()
            val totalCount = allAyahs.size
            var completedCount = cachedKeys.size

            tajweedDownloadState.update {
                it.copy(
                    isCacheReady = false,
                    isDownloading = true,
                    downloadedCount = completedCount,
                    totalCount = totalCount,
                    hasRequestedFullDownload = true,
                )
            }

            allAyahs
                .chunked(TAJWEED_GLOBAL_WARMUP_BATCH_SIZE)
                .forEach { chunk ->
                    val pending = chunk.filter { (verseKey, _) ->
                        verseKey !in cachedKeys && verseKey !in tajweedByVerse.value && verseKey !in loadingTajweedKeys.value
                    }
                    if (pending.isEmpty()) return@forEach

                    val keys = pending.map { it.first }.toSet()
                    loadingTajweedKeys.update { it + keys }

                    val results = try {
                        coroutineScope {
                            val semaphore = Semaphore(TAJWEED_GLOBAL_WARMUP_CONCURRENCY)
                            pending.map { (verseKey, localText) ->
                                async {
                                    semaphore.withPermit {
                                        runCatching {
                                            verseKey to repository.getRemoteTajweedAnnotations(
                                                verseKey = verseKey,
                                                localText = localText,
                                            )
                                        }.onFailure { error ->
                                            Log.w(TAG, "Unable to warm tajweed cache for $verseKey", error)
                                        }.getOrNull()
                                    }
                                }
                            }.awaitAll().filterNotNull().toMap()
                        }
                    } finally {
                        loadingTajweedKeys.update { it - keys }
                    }

                    if (results.isNotEmpty()) {
                        tajweedByVerse.update { current -> current + results }
                        completedCount += results.count { it.value.isNotEmpty() }
                    }
                    tajweedDownloadState.update { current ->
                        current.copy(
                            isDownloading = true,
                            downloadedCount = completedCount.coerceAtMost(totalCount),
                            totalCount = totalCount,
                        )
                    }
                }

            val finalCachedCount = repository.getCachedTajweedVerseKeys().size
            if (finalCachedCount >= totalCount) {
                repository.markTajweedCacheReady()
                settingsStore.setTajweedFullDownloadRequested(false)
                tajweedDownloadState.update {
                    it.copy(
                        isCacheReady = true,
                        isDownloading = false,
                        downloadedCount = totalCount,
                        totalCount = totalCount,
                        hasRequestedFullDownload = false,
                    )
                }
            } else {
                tajweedDownloadState.update {
                    it.copy(
                        isCacheReady = false,
                        isDownloading = false,
                        downloadedCount = finalCachedCount,
                        totalCount = totalCount,
                        hasRequestedFullDownload = true,
                    )
                }
            }
        }
    }

    private suspend fun fetchTajweedBatch(ayahs: List<AyahUiModel>) {
        if (ayahs.isEmpty()) return

        val keys = ayahs.map { it.verseKey }.toSet()
        loadingTajweedKeys.update { it + keys }

        val results = try {
            coroutineScope {
                val semaphore = Semaphore(TAJWEED_PREFETCH_CONCURRENCY)
                ayahs.map { ayah ->
                    async {
                        semaphore.withPermit {
                            runCatching {
                                ayah.verseKey to repository.getRemoteTajweedAnnotations(
                                    verseKey = ayah.verseKey,
                                    localText = ayah.arabicText,
                                )
                            }.onFailure { error ->
                                Log.w(TAG, "Unable to prefetch tajweed for ${ayah.verseKey}", error)
                            }.getOrNull()
                        }
                    }
                }.awaitAll().filterNotNull().toMap()
            }
        } finally {
            loadingTajweedKeys.update { it - keys }
        }

        if (results.isNotEmpty()) {
            tajweedByVerse.update { current -> current + results }
        }
    }

    fun toggleTafsir(verseKey: String) {
        val updatedExpandedKeys = if (verseKey in expandedTafsirKeys.value) {
            emptySet()
        } else {
            setOf(verseKey)
        }
        expandedTafsirKeys.value = updatedExpandedKeys
        if (verseKey !in updatedExpandedKeys) return

        viewModelScope.launch {
            val sources = ensureTafsirSourcesLoaded()
            val defaultSourceId = sources.firstOrNull()?.id ?: return@launch
            val selectedSourceId = selectedTafsirSourceByVerse.value[verseKey] ?: defaultSourceId
            selectedTafsirSourceByVerse.update { it + (verseKey to selectedSourceId) }
            ensureTafsirLoaded(verseKey, selectedSourceId)
        }
    }

    fun selectTafsirSource(verseKey: String, tafsirSourceId: Int) {
        selectedTafsirSourceByVerse.update { it + (verseKey to tafsirSourceId) }
        viewModelScope.launch {
            ensureTafsirLoaded(verseKey, tafsirSourceId)
        }
    }

    fun toggleTafsirTextExpansion(verseKey: String, tafsirSourceId: Int) {
        val key = tafsirTextKey(verseKey, tafsirSourceId)
        expandedTafsirTextKeys.update { expandedKeys ->
            if (key in expandedKeys) expandedKeys - key else expandedKeys + key
        }
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun clearSearchQuery() {
        searchQuery.value = ""
    }

    fun requestAyahAudio(verseKey: String, ayahNumber: Int) {
        Log.d(
            TAG,
            "Ayah play tapped verseKey=$verseKey ayahNumber=$ayahNumber rememberedReciter=${lastSelectedReciter.value?.name}",
        )
        val ayah = AudioPickerAyah(
            verseKey = verseKey,
            ayahNumber = ayahNumber,
        )

        if (availableReciters.value.isEmpty() && !isLoadingReciters.value) {
            viewModelScope.launch {
                isLoadingReciters.value = true
                availableReciters.value = audioRepository.getSupportedReciters()
                isLoadingReciters.value = false
                if (lastSelectedReciter.value == null) {
                    val persistedReciterId = settingsStore.getLastAudioReciterId()
                    lastSelectedReciter.value = availableReciters.value.firstOrNull { it.id == persistedReciterId }
                }
                val rememberedReciter = lastSelectedReciter.value
                    ?.takeIf { cached -> availableReciters.value.any { it.id == cached.id } }
                if (rememberedReciter != null) {
                    playWithReciter(rememberedReciter, ayah)
                } else {
                    reciterPickerAyah.value = ayah
                }
            }
            return
        }

        val rememberedReciter = lastSelectedReciter.value
            ?.takeIf { cached -> availableReciters.value.any { it.id == cached.id } }
        if (rememberedReciter != null) {
            playWithReciter(rememberedReciter, ayah)
        } else {
            reciterPickerAyah.value = ayah
        }
    }

    fun dismissReciterPicker() {
        reciterPickerAyah.value = null
    }

    fun selectAudioReciter(reciter: AudioReciterUiModel) {
        val ayah = reciterPickerAyah.value ?: return
        reciterPickerAyah.value = null
        lastSelectedReciter.value = reciter
        viewModelScope.launch {
            settingsStore.updateLastAudioReciterId(reciter.id)
        }
        playWithReciter(reciter, ayah)
    }

    fun chooseOtherReciter() {
        val currentVerseKey = playingVerseKey.value ?: return
        reciterPickerAyah.value = AudioPickerAyah(
            verseKey = currentVerseKey,
            ayahNumber = currentVerseKey.substringAfter(':').toIntOrNull() ?: 1,
        )
    }

    private fun playWithReciter(reciter: AudioReciterUiModel, ayah: AudioPickerAyah) {
        viewModelScope.launch {
            audioLoadingVerseKey.value = ayah.verseKey
            clearAudioStatus()
            Log.d(TAG, "Preparing playback verseKey=${ayah.verseKey} reciter=${reciter.name}(${reciter.id})")

            runCatching {
                val chapterAudio = audioRepository.getChapterAudio(
                    reciter = reciter,
                    surahNumber = selectedSurah.value.num,
                )
                Log.d(
                    TAG,
                    "Chapter audio ready verseKey=${ayah.verseKey} reciter=${reciter.name} mode=${chapterAudio.mode} chapterCached=${audioRepository.isChapterCached(chapterAudio)}",
                )
                if (audioRepository.isChapterCached(chapterAudio)) {
                    pendingChapterAudio = null
                    startPlayback(chapterAudio, ayah.verseKey)
                } else {
                    pendingChapterAudio = chapterAudio
                    pendingAudioDownload.value = AudioDownloadPrompt(
                        reciter = reciter,
                        ayah = ayah,
                    )
                    audioLoadingVerseKey.value = null
                }
            }.onFailure { error ->
                pendingChapterAudio = null
                audioLoadingVerseKey.value = null
                showAudioStatus(error.message ?: "We couldn't prepare the audio for this ayah.", isError = true)
            }
        }
    }

    fun cancelAudioDownload() {
        pendingChapterAudio = null
        pendingAudioDownload.value = null
        audioLoadingVerseKey.value = null
    }

    fun confirmAudioDownload() {
        val prompt = pendingAudioDownload.value ?: return
        val chapterAudio = pendingChapterAudio ?: return cancelAudioDownload()
        pendingAudioDownload.value = null

        viewModelScope.launch {
            audioLoadingVerseKey.value = prompt.ayah.verseKey
            clearAudioStatus()
            Log.d(
                TAG,
                "Downloading audio verseKey=${prompt.ayah.verseKey} reciter=${chapterAudio.reciter.name}(${chapterAudio.reciter.id}) mode=${chapterAudio.mode}",
            )
            runCatching {
                audioRepository.downloadChapterAudio(chapterAudio)
                startPlayback(chapterAudio, prompt.ayah.verseKey)
            }.onFailure { error ->
                audioLoadingVerseKey.value = null
                playingVerseKey.value = null
                showAudioStatus(error.message ?: "Audio download failed for this surah.", isError = true)
            }
        }
    }

    fun toggleMiniPlayerPlayback() {
        if (playingVerseKey.value == null) return

        if (isAudioPlaying.value) {
            audioPlayer.pause()
        } else {
            audioPlayer.resume()
        }
    }

    fun skipAudioBy(deltaMs: Long) {
        if (playingVerseKey.value == null) return
        val updatedPosition = (audioPlayer.currentPositionMs() + deltaMs).coerceIn(0L, audioPlayer.durationMs())
        audioPlayer.seekTo(updatedPosition)
        audioProgressMs.value = updatedPosition
        syncCurrentVerseWithPosition(updatedPosition)
    }

    fun seekMiniPlayerTo(positionMs: Long) {
        if (playingVerseKey.value == null) return
        audioPlayer.seekTo(positionMs)
        audioProgressMs.value = positionMs
        syncCurrentVerseWithPosition(positionMs)
    }

    fun playNextAyah() {
        jumpByAyah(offset = 1)
    }

    fun playPreviousAyah() {
        jumpByAyah(offset = -1)
    }

    fun setAudioPlaybackSpeed(speed: Float) {
        playbackSpeed.value = speed
        audioPlayer.setPlaybackSpeed(speed)
    }

    fun stopMiniPlayer() {
        playbackTransitionInFlight = false
        progressJob?.cancel()
        progressJob = null
        audioPlayer.stop()
        clearPlaybackUi()
    }

    private fun clearPlaybackUi() {
        isAudioPlaying.value = false
        audioProgressMs.value = 0L
        audioDurationMs.value = 0L
        playingVerseKey.value = null
        activeReciterName.value = null
        activeChapterAudio = null
        activeVerseOrder = emptyList()
    }

    private fun startPlayback(
        chapterAudio: QuranAudioRepository.ChapterAudioMetadata,
        verseKey: String,
    ) {
        playbackTransitionInFlight = true
        activeChapterAudio = chapterAudio
        activeVerseOrder = uiState.value.ayahs.map { it.verseKey }
        audioLoadingVerseKey.value = verseKey

        viewModelScope.launch {
            runCatching {
                var resolvedMetadata = chapterAudio
                var file = audioRepository.localPlaybackFile(resolvedMetadata, verseKey)
                if (!file.exists()) {
                    resolvedMetadata = audioRepository.refreshChapterAudio(
                        reciter = chapterAudio.reciter,
                        surahNumber = chapterAudio.surahNumber,
                    )
                    activeChapterAudio = resolvedMetadata
                    file = audioRepository.ensurePlaybackFile(resolvedMetadata, verseKey)
                }

                val verseByVerse = resolvedMetadata.mode == QuranAudioRepository.PlaybackMode.VerseByVerse
                val selectedUrl = if (verseByVerse) {
                    resolvedMetadata.verseAudioUrls[verseKey]
                } else {
                    resolvedMetadata.audioUrl
                }
                val startMs = if (resolvedMetadata.mode == QuranAudioRepository.PlaybackMode.FullSurah) {
                    resolvedMetadata.timestamps[verseKey] ?: 0L
                } else {
                    0L
                }
                Log.d(
                    TAG,
                    "Starting playback verseKey=$verseKey reciter=${resolvedMetadata.reciter.name}(${resolvedMetadata.reciter.id}) verseByVerse=$verseByVerse selectedUrl=$selectedUrl localFile=${file.absolutePath} finalSeekPosition=$startMs restoredPlaybackPositionApplied=${if (verseByVerse) "none" else "timestamp"}",
                )

                audioPlayer.play(
                    file = file,
                    startMs = startMs,
                    speed = playbackSpeed.value,
                    verseByVerse = verseByVerse,
                    onStarted = {
                        playbackTransitionInFlight = false
                        clearAudioStatus()
                        playingVerseKey.value = verseKey
                        activeReciterName.value = resolvedMetadata.reciter.name
                        audioLoadingVerseKey.value = null
                        isAudioPlaying.value = true
                        audioProgressMs.value = startMs
                        audioDurationMs.value = audioPlayer.durationMs()
                        startProgressUpdates()
                    },
                    onCompleted = {
                        playbackTransitionInFlight = false
                        isAudioPlaying.value = false
                        audioProgressMs.value = audioPlayer.durationMs()
                        progressJob?.cancel()
                    },
                    onError = {
                        playbackTransitionInFlight = false
                        stopMiniPlayer()
                        audioLoadingVerseKey.value = null
                        showAudioStatus("Playback stopped because the audio source failed.", isError = true)
                    },
                )
            }.onFailure { throwable ->
                Log.e(TAG, "Failed to start playback for verseKey=$verseKey", throwable)
                playbackTransitionInFlight = false
                audioLoadingVerseKey.value = null
                isAudioPlaying.value = false
                showAudioStatus(throwable.message ?: "We couldn't start playback for this ayah.", isError = true)
            }
        }
    }

    private fun jumpByAyah(offset: Int) {
        runCatching {
            val currentVerseKey = playingVerseKey.value ?: return
            val chapterAudio = activeChapterAudio ?: return
            if (activeVerseOrder.isEmpty()) return
            val currentIndex = activeVerseOrder.indexOf(currentVerseKey)
            if (currentIndex == -1) return
            val nextIndex = (currentIndex + offset).coerceIn(0, activeVerseOrder.lastIndex)
            val targetVerseKey = activeVerseOrder[nextIndex]

            if (chapterAudio.mode == QuranAudioRepository.PlaybackMode.FullSurah && audioPlayer.hasActiveMedia()) {
                playingVerseKey.value = targetVerseKey
                val targetStart = chapterAudio.timestamps[targetVerseKey] ?: 0L
                audioPlayer.seekTo(targetStart)
                audioProgressMs.value = targetStart
                if (!audioPlayer.isPlaying()) {
                    audioPlayer.resume()
                }
                isAudioPlaying.value = true
                startProgressUpdates()
            } else {
                startPlayback(chapterAudio, targetVerseKey)
            }
        }.onFailure { throwable ->
            Log.e(TAG, "Failed to jump by ayah offset=$offset currentVerseKey=${playingVerseKey.value}", throwable)
            playbackTransitionInFlight = false
        }
    }

    private fun startProgressUpdates() {
        progressJob?.cancel()
        progressJob = viewModelScope.launch {
            while (playingVerseKey.value != null) {
                audioProgressMs.value = audioPlayer.currentPositionMs()
                audioDurationMs.value = audioPlayer.durationMs()
                syncCurrentVerseWithPosition(audioProgressMs.value)
                delay(300)
            }
        }
    }

    private fun syncCurrentVerseWithPosition(positionMs: Long) {
        val chapterAudio = activeChapterAudio ?: return
        if (chapterAudio.mode != QuranAudioRepository.PlaybackMode.FullSurah || chapterAudio.timestamps.isEmpty()) return

        val currentVerse = activeVerseOrder.lastOrNull { verseKey ->
            (chapterAudio.timestamps[verseKey] ?: Long.MAX_VALUE) <= positionMs
        } ?: activeVerseOrder.firstOrNull()

        if (currentVerse != null) {
            playingVerseKey.value = currentVerse
        }
    }

    private suspend fun resolveWordAudioReciter(): AudioReciterUiModel? {
        val available = availableReciters.value
        val remembered = lastSelectedReciter.value
            ?.takeIf { reciter -> available.isEmpty() || available.any { it.id == reciter.id } }
        if (remembered != null) return remembered

        if (available.isEmpty()) {
            availableReciters.value = audioRepository.getSupportedReciters()
        }

        val persistedReciterId = settingsStore.getLastAudioReciterId()
        val resolved = availableReciters.value.firstOrNull { it.id == persistedReciterId }
            ?: availableReciters.value.firstOrNull()
        if (resolved != null) {
            lastSelectedReciter.value = resolved
        }
        return resolved
    }

    private fun showAudioStatus(message: String, isError: Boolean) {
        audioStatusMessage.value = message
        audioStatusIsError.value = isError
    }

    private fun clearAudioStatus() {
        audioStatusMessage.value = null
        audioStatusIsError.value = false
    }

    private fun resolveWordAudioClip(
        verseWords: List<QuranAudioRepository.VerseWordAudioMetadata>,
        popup: QuranWordPopupUiState,
    ): QuranAudioRepository.VerseWordAudioMetadata? {
        val apiWords = verseWords.filter { it.isWord }
        if (apiWords.isEmpty()) return null

        val normalizedTappedWord = normalizeArabicWord(popup.arabicWord)
        val alignedApiIndex = alignLocalWordIndexToApiIndex(
            verseText = popup.verseText,
            apiWords = apiWords,
            tappedLocalWordIndex = popup.wordIndex,
        )
        val alignedMatch = alignedApiIndex
            ?.let { apiWords.getOrNull(it) }
            ?.takeIf { !it.audioUrl.isNullOrBlank() && normalizeArabicWord(it.textUthmani) == normalizedTappedWord }
        if (alignedMatch != null) return alignedMatch

        val directMatch = apiWords.firstOrNull { word ->
            word.position == popup.wordIndex &&
                normalizeArabicWord(word.textUthmani) == normalizedTappedWord &&
                !word.audioUrl.isNullOrBlank()
        }
        if (directMatch != null) return directMatch

        val indexedMatch = apiWords.getOrNull(popup.wordIndex - 1)
            ?.takeIf { !it.audioUrl.isNullOrBlank() && normalizeArabicWord(it.textUthmani) == normalizedTappedWord }
        if (indexedMatch != null) return indexedMatch

        return apiWords
            .filter { !it.audioUrl.isNullOrBlank() && normalizeArabicWord(it.textUthmani) == normalizedTappedWord }
            .minByOrNull { kotlin.math.abs(it.position - popup.wordIndex) }
            ?: apiWords.firstOrNull { it.position == popup.wordIndex && !it.audioUrl.isNullOrBlank() }
    }

    private suspend fun resolveQuranMdWordEntry(
        popup: QuranWordPopupUiState,
    ): QuranMdWordAudioEntry? {
        val verseWords = quranMdWordAudioRepository.getVerseWords(
            surah = popup.surahNumber,
            ayah = popup.ayahNumber,
        )
        if (verseWords.isEmpty()) return null

        val normalizedTappedWord = normalizeArabicWord(popup.arabicWord)
        val alignedDatasetIndex = alignLocalWordIndexToDatasetIndex(
            verseText = popup.verseText,
            datasetWords = verseWords.map { it.wordAr },
            tappedLocalWordIndex = popup.wordIndex,
        )
        val alignedMatch = alignedDatasetIndex
            ?.let { verseWords.getOrNull(it) }
            ?.takeIf { normalizeArabicWord(it.wordAr) == normalizedTappedWord }
        if (alignedMatch != null) return alignedMatch

        val directMatch = verseWords.firstOrNull { word ->
            word.wordIndex == popup.wordIndex &&
                normalizeArabicWord(word.wordAr) == normalizedTappedWord
        }
        if (directMatch != null) return directMatch

        val indexedMatch = verseWords.getOrNull(popup.wordIndex - 1)
            ?.takeIf { normalizeArabicWord(it.wordAr) == normalizedTappedWord }
        if (indexedMatch != null) return indexedMatch

        return verseWords
            .filter { normalizeArabicWord(it.wordAr) == normalizedTappedWord }
            .minByOrNull { kotlin.math.abs(it.wordIndex - popup.wordIndex) }
            ?: verseWords.firstOrNull { it.wordIndex == popup.wordIndex }
    }

    private fun alignLocalWordIndexToApiIndex(
        verseText: String,
        apiWords: List<QuranAudioRepository.VerseWordAudioMetadata>,
        tappedLocalWordIndex: Int,
    ): Int? {
        val localWords = tokenizeVerseWords(verseText)
        if (tappedLocalWordIndex !in 1..localWords.size) return null
        if (localWords.size == apiWords.size) return tappedLocalWordIndex - 1

        val localNormalized = localWords.map(::normalizeArabicWord)
        val apiNormalized = apiWords.map { normalizeArabicWord(it.textUthmani) }
        val alignment = alignWordSequences(localNormalized, apiNormalized)
        return alignment[tappedLocalWordIndex - 1]
    }

    private fun alignLocalWordIndexToDatasetIndex(
        verseText: String,
        datasetWords: List<String>,
        tappedLocalWordIndex: Int,
    ): Int? {
        val localWords = tokenizeVerseWords(verseText)
        if (tappedLocalWordIndex !in 1..localWords.size) return null
        if (localWords.size == datasetWords.size) return tappedLocalWordIndex - 1

        val localNormalized = localWords.map(::normalizeArabicWord)
        val datasetNormalized = datasetWords.map(::normalizeArabicWord)
        val alignment = alignWordSequences(localNormalized, datasetNormalized)
        return alignment[tappedLocalWordIndex - 1]
    }

    private fun tokenizeVerseWords(verseText: String): List<String> {
        return verseText
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
    }

    private fun alignWordSequences(
        localWords: List<String>,
        apiWords: List<String>,
    ): List<Int?> {
        val localSize = localWords.size
        val apiSize = apiWords.size
        val dp = Array(localSize + 1) { IntArray(apiSize + 1) }

        for (i in 0..localSize) dp[i][0] = i
        for (j in 0..apiSize) dp[0][j] = j

        for (i in 1..localSize) {
            for (j in 1..apiSize) {
                val substitutionCost = if (localWords[i - 1] == apiWords[j - 1]) 0 else 2
                dp[i][j] = minOf(
                    dp[i - 1][j] + 1,
                    dp[i][j - 1] + 1,
                    dp[i - 1][j - 1] + substitutionCost,
                )
            }
        }

        val mapping = MutableList<Int?>(localSize) { null }
        var i = localSize
        var j = apiSize
        while (i > 0 && j > 0) {
            val substitutionCost = if (localWords[i - 1] == apiWords[j - 1]) 0 else 2
            when {
                dp[i][j] == dp[i - 1][j - 1] + substitutionCost -> {
                    mapping[i - 1] = j - 1
                    i--
                    j--
                }
                dp[i][j] == dp[i - 1][j] + 1 -> {
                    i--
                }
                else -> {
                    j--
                }
            }
        }

        return mapping
    }

    private fun normalizeArabicWord(value: String): String {
        return buildString(value.length) {
            value.forEach { char ->
                when (char) {
                    '\u0640',
                    '\u06E1',
                    '\u06E2',
                    '\u06E3',
                    '\u06E5',
                    '\u06E6',
                    '\u06D6',
                    '\u06D7',
                    '\u06D8',
                    '\u06D9',
                    '\u06DA',
                    '\u06DB',
                    '\u06DC',
                    '\u06DF',
                    '\u06E0',
                    '\u06E4',
                    '\u06E7',
                    '\u06E8',
                    '\u06EA',
                    '\u06EB',
                    '\u06EC',
                    '\u06ED' -> Unit
                    else -> if (!char.isWhitespace() && !Character.isISOControl(char) && !Character.isLetterOrDigit(char).not() || char in '\u0621'..'\u064A') {
                        if (Character.getType(char) != Character.NON_SPACING_MARK.toInt() &&
                            Character.getType(char) != Character.COMBINING_SPACING_MARK.toInt() &&
                            Character.getType(char) != Character.ENCLOSING_MARK.toInt()
                        ) {
                            append(
                                when (char) {
                                    '\u0671' -> '\u0627'
                                    else -> char
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    private fun stopWordAudio() {
        if (activeWordAudioKey == null && wordPopupState.value?.isAudioLoading != true && wordPopupState.value?.isAudioPlaying != true) {
            return
        }
        val targetKey = activeWordAudioKey ?: wordPopupState.value?.audioKey()
        activeWordAudioKey = null
        wordAudioPlayer.stop()
        if (targetKey != null) {
            setWordPopupAudioState(targetKey = targetKey, isLoading = false, isPlaying = false)
        }
    }

    private fun setWordPopupAudioState(
        targetKey: String,
        isLoading: Boolean,
        isPlaying: Boolean,
    ) {
        wordPopupState.update { current ->
            if (current == null || current.audioKey() != targetKey) {
                current
            } else {
                current.copy(
                    isAudioLoading = isLoading,
                    isAudioPlaying = isPlaying,
                )
            }
        }
    }

    private fun QuranWordPopupUiState.audioKey(): String = "$surahNumber:$ayahNumber:$wordIndex"

    companion object {
        private const val TAG = "QuranReaderViewModel"
        private const val TAJWEED_PREFETCH_PRIORITY_COUNT = 14
        private const val TAJWEED_PREFETCH_BATCH_SIZE = 12
        private const val TAJWEED_PREFETCH_CONCURRENCY = 4
        private const val TAJWEED_GLOBAL_WARMUP_BATCH_SIZE = 24
        private const val TAJWEED_GLOBAL_WARMUP_CONCURRENCY = 6

        fun factory(
            repository: QuranAssetRepository,
            audioRepository: QuranAudioRepository,
            quranMdWordAudioRepository: QuranMdWordAudioRepository,
            audioPlayer: QuranAudioPlayer,
            wordAudioPlayer: QuranWordAudioPlayer,
            settingsStore: ReaderSettingsStore,
            readingPositionStore: ReadingPositionStore,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return QuranReaderViewModel(
                    repository = repository,
                    audioRepository = audioRepository,
                    quranMdWordAudioRepository = quranMdWordAudioRepository,
                    audioPlayer = audioPlayer,
                    wordAudioPlayer = wordAudioPlayer,
                    settingsStore = settingsStore,
                    readingPositionStore = readingPositionStore,
                ) as T
            }
        }
    }

    private fun clampAyah(surah: SurahInfo, ayahNumber: Int): Int {
        return ayahNumber.coerceIn(1, surah.ayat)
    }

    override fun onCleared() {
        wordAudioPlayer.release()
        stopMiniPlayer()
        audioPlayer.release()
        super.onCleared()
    }

    private suspend fun ensureTafsirSourcesLoaded(): List<TafsirSourceUiModel> {
        val cachedSources = availableTafsirSources.value
        if (cachedSources.isNotEmpty()) return cachedSources

        val loadedSources = repository.getAvailableTafsirSources()
        availableTafsirSources.value = loadedSources
        return loadedSources
    }

    private suspend fun ensureTafsirLoaded(verseKey: String, tafsirSourceId: Int) {
        val requestKey = tafsirRequestKey(verseKey, tafsirSourceId)
        val cacheKey = tafsirCacheKey(verseKey, tafsirSourceId)
        if (cacheKey in tafsirByVerse.value || requestKey in loadingTafsirKeys.value) return

        loadingTafsirKeys.update { it + requestKey }
        val tafsir = runCatching { repository.getTafsir(verseKey, tafsirSourceId) }.getOrDefault("")
        tafsirByVerse.update { it + (cacheKey to tafsir) }
        loadingTafsirKeys.update { it - requestKey }
    }

    private fun tafsirCacheKey(verseKey: String, tafsirSourceId: Int?): String = "$verseKey:${tafsirSourceId ?: 0}"

    private fun tafsirRequestKey(verseKey: String, tafsirSourceId: Int?): String = "request:$verseKey:${tafsirSourceId ?: 0}"

    private fun tafsirTextKey(verseKey: String, tafsirSourceId: Int?): String = "expanded:$verseKey:${tafsirSourceId ?: 0}"
}

private data class ReaderMetaState(
    val surah: SurahInfo,
    val settings: ReaderSettings,
    val targetAyah: Int,
    val jumpVersion: Int,
)

private data class AudioReaderState(
    val reciters: List<AudioReciterUiModel>,
    val pickerAyah: AudioPickerAyah?,
    val downloadPrompt: AudioDownloadPrompt?,
    val isLoadingReciters: Boolean,
    val loadingVerseKey: String?,
    val playingVerseKey: String?,
    val activeReciterName: String?,
    val isPlaying: Boolean,
)

private data class AudioStatusState(
    val loadingVerseKey: String?,
    val playingVerseKey: String?,
    val activeReciterName: String?,
    val isPlaying: Boolean,
)

private data class AudioTransportState(
    val playbackSpeed: Float,
    val progressMs: Long,
    val durationMs: Long,
)

private data class ReaderContentState(
    val readerMeta: ReaderMetaState,
    val ayahsForSurah: List<com.example.quranicthreads.data.model.AyahContent>,
    val expandedKeys: Set<String>,
    val tafsirState: TafsirState,
    val audioState: AudioReaderState,
)

private data class TafsirState(
    val loadingKeys: Set<String>,
    val tafsirMap: Map<String, String>,
    val sources: List<TafsirSourceUiModel>,
    val selectedSources: Map<String, Int>,
    val expandedTextKeys: Set<String>,
)

private data class AudioPickerState(
    val reciters: List<AudioReciterUiModel>,
    val pickerAyah: AudioPickerAyah?,
    val downloadPrompt: AudioDownloadPrompt?,
    val isLoadingReciters: Boolean,
)

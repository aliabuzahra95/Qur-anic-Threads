package com.example.quranicthreads.ui.screens

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.quranicthreads.data.audio.QuranAudioPlayer
import com.example.quranicthreads.data.model.ArabicFontSizeOption
import com.example.quranicthreads.data.model.AudioDownloadPrompt
import com.example.quranicthreads.data.model.AudioMiniPlayerUiState
import com.example.quranicthreads.data.model.AudioPickerAyah
import com.example.quranicthreads.data.model.AudioReciterUiModel
import com.example.quranicthreads.data.model.AyahUiModel
import com.example.quranicthreads.data.model.QuranSearchResults
import com.example.quranicthreads.data.model.QuranReaderUiState
import com.example.quranicthreads.data.model.ReaderSettings
import com.example.quranicthreads.data.model.SurahInfo
import com.example.quranicthreads.data.model.TafsirSourceUiModel
import com.example.quranicthreads.data.model.quranCatalog
import com.example.quranicthreads.data.repository.QuranAssetRepository
import com.example.quranicthreads.data.repository.QuranAudioRepository
import com.example.quranicthreads.data.settings.ReadingPositionStore
import com.example.quranicthreads.data.settings.ReaderSettingsStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class QuranReaderViewModel(
    private val repository: QuranAssetRepository,
    private val audioRepository: QuranAudioRepository,
    private val audioPlayer: QuranAudioPlayer,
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
    private val playbackSpeed = MutableStateFlow(1f)
    private val audioProgressMs = MutableStateFlow(0L)
    private val audioDurationMs = MutableStateFlow(0L)
    private val lastSelectedReciter = MutableStateFlow<AudioReciterUiModel?>(null)
    private var pendingChapterAudio: QuranAudioRepository.ChapterAudioMetadata? = null
    private var activeChapterAudio: QuranAudioRepository.ChapterAudioMetadata? = null
    private var activeVerseOrder: List<String> = emptyList()
    private var progressJob: Job? = null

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
            audioPlayer.playbackState.collect { state ->
                if (!state.hasActiveMedia && playingVerseKey.value != null) {
                    clearPlaybackUi()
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

    val uiState: StateFlow<QuranReaderUiState> = combine(
        readerMetaState,
        ayahs,
        expandedTafsirKeys,
        tafsirState,
        audioReaderState,
    ) { readerMeta, ayahsForSurah, expandedKeys, tafsirState, audioState ->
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
                    tajweedAnnotations = ayah.tajweedAnnotations,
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

    fun setArabicFontSize(size: ArabicFontSizeOption) {
        viewModelScope.launch { settingsStore.updateFontSize(size) }
    }

    fun setShowTranslation(enabled: Boolean) {
        viewModelScope.launch { settingsStore.updateShowTranslation(enabled) }
    }

    fun setTajweedEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.updateTajweed(enabled) }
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
            }.onFailure {
                pendingChapterAudio = null
                audioLoadingVerseKey.value = null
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
            Log.d(
                TAG,
                "Downloading audio verseKey=${prompt.ayah.verseKey} reciter=${chapterAudio.reciter.name}(${chapterAudio.reciter.id}) mode=${chapterAudio.mode}",
            )
            runCatching {
                audioRepository.downloadChapterAudio(chapterAudio)
                startPlayback(chapterAudio, prompt.ayah.verseKey)
            }.onFailure {
                audioLoadingVerseKey.value = null
                playingVerseKey.value = null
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
        activeChapterAudio = chapterAudio
        activeVerseOrder = uiState.value.ayahs.map { it.verseKey }
        val file = audioRepository.localPlaybackFile(chapterAudio, verseKey)
        val verseByVerse = chapterAudio.mode == QuranAudioRepository.PlaybackMode.VerseByVerse
        val selectedUrl = if (verseByVerse) {
            chapterAudio.verseAudioUrls[verseKey]
        } else {
            chapterAudio.audioUrl
        }
        val startMs = if (chapterAudio.mode == QuranAudioRepository.PlaybackMode.FullSurah) {
            chapterAudio.timestamps[verseKey] ?: 0L
        } else {
            0L
        }
        Log.d(
            TAG,
            "Starting playback verseKey=$verseKey reciter=${chapterAudio.reciter.name}(${chapterAudio.reciter.id}) verseByVerse=$verseByVerse selectedUrl=$selectedUrl localFile=${file.absolutePath} finalSeekPosition=$startMs restoredPlaybackPositionApplied=${if (verseByVerse) "none" else "timestamp"}",
        )

        audioPlayer.play(
            file = file,
            startMs = startMs,
            speed = playbackSpeed.value,
            verseByVerse = verseByVerse,
            onStarted = {
                playingVerseKey.value = verseKey
                activeReciterName.value = chapterAudio.reciter.name
                audioLoadingVerseKey.value = null
                isAudioPlaying.value = true
                audioProgressMs.value = startMs
                audioDurationMs.value = audioPlayer.durationMs()
                startProgressUpdates()
            },
            onCompleted = {
                isAudioPlaying.value = false
                audioProgressMs.value = audioPlayer.durationMs()
                progressJob?.cancel()
            },
            onError = {
                stopMiniPlayer()
                audioLoadingVerseKey.value = null
            },
        )
    }

    private fun jumpByAyah(offset: Int) {
        val currentVerseKey = playingVerseKey.value ?: return
        val chapterAudio = activeChapterAudio ?: return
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

    companion object {
        private const val TAG = "QuranReaderViewModel"

        fun factory(
            repository: QuranAssetRepository,
            audioRepository: QuranAudioRepository,
            audioPlayer: QuranAudioPlayer,
            settingsStore: ReaderSettingsStore,
            readingPositionStore: ReadingPositionStore,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return QuranReaderViewModel(
                    repository = repository,
                    audioRepository = audioRepository,
                    audioPlayer = audioPlayer,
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

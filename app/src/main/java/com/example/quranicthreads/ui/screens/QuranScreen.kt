package com.example.quranicthreads.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import com.example.quranicthreads.data.model.SurahInfo
import com.example.quranicthreads.data.model.StudyLinkedNoteReference
import com.example.quranicthreads.data.audio.QuranAudioNotificationService
import com.example.quranicthreads.data.audio.QuranAudioPlayerRegistry
import com.example.quranicthreads.data.repository.StudyRepository
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import androidx.compose.runtime.snapshotFlow
import com.example.quranicthreads.ui.components.AppIconButton
import com.example.quranicthreads.ui.components.AyahCard
import com.example.quranicthreads.ui.components.AppCard
import com.example.quranicthreads.ui.components.QuranMiniPlayer
import com.example.quranicthreads.ui.components.QuranWordDetailsSheet
import com.example.quranicthreads.ui.components.StudyConfirmDialog
import com.example.quranicthreads.ui.components.StudySearchSheet
import com.example.quranicthreads.ui.components.buildArabicText
import com.example.quranicthreads.ui.theme.AppType
import com.example.quranicthreads.ui.theme.LocalAppColors
import androidx.compose.foundation.lazy.rememberLazyListState
import kotlinx.coroutines.launch

@Composable
fun QuranScreen(
    viewModel: QuranReaderViewModel,
    reflectionsViewModel: ReflectionsViewModel,
    studyRepository: StudyRepository,
    onOpenSettings: () -> Unit,
    onOpenStudyNote: (Long, Long?, Long) -> Unit,
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val miniPlayer by viewModel.miniPlayerState.collectAsState()
    val reflectionFlow = remember(uiState.selectedSurah.num) {
        reflectionsViewModel.observeReflectionsForSurah(uiState.selectedSurah.num)
    }
    val bookmarkFlow = remember(uiState.selectedSurah.num) {
        reflectionsViewModel.observeBookmarksForSurah(uiState.selectedSurah.num)
    }
    val linkedStudyNotesFlow = remember(uiState.selectedSurah.num) {
        studyRepository.observeLinkedNotesForSurah(uiState.selectedSurah.num)
    }
    val reflectionsByAyah by reflectionFlow
        .collectAsState(initial = emptyMap())
    val bookmarkedAyahs by bookmarkFlow.collectAsState(initial = emptySet())
    val linkedStudyNotesByAyah by linkedStudyNotesFlow.collectAsState(initial = emptyMap())
    val C = LocalAppColors.current
    var showSelector by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var selectedAyahActions by remember { mutableStateOf<AyahActionsUi?>(null) }
    var linkedNotesSheetState by remember { mutableStateOf<Pair<Int, List<StudyLinkedNoteReference>>?>(null) }
    val arabicStyle = remember(uiState.settings.arabicFontPercent) {
        AppType.arabicAyah(uiState.settings.arabicTextSize)
    }
    val translationStyle = remember(uiState.settings.translationFontPercent) {
        AppType.translationBody(uiState.settings.translationTextSize)
    }
    val searchQuery by viewModel.quranSearchQuery.collectAsState()
    val searchResults by viewModel.quranSearchResults.collectAsState()
    val wordPopupState by viewModel.wordPopupUiState.collectAsState()
    val hasBismillahHeader = uiState.selectedSurah.num != 9
    val initialListIndex = remember(uiState.selectedSurah.num, uiState.restoredAyah, hasBismillahHeader) {
        ((uiState.restoredAyah - 1).coerceAtLeast(0) + if (hasBismillahHeader) 1 else 0)
    }
    val listState = rememberLazyListState()

    LaunchedEffect(
        listState,
        uiState.selectedSurah.num,
        uiState.ayahs.size,
        hasBismillahHeader,
        initialListIndex,
    ) {
        var restoreSettled = listState.firstVisibleItemIndex == initialListIndex

        snapshotFlow { listState.firstVisibleItemIndex }
            .map {
                val firstVisibleIndex = listState.firstVisibleItemIndex
                if (!restoreSettled) {
                    restoreSettled = firstVisibleIndex == initialListIndex
                    return@map null
                }

                val visibleItems = listState.layoutInfo.visibleItemsInfo
                val viewportAnchor = listState.layoutInfo.viewportStartOffset +
                    ((listState.layoutInfo.viewportEndOffset - listState.layoutInfo.viewportStartOffset) * 0.22f).toInt()
                val anchorItem = visibleItems.minByOrNull { item ->
                    kotlin.math.abs((item.offset + item.size / 2) - viewportAnchor)
                }
                val trackedIndex = anchorItem?.index ?: firstVisibleIndex
                val ayahIndex = if (hasBismillahHeader) {
                    (trackedIndex - 1).coerceAtLeast(0)
                } else {
                    trackedIndex.coerceAtLeast(0)
                }
                uiState.ayahs.getOrNull(ayahIndex)?.ayahNumber
            }
            .filterNotNull()
            .distinctUntilChanged()
            .collect { visibleAyah ->
                viewModel.updateLastReadPosition(
                    surahNumber = uiState.selectedSurah.num,
                    ayahNumber = visibleAyah,
                )
            }
    }

    LaunchedEffect(uiState.selectedSurah.num, uiState.jumpToAyahVersion, uiState.ayahs.size) {
        if (uiState.ayahs.isNotEmpty()) {
            val maxIndex = uiState.ayahs.lastIndex + if (hasBismillahHeader) 1 else 0
            val targetIndex = initialListIndex.coerceIn(0, maxIndex.coerceAtLeast(0))
            if (listState.firstVisibleItemIndex != targetIndex) {
                listState.scrollToItem(targetIndex)
            }
        }
    }

    LaunchedEffect(
        uiState.selectedSurah.num,
        uiState.settings.tajweedEnabled,
        uiState.ayahs.map { it.verseKey to it.arabicText },
    ) {
        if (uiState.settings.tajweedEnabled) {
            viewModel.prefetchTajweedForSurah(
                surahNumber = uiState.selectedSurah.num,
                ayahs = uiState.ayahs,
            )
        }
    }

    LaunchedEffect(uiState.playingVerseKey, uiState.selectedSurah.num, uiState.ayahs.size, hasBismillahHeader) {
        val playingVerseKey = uiState.playingVerseKey ?: return@LaunchedEffect
        val ayahIndex = uiState.ayahs.indexOfFirst { it.verseKey == playingVerseKey }
        if (ayahIndex == -1) return@LaunchedEffect

        val targetIndex = ayahIndex + if (hasBismillahHeader) 1 else 0
        val visibleIndices = listState.layoutInfo.visibleItemsInfo.map { it.index }
        val isAlreadyVisible = targetIndex in visibleIndices

        if (!isAlreadyVisible) {
            val anchoredIndex = (targetIndex - 1).coerceAtLeast(0)
            listState.animateScrollToItem(anchoredIndex)
        }
    }

    LaunchedEffect(
        miniPlayer?.verseKey,
        miniPlayer?.isPlaying,
        miniPlayer?.ayahNumber,
        uiState.activeReciterName,
        uiState.selectedSurah.name,
    ) {
        val player = miniPlayer
        if (player == null) {
            QuranAudioNotificationService.stop(context.applicationContext)
        } else {
            QuranAudioPlayerRegistry.notificationTitle = "${uiState.selectedSurah.name}  Ayah ${player.ayahNumber}"
            QuranAudioPlayerRegistry.notificationSubtitle = uiState.activeReciterName ?: player.reciterName
            QuranAudioNotificationService.startOrUpdate(
                context = context.applicationContext,
                title = QuranAudioPlayerRegistry.notificationTitle,
                subtitle = QuranAudioPlayerRegistry.notificationSubtitle,
            )
        }
    }

    LaunchedEffect(viewModel, context) {
        viewModel.preloadWordRoots(context.applicationContext)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(C.bg),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            QuranTopBar(
                surah = uiState.selectedSurah,
                onTapSurah = { showSelector = true },
                onOpenSettings = onOpenSettings,
                onOpenSearch = { showSearch = true },
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 15.dp),
                state = listState,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (hasBismillahHeader) {
                    item {
                        BismillahHeader(
                            surahName = uiState.selectedSurah.name,
                            surahArabic = uiState.selectedSurah.arabic,
                        )
                    }
                }

                itemsIndexed(items = uiState.ayahs, key = { _, ayah -> ayah.verseKey }) { index, ayah ->
                    val previousPageNumber = uiState.ayahs.getOrNull(index - 1)?.pageNumber
                    if (index == 0 || previousPageNumber != ayah.pageNumber) {
                        PageMarker(pageNumber = ayah.pageNumber)
                    }
                    LaunchedEffect(ayah.verseKey, ayah.arabicText, uiState.settings.tajweedEnabled) {
                        if (uiState.settings.tajweedEnabled && ayah.tajweedAnnotations.isEmpty()) {
                            viewModel.ensureTajweedLoaded(
                                verseKey = ayah.verseKey,
                                localText = ayah.arabicText,
                            )
                        }
                    }
                    val reflectionPreview = reflectionsByAyah[ayah.ayahNumber]?.preview.orEmpty()
                    val renderedArabic = remember(
                        ayah.verseKey,
                        ayah.arabicText,
                        ayah.tajweedAnnotations,
                        uiState.settings.tajweedEnabled,
                        C.isDark,
                    ) {
                        buildArabicText(
                            text = ayah.arabicText,
                            annotations = ayah.tajweedAnnotations,
                            tajweedEnabled = uiState.settings.tajweedEnabled,
                            colors = C,
                        )
                    }
                    AyahCard(
                        ayahNumber = ayah.ayahNumber,
                        arabicText = renderedArabic,
                        arabicStyle = arabicStyle,
                        translationStyle = translationStyle,
                        translation = ayah.translation,
                        showTranslation = uiState.settings.showTranslation,
                        tafsir = ayah.tafsir,
                        isTafsirLoading = ayah.isTafsirLoading,
                        isTafsirExpanded = ayah.isTafsirExpanded,
                        tafsirSources = ayah.tafsirSources,
                        selectedTafsirSourceId = ayah.selectedTafsirSourceId,
                        isTafsirTextExpanded = ayah.isTafsirTextExpanded,
                        reflectionPreview = reflectionPreview,
                        linkedStudyNoteCount = linkedStudyNotesByAyah[ayah.ayahNumber].orEmpty().size,
                        isBookmarked = ayah.ayahNumber in bookmarkedAyahs,
                        isAudioPlaying = ayah.isAudioPlaying,
                        isAudioLoading = ayah.isAudioLoading,
                        isAudioActive = ayah.isAudioActive,
                        onToggleBookmark = {
                            reflectionsViewModel.toggleBookmark(
                                surahNumber = uiState.selectedSurah.num,
                                ayahNumber = ayah.ayahNumber,
                            )
                        },
                        onPlayAudio = {
                            viewModel.requestAyahAudio(
                                verseKey = ayah.verseKey,
                                ayahNumber = ayah.ayahNumber,
                            )
                        },
                        onOpenActions = {
                            val reflection = reflectionsByAyah[ayah.ayahNumber]
                            selectedAyahActions = AyahActionsUi(
                                surahNumber = uiState.selectedSurah.num,
                                ayahNumber = ayah.ayahNumber,
                                referenceLabel = "${uiState.selectedSurah.name} ${uiState.selectedSurah.num}:${ayah.ayahNumber}",
                                arabicText = ayah.arabicText,
                                translation = ayah.translation,
                                isBookmarked = ayah.ayahNumber in bookmarkedAyahs,
                                hasReflection = reflection != null,
                                hasTags = reflection?.tags?.isNotEmpty() == true,
                            )
                        },
                        onOpenLinkedStudyNotes = {
                            val linkedNotes = linkedStudyNotesByAyah[ayah.ayahNumber].orEmpty()
                            if (linkedNotes.isNotEmpty()) {
                                linkedNotesSheetState = ayah.ayahNumber to linkedNotes
                            }
                        },
                        onToggleTafsir = { viewModel.toggleTafsir(ayah.verseKey) },
                        onSelectTafsirSource = { sourceId ->
                            viewModel.selectTafsirSource(ayah.verseKey, sourceId)
                        },
                        onToggleTafsirTextExpansion = {
                            ayah.selectedTafsirSourceId?.let { sourceId ->
                                viewModel.toggleTafsirTextExpansion(ayah.verseKey, sourceId)
                            }
                        },
                        onAddReflection = {
                            reflectionsViewModel.openEditor(
                                surah = uiState.selectedSurah,
                                ayahNumber = ayah.ayahNumber,
                            )
                        },
                        onTapArabicWord = { wordIndex, wordText ->
                            viewModel.onArabicWordTapped(
                                context = context.applicationContext,
                                surahNumber = uiState.selectedSurah.num,
                                ayahNumber = ayah.ayahNumber,
                                wordIndex = wordIndex,
                                arabicWord = wordText,
                                verseText = ayah.arabicText,
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                item { Spacer(Modifier.height(if (miniPlayer != null) 172.dp else 16.dp)) }
            }
        }

        QuranWordDetailsSheet(
            state = wordPopupState,
            onDismiss = viewModel::dismissWordPopup,
            onPlayWordAudio = viewModel::toggleWordAudioPlayback,
        )

        miniPlayer?.let { player ->
            QuranMiniPlayer(
                surahName = uiState.selectedSurah.name,
                player = player,
                currentReciterName = uiState.lastSelectedReciterName,
                onTogglePlayback = viewModel::toggleMiniPlayerPlayback,
                onSkipBack = { viewModel.skipAudioBy(-10_000L) },
                onSkipForward = { viewModel.skipAudioBy(10_000L) },
                onPreviousAyah = viewModel::playPreviousAyah,
                onNextAyah = viewModel::playNextAyah,
                onSeekTo = viewModel::seekMiniPlayerTo,
                onSetSpeed = viewModel::setAudioPlaybackSpeed,
                onChooseOtherReciter = viewModel::chooseOtherReciter,
                onClose = viewModel::stopMiniPlayer,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 15.dp, vertical = 12.dp),
            )
        }

        uiState.audioStatusMessage?.let { message ->
            AppCard(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(
                        start = 15.dp,
                        end = 15.dp,
                        bottom = if (miniPlayer != null) 122.dp else 20.dp,
                    )
                    .fillMaxWidth(),
                accentColor = if (uiState.audioStatusIsError) Color(0x40D97070) else C.accentBar,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = message,
                        style = AppType.bodyText,
                        color = if (uiState.audioStatusIsError) Color(0xFFFFD5D5) else C.textPrimary,
                    )
                    Text(
                        text = "Dismiss",
                        style = AppType.secondaryText,
                        color = C.textSecondary,
                        modifier = Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = viewModel::dismissAudioStatus,
                        ),
                    )
                }
            }
        }

        ReciterPickerSheet(
            visible = uiState.reciterPickerAyah != null,
            ayahNumber = uiState.reciterPickerAyah?.ayahNumber ?: 0,
            reciters = uiState.availableReciters,
            isLoading = uiState.isLoadingReciters,
            onDismiss = viewModel::dismissReciterPicker,
            onSelect = viewModel::selectAudioReciter,
        )

        uiState.pendingAudioDownload?.let {
            StudyConfirmDialog(
                title = "Download audio for this surah?",
                message = "Download ${uiState.selectedSurah.name} audio with ${it.reciter.name} so playback can start from ayah ${it.ayah.ayahNumber}.",
                confirmLabel = "Download",
                dismissLabel = "Cancel",
                onConfirm = viewModel::confirmAudioDownload,
                onDismiss = viewModel::cancelAudioDownload,
            )
        }

        if (showSelector) {
            SurahSelectorSheet(
                visible = showSelector,
                currentSurahNum = uiState.selectedSurah.num,
                onClose = { showSelector = false },
                onSelect = { selected ->
                    viewModel.selectSurah(selected)
                    showSelector = false
                },
            )
        }

        StudySearchSheet(
            visible = showSearch,
            title = "Search Qur'an",
            query = searchQuery,
            placeholder = "Search surah, ayah, Arabic, or translation...",
            onQueryChange = viewModel::updateSearchQuery,
            onDismiss = {
                showSearch = false
                viewModel.clearSearchQuery()
            },
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 15.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (searchQuery.isBlank()) {
                    item {
                        AppCard(accentColor = C.accentBar) {
                            Text(
                                text = "Search by surah name, ayah reference, Arabic text, or English translation.",
                                style = AppType.bodyText,
                                color = C.textBody,
                            )
                        }
                    }
                } else {
                    if (searchResults.surahs.isNotEmpty()) {
                        item {
                            Text(
                                text = "SURAHS",
                                style = AppType.sectionHeader.copy(fontSize = 10.sp, letterSpacing = 1.sp),
                                color = C.sectionLabel,
                                modifier = Modifier.padding(top = 2.dp, bottom = 2.dp),
                            )
                        }
                        items(searchResults.surahs.size) { index ->
                            val result = searchResults.surahs[index]
                            AppCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) {
                                        viewModel.selectSurah(
                                            com.example.quranicthreads.data.model.quranCatalog.first { it.num == result.surahNumber }
                                        )
                                        showSearch = false
                                        viewModel.clearSearchQuery()
                                    },
                                accentColor = C.accentBar,
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column {
                                        Text(result.surahName, style = AppType.cardTitle, color = C.textPrimary)
                                        Text(
                                            text = "${result.ayahCount} ayahs",
                                            style = AppType.secondaryText,
                                            color = C.textSecondary,
                                        )
                                    }
                                    Text(
                                        text = result.surahArabic,
                                        style = AppType.arabicDecorative,
                                        color = C.arabicOpacity,
                                    )
                                }
                            }
                        }
                    }

                    if (searchResults.ayahs.isNotEmpty()) {
                        item {
                            Text(
                                text = "AYAHS",
                                style = AppType.sectionHeader.copy(fontSize = 10.sp, letterSpacing = 1.sp),
                                color = C.sectionLabel,
                                modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
                            )
                        }
                        items(searchResults.ayahs.size) { index ->
                            val result = searchResults.ayahs[index]
                            AppCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) {
                                        viewModel.openAyah(result.surahNumber, result.ayahNumber)
                                        showSearch = false
                                        viewModel.clearSearchQuery()
                                    },
                                accentColor = C.accentBar,
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "${result.surahName} ${result.surahNumber}:${result.ayahNumber}",
                                        style = AppType.cardSubtitle,
                                        color = C.primaryText,
                                    )
                                    Text(
                                        text = "Ayah ${result.ayahNumber}",
                                        style = AppType.actionPill,
                                        color = C.textSecondary,
                                    )
                                }
                                Text(
                                    text = result.arabicText,
                                    style = AppType.arabicAyah,
                                    color = C.textPrimary,
                                    textAlign = TextAlign.Right,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp, bottom = 6.dp),
                                    maxLines = 2,
                                )
                                if (result.translation.isNotBlank()) {
                                    Text(
                                        text = result.translation,
                                        style = AppType.bodyText,
                                        color = C.textBody,
                                        maxLines = 2,
                                        lineHeight = AppType.bodyText.fontSize * 1.5f,
                                    )
                                }
                            }
                        }
                    }

                    if (searchResults.surahs.isEmpty() && searchResults.ayahs.isEmpty()) {
                        item {
                            AppCard(accentColor = C.accentBar) {
                                Text(
                                    text = "No Qur'an matches found for \"$searchQuery\".",
                                    style = AppType.bodyText,
                                    color = C.textBody,
                                )
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(8.dp)) }
            }
        }

        AyahActionsSheet(
            actions = selectedAyahActions,
            onDismiss = { selectedAyahActions = null },
            onCopy = {
                selectedAyahActions?.let { copyAyahToClipboard(context, it) }
            },
            onShare = {
                selectedAyahActions?.let { shareAyah(context, it) }
            },
            onToggleBookmark = {
                selectedAyahActions?.let { action ->
                    reflectionsViewModel.toggleBookmark(action.surahNumber, action.ayahNumber)
                }
            },
            onEditReflection = {
                selectedAyahActions?.let { action ->
                    val surah = com.example.quranicthreads.data.model.quranCatalog
                        .firstOrNull { it.num == action.surahNumber }
                        ?: com.example.quranicthreads.data.model.quranCatalog.first()
                    reflectionsViewModel.openEditor(surah, action.ayahNumber)
                }
            },
            onManageTags = {
                selectedAyahActions?.let { action ->
                    val surah = com.example.quranicthreads.data.model.quranCatalog
                        .firstOrNull { it.num == action.surahNumber }
                        ?: com.example.quranicthreads.data.model.quranCatalog.first()
                    reflectionsViewModel.openEditorWithTagSheet(surah, action.ayahNumber)
                }
            },
        )

        linkedNotesSheetState?.let { linkedState ->
            val ayahNumber = linkedState.first
            val linkedNotes = linkedState.second
            StudyLinkedNotesSheet(
                ayahReference = "${uiState.selectedSurah.name} ${uiState.selectedSurah.num}:$ayahNumber",
                notes = linkedNotes,
                onDismiss = { linkedNotesSheetState = null },
                onOpenNote = { note ->
                    linkedNotesSheetState = null
                    onOpenStudyNote(note.collectionId, note.sectionId, note.noteId)
                },
            )
        }
    }
}

private fun buildAyahShareText(actions: AyahActionsUi): String {
    return buildString {
        append(actions.referenceLabel)
        append('\n')
        append('\n')
        append(actions.arabicText)
        if (actions.translation.isNotBlank()) {
            append('\n')
            append('\n')
            append(actions.translation)
        }
    }
}

private fun copyAyahToClipboard(context: Context, actions: AyahActionsUi) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(
        ClipData.newPlainText("Ayah", buildAyahShareText(actions))
    )
}

private fun shareAyah(context: Context, actions: AyahActionsUi) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, buildAyahShareText(actions))
    }
    context.startActivity(Intent.createChooser(intent, "Share ayah"))
}

@Composable
private fun PageMarker(pageNumber: Int) {
    val C = LocalAppColors.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            thickness = 1.dp,
            color = C.dividerLine,
        )
        Text(
            text = "Page $pageNumber",
            style = AppType.secondaryText,
            color = C.textSecondary,
        )
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            thickness = 1.dp,
            color = C.dividerLine,
        )
    }
}

@Composable
private fun QuranTopBar(
    surah: SurahInfo,
    onTapSurah: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSearch: () -> Unit,
) {
    val C = LocalAppColors.current
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(C.bg)
            .padding(horizontal = 15.dp, vertical = 7.dp)
            .padding(bottom = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onTapSurah,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(surah.name, style = AppType.quranTopBar, color = C.textPrimary)
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = "Select Surah",
                        tint = C.textMuted,
                        modifier = Modifier.padding(top = 1.dp),
                    )
                }
                Text(
                    text = "${surah.ayat} ayat · ${surah.type} · Juz ${surah.juz}",
                    style = AppType.smallText,
                    color = C.textSecondary,
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppIconButton(onClick = onOpenSettings) {
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = "Settings",
                    tint = C.textSecondary,
                    modifier = Modifier.size(16.dp),
                )
            }
            AppIconButton(onClick = onOpenSearch) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = "Search",
                    tint = C.textSecondary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun BismillahHeader(surahName: String, surahArabic: String) {
    val C = LocalAppColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "بِسۡمِ ٱللَّهِ ٱلرَّحۡمَٰنِ ٱلرَّحِيمِ",
            style = AppType.arabicBismillah.copy(textDirection = TextDirection.Rtl),
            color = C.textPrimary,
            textAlign = TextAlign.Center,
            lineHeight = AppType.arabicBismillah.fontSize * 1.6f,
            modifier = Modifier.padding(bottom = 6.dp),
        )
        Text(
            text = "SURAH ${"$surahName · $surahArabic".uppercase()}",
            style = AppType.sectionHeader.copy(fontSize = 10.sp, letterSpacing = 1.sp),
            color = C.sectionLabel,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        HorizontalDivider(color = C.dividerLine, thickness = 1.dp)
        Spacer(Modifier.height(14.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudyLinkedNotesSheet(
    ayahReference: String,
    notes: List<StudyLinkedNoteReference>,
    onDismiss: () -> Unit,
    onOpenNote: (StudyLinkedNoteReference) -> Unit,
) {
    val c = LocalAppColors.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    fun dismiss() {
        scope.launch {
            sheetState.hide()
            onDismiss()
        }
    }

    ModalBottomSheet(
        onDismissRequest = ::dismiss,
        sheetState = sheetState,
        containerColor = c.surface,
        contentColor = c.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 15.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Linked Notes",
                style = AppType.cardTitle,
                color = c.textPrimary,
            )
            Text(
                text = ayahReference,
                style = AppType.secondaryText,
                color = c.textSecondary,
            )
            notes.forEach { note ->
                AppCard(
                    onClick = { onOpenNote(note) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = note.noteTitle,
                            style = AppType.cardSubtitle,
                            color = c.textPrimary,
                        )
                        Text(
                            text = note.parentLabel,
                            style = AppType.smallText,
                            color = c.sectionLabel,
                        )
                        if (note.preview.isNotBlank()) {
                            Text(
                                text = note.preview,
                                style = AppType.secondaryText,
                                color = c.textBody,
                                maxLines = 2,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

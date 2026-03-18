package com.example.quranicthreads.navigation

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.quranicthreads.data.audio.QuranAudioPlayer
import com.example.quranicthreads.data.audio.QuranAudioPlayerRegistry
import com.example.quranicthreads.data.audio.QuranWordAudioPlayer
import com.example.quranicthreads.data.backup.AppBackupManager
import com.example.quranicthreads.data.local.AppDatabase
import com.example.quranicthreads.data.model.ReflectionListItemUi
import com.example.quranicthreads.data.model.ThemePreference
import com.example.quranicthreads.data.repository.BookmarkRepository
import com.example.quranicthreads.data.repository.QuranAssetRepository
import com.example.quranicthreads.data.repository.QuranAudioRepository
import com.example.quranicthreads.data.repository.QuranMdWordAudioRepository
import com.example.quranicthreads.data.repository.ReflectionRepository
import com.example.quranicthreads.data.repository.StudyRepository
import com.example.quranicthreads.data.settings.ReadingPositionStore
import com.example.quranicthreads.data.settings.ReaderSettingsStore
import com.example.quranicthreads.data.supabase.SupabaseAuthRepository
import com.example.quranicthreads.data.supabase.SupabaseSessionStore
import com.example.quranicthreads.data.supabase.SupabaseStudySyncRepository
import com.example.quranicthreads.data.supabase.SupabaseSyncRepository
import com.example.quranicthreads.ui.components.StudyConfirmDialog
import com.example.quranicthreads.ui.screens.*
import com.example.quranicthreads.ui.theme.AppType
import com.example.quranicthreads.ui.theme.LocalAppColors
import kotlinx.coroutines.launch

// ─── Route constants ──────────────────────────────────────────────────────────
object Routes {
    const val HOME          = "home"
    const val QURAN         = "quran"
    const val THREADS       = "threads"
    const val REFLECTIONS   = "reflections"
}

// ─── Bottom nav tab descriptors ───────────────────────────────────────────────
private data class NavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val navTabs = listOf(
    NavTab(Routes.HOME,        "HOME",        Icons.Filled.Home,  Icons.Outlined.Home),
    NavTab(Routes.QURAN,       "QUR'AN",      Icons.Filled.Book,  Icons.Outlined.Book),
    NavTab(Routes.THREADS,     "STUDY",       Icons.Filled.Folder, Icons.Outlined.Folder),
    NavTab(Routes.REFLECTIONS, "REFLECTIONS", Icons.Filled.Edit,  Icons.Outlined.Edit),
)

// ─── AppNavigation ────────────────────────────────────────────────────────────
@Composable
fun AppNavigation(
    selectedTheme: ThemePreference,
    onToggleTheme: () -> Unit,
    onSelectTheme: (ThemePreference) -> Unit,
    onOpenAuthScreen: () -> Unit,
) {
    val C = LocalAppColors.current
    val context = LocalContext.current.applicationContext
    val coroutineScope = rememberCoroutineScope()
    val quranRepository = remember(context) { QuranAssetRepository(context) }
    val quranAudioRepository = remember(context) { QuranAudioRepository(context) }
    val quranMdWordAudioRepository = remember(context) { QuranMdWordAudioRepository(context) }
    val quranAudioPlayer = remember { QuranAudioPlayer() }
    val quranWordAudioPlayer = remember { QuranWordAudioPlayer() }
    LaunchedEffect(quranAudioPlayer) {
        QuranAudioPlayerRegistry.player = quranAudioPlayer
    }
    DisposableEffect(quranAudioPlayer, quranWordAudioPlayer) {
        onDispose {
            quranAudioPlayer.release()
            quranWordAudioPlayer.release()
            if (QuranAudioPlayerRegistry.player === quranAudioPlayer) {
                QuranAudioPlayerRegistry.player = null
            }
        }
    }
    val appDatabase = remember(context) { AppDatabase.getInstance(context) }
    val reflectionRepository = remember(appDatabase) {
        ReflectionRepository(
            reflectionDao = appDatabase.reflectionDao(),
            tagDao = appDatabase.tagDao(),
        )
    }
    val bookmarkRepository = remember(appDatabase) {
        BookmarkRepository(appDatabase.bookmarkDao())
    }
    val readerSettingsStore = remember(context) { ReaderSettingsStore(context) }
    val readingPositionStore = remember(context) { ReadingPositionStore(context) }
    val studyRepository = remember(context) { StudyRepository.getInstance(context) }
    val backupManager = remember(appDatabase, readerSettingsStore, readingPositionStore) {
        AppBackupManager(
            context = context,
            database = appDatabase,
            readerSettingsStore = readerSettingsStore,
            readingPositionStore = readingPositionStore,
            studyRepository = studyRepository,
        )
    }
    val supabaseSessionStore = remember(context) { SupabaseSessionStore(context) }
    val supabaseAuthRepository = remember(supabaseSessionStore) { SupabaseAuthRepository(supabaseSessionStore) }
    val supabaseSyncRepository = remember(supabaseAuthRepository) { SupabaseSyncRepository(supabaseAuthRepository) }
    val supabaseStudySyncRepository = remember(supabaseAuthRepository) { SupabaseStudySyncRepository(supabaseAuthRepository) }
    val quranReaderViewModel: QuranReaderViewModel = viewModel(
        factory = QuranReaderViewModel.factory(
            repository = quranRepository,
            audioRepository = quranAudioRepository,
            quranMdWordAudioRepository = quranMdWordAudioRepository,
            audioPlayer = quranAudioPlayer,
            wordAudioPlayer = quranWordAudioPlayer,
            settingsStore = readerSettingsStore,
            readingPositionStore = readingPositionStore,
        )
    )
    val reflectionsViewModel: ReflectionsViewModel = viewModel(
        factory = ReflectionsViewModel.factory(reflectionRepository, bookmarkRepository, quranRepository)
    )
    val supabaseSyncViewModel: SupabaseSyncViewModel = viewModel(
        factory = SupabaseSyncViewModel.factory(
            authRepository = supabaseAuthRepository,
            syncRepository = supabaseSyncRepository,
            studySyncRepository = supabaseStudySyncRepository,
            backupManager = backupManager,
            reflectionRepository = reflectionRepository,
            bookmarkRepository = bookmarkRepository,
            readerSettingsStore = readerSettingsStore,
            readingPositionStore = readingPositionStore,
            studyRepository = studyRepository,
        )
    )
    val quranUiState by quranReaderViewModel.uiState.collectAsState()
    val tajweedDownloadState by quranReaderViewModel.tajweedDownloadUiState.collectAsState()
    val reflectionActionsState by reflectionsViewModel.actionsState.collectAsState()
    LaunchedEffect(quranReaderViewModel) {
        QuranAudioPlayerRegistry.onPrevious = quranReaderViewModel::playPreviousAyah
        QuranAudioPlayerRegistry.onNext = quranReaderViewModel::playNextAyah
        QuranAudioPlayerRegistry.onStop = quranReaderViewModel::stopMiniPlayer
    }
    LaunchedEffect(quranReaderViewModel, quranUiState.settings.tajweedEnabled) {
        if (quranUiState.settings.tajweedEnabled) {
            quranReaderViewModel.startGlobalTajweedWarmup()
        }
    }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var isStudyEditorOpen by remember { mutableStateOf(false) }
    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { navTabs.size },
    )
    val activeTab = navTabs.getOrNull(pagerState.currentPage)?.route ?: Routes.HOME

    fun navigateToTopLevel(route: String) {
        val pageIndex = navTabs.indexOfFirst { it.route == route }
        if (pageIndex < 0) return
        coroutineScope.launch {
            pagerState.animateScrollToPage(pageIndex)
        }
    }

    BackHandler(enabled = pagerState.currentPage != 0) {
        navigateToTopLevel(Routes.HOME)
    }

    // Outer Box fills entire screen (including system bar areas) with app background.
    // Inner Column is padded away from system bars so content is never hidden.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(C.bg),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars),
        ) {
            Box(modifier = Modifier.weight(1f)) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    beyondViewportPageCount = 1,
                    userScrollEnabled = !isStudyEditorOpen,
                ) { page ->
                    when (navTabs[page].route) {
                        Routes.HOME -> HomeScreen(
                            isDark = selectedTheme.isDark,
                            onToggleTheme = onToggleTheme,
                            onOpenSettings = { showSettingsSheet = true },
                            readingPositionStore = readingPositionStore,
                            reflectionsViewModel = reflectionsViewModel,
                            studyRepository = studyRepository,
                            onOpenReflection = { reflectionId ->
                                reflectionsViewModel.focusReflection(reflectionId)
                                navigateToTopLevel(Routes.REFLECTIONS)
                            },
                            onOpenAyah = { surahNumber, ayahNumber ->
                                quranReaderViewModel.openAyah(surahNumber, ayahNumber)
                                navigateToTopLevel(Routes.QURAN)
                            },
                            onOpenStudyNote = { collectionId, sectionId, noteId ->
                                studyRepository.requestOpenEditor(
                                    collectionId = collectionId,
                                    sectionId = sectionId,
                                    noteId = noteId,
                                )
                                navigateToTopLevel(Routes.THREADS)
                            },
                            onCreateGeneralNote = {
                                coroutineScope.launch {
                                    val generalCollectionId = studyRepository.getOrCreateCollection("General")
                                    val noteId = studyRepository.createEmptyNote(collectionId = generalCollectionId)
                                    studyRepository.requestOpenEditor(
                                        collectionId = generalCollectionId,
                                        sectionId = null,
                                        noteId = noteId,
                                    )
                                    navigateToTopLevel(Routes.THREADS)
                                }
                            },
                        )

                        Routes.QURAN -> QuranScreen(
                            viewModel = quranReaderViewModel,
                            reflectionsViewModel = reflectionsViewModel,
                            studyRepository = studyRepository,
                            onOpenSettings = { showSettingsSheet = true },
                            onOpenStudyNote = { collectionId, sectionId, noteId ->
                                studyRepository.requestOpenEditor(
                                    collectionId = collectionId,
                                    sectionId = sectionId,
                                    noteId = noteId,
                                )
                                navigateToTopLevel(Routes.THREADS)
                            },
                        )

                        Routes.THREADS -> StudyScreen(
                            repository = studyRepository,
                            quranRepository = quranRepository,
                            onEditorOpenChanged = { isOpen ->
                                isStudyEditorOpen = isOpen
                            },
                        )

                        Routes.REFLECTIONS -> ReflectionsScreen(
                            viewModel = reflectionsViewModel,
                            onOpenAyah = { surahNumber, ayahNumber ->
                                quranReaderViewModel.openAyah(surahNumber, ayahNumber)
                                navigateToTopLevel(Routes.QURAN)
                            },
                            onLinkReflectionToAyah = {
                                navigateToTopLevel(Routes.QURAN)
                            },
                        )
                    }
                }
            }

            val reflectionEditorState by reflectionsViewModel.editorState.collectAsState()
            val availableTags by reflectionsViewModel.allTags.collectAsState()
            ReflectionEditorSheet(
                state = reflectionEditorState,
                availableTags = availableTags,
                onDismiss = reflectionsViewModel::closeEditor,
                onTitleChanged = reflectionsViewModel::updateTitle,
                onContentChanged = reflectionsViewModel::updateDraft,
                onSave = reflectionsViewModel::saveEditor,
                onOpenTagSheet = reflectionsViewModel::openTagSheet,
                onCloseTagSheet = reflectionsViewModel::closeTagSheet,
                onNewTagNameChanged = reflectionsViewModel::updateNewTagName,
                onCreateTag = reflectionsViewModel::createTagAndAttach,
                onToggleTag = reflectionsViewModel::toggleTag,
                onRequestDeleteTag = reflectionsViewModel::requestDeleteTag,
                onCancelDeleteTag = reflectionsViewModel::cancelDeleteTag,
                onConfirmDeleteTag = reflectionsViewModel::confirmDeleteTag,
            )

            ReflectionActionsSheet(
                reflection = reflectionActionsState.selectedReflection,
                onDismiss = reflectionsViewModel::closeActions,
                onOpenAyah = {
                    reflectionsViewModel.closeActions()
                    val surahNumber = it.surahNumber ?: return@ReflectionActionsSheet
                    val ayahNumber = it.ayahNumber ?: return@ReflectionActionsSheet
                    quranReaderViewModel.openAyah(surahNumber, ayahNumber)
                    navigateToTopLevel(Routes.QURAN)
                },
                onEdit = { reflection ->
                    reflectionsViewModel.closeActions()
                    reflectionsViewModel.openEditor(reflection)
                },
                onCopy = { reflection ->
                    copyReflectionToClipboard(context, reflection)
                    reflectionsViewModel.closeActions()
                },
                onShare = { reflection ->
                    shareReflection(context, reflection)
                    reflectionsViewModel.closeActions()
                },
                onTogglePinned = reflectionsViewModel::togglePinned,
                onDelete = { _ -> reflectionsViewModel.requestDeleteReflection() },
            )

            reflectionActionsState.pendingDeleteReflection?.let { _ ->
                StudyConfirmDialog(
                    title = "Delete reflection?",
                    message = "This will permanently remove this reflection from the app.",
                    confirmLabel = "Delete",
                    onConfirm = reflectionsViewModel::confirmDeleteReflection,
                    onDismiss = reflectionsViewModel::cancelDeleteReflection,
                )
            }

            QuranSettingsSheet(
                visible = showSettingsSheet,
                settings = quranUiState.settings,
                currentTheme = selectedTheme,
                previewArabic = quranUiState.ayahs.firstOrNull()?.arabicText
                    ?: "ٱلۡحَمۡدُ لِلَّهِ رَبِّ ٱلۡعَٰلَمِينَ",
                previewTranslation = quranUiState.ayahs.firstOrNull()?.translation
                    ?: "All praise is due to Allah, Lord of the worlds.",
                audioRepository = quranAudioRepository,
                onClose = { showSettingsSheet = false },
                onThemeSelected = onSelectTheme,
                onArabicFontPercentChanged = quranReaderViewModel::setArabicFontPercent,
                onTranslationFontPercentChanged = quranReaderViewModel::setTranslationFontPercent,
                onShowTranslationChanged = quranReaderViewModel::setShowTranslation,
                onTajweedChanged = quranReaderViewModel::setTajweedEnabled,
                tajweedDownloadState = tajweedDownloadState,
                onConfirmFullTajweedDownload = quranReaderViewModel::confirmFullTajweedDownload,
                onSkipFullTajweedDownload = quranReaderViewModel::enableTajweedWithoutFullDownload,
                onDismissTajweedPrompt = quranReaderViewModel::dismissTajweedDownloadPrompt,
                onExportBackup = backupManager::exportToUri,
                onReadBackup = backupManager::readBackupFromUri,
                onRestoreBackup = backupManager::restoreBackup,
                onBackupRestored = quranReaderViewModel::reloadFromPersistence,
                supabaseSyncViewModel = supabaseSyncViewModel,
                onOpenSignIn = {
                    showSettingsSheet = false
                    onOpenAuthScreen()
                },
            )

            // Bottom nav — sits flush against the bottom of the inset-padded Column
            AppBottomNavBar(
                activeTab = activeTab,
                onSelectTab = ::navigateToTopLevel,
            )
        }
    }
}

private fun buildReflectionShareText(reflection: ReflectionListItemUi): String {
    return buildString {
        append(reflection.referenceLabel)
        append('\n')
        if (!reflection.isStandalone && reflection.ayahNumber != null) {
            append("Ayah ")
            append(reflection.ayahNumber)
            append('\n')
        }
        if (reflection.isStandalone && reflection.title.isNotBlank()) {
            append('\n')
            append(reflection.title)
            append('\n')
        }
        append('\n')
        append(reflection.content)
    }
}

private fun copyReflectionToClipboard(context: Context, reflection: ReflectionListItemUi) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(
        ClipData.newPlainText("Reflection", buildReflectionShareText(reflection))
    )
}

private fun shareReflection(context: Context, reflection: ReflectionListItemUi) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, buildReflectionShareText(reflection))
    }
    context.startActivity(Intent.createChooser(intent, "Share reflection"))
}

// ─── Bottom Nav Bar ───────────────────────────────────────────────────────────
@Composable
fun AppBottomNavBar(
    activeTab: String,
    onSelectTab: (String) -> Unit,
) {
    val C = LocalAppColors.current

    Column(modifier = Modifier.fillMaxWidth()) {
        // Top border line
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(C.border),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(C.bg)
                .padding(bottom = 5.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            navTabs.forEach { tab ->
                val isActive = tab.route == activeTab
                val interactionSource = remember { MutableInteractionSource() }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 9.dp, bottom = 3.dp)
                        .clickable(
                            interactionSource = interactionSource,
                            indication        = null,
                        ) {
                            onSelectTab(tab.route)
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    // Active indicator — 18×2dp, primary colour, 0.9 opacity
                    if (isActive) {
                        Box(
                            modifier = Modifier
                                .width(18.dp)
                                .height(2.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(C.primary.copy(alpha = 0.9f)),
                        )
                    } else {
                        Spacer(Modifier.height(2.dp))
                    }

                    Icon(
                        imageVector        = if (isActive) tab.selectedIcon else tab.unselectedIcon,
                        contentDescription = tab.label,
                        tint               = if (isActive) C.primary else C.textMuted,
                        modifier           = Modifier.size(20.dp),
                    )

                    Text(
                        text  = tab.label,
                        style = AppType.navLabel,
                        color = if (isActive) C.primary else C.textMuted,
                    )
                }
            }
        }
    }
}

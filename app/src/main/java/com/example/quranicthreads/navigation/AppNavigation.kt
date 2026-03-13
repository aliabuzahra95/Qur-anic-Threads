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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.quranicthreads.data.audio.QuranAudioPlayer
import com.example.quranicthreads.data.audio.QuranAudioPlayerRegistry
import com.example.quranicthreads.data.backup.AppBackupManager
import com.example.quranicthreads.data.local.AppDatabase
import com.example.quranicthreads.data.model.ReflectionListItemUi
import com.example.quranicthreads.data.repository.BookmarkRepository
import com.example.quranicthreads.data.repository.AyahThemesRepository
import com.example.quranicthreads.data.repository.MutashabihatRepository
import com.example.quranicthreads.data.repository.QuranAssetRepository
import com.example.quranicthreads.data.repository.QuranAudioRepository
import com.example.quranicthreads.data.repository.ReflectionRepository
import com.example.quranicthreads.data.repository.SimilarAyahRepository
import com.example.quranicthreads.data.repository.WordRootRepository
import com.example.quranicthreads.data.settings.ReadingPositionStore
import com.example.quranicthreads.data.settings.ReaderSettingsStore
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
    const val THREAD_DETAIL = "threads/detail/{threadIndex}"
    const val REFLECTIONS   = "reflections"

    fun threadDetail(index: Int) = "threads/detail/$index"
}

// ─── Bottom nav tab descriptors ───────────────────────────────────────────────
private data class NavTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
)

private val navTabs = listOf(
    NavTab(Routes.HOME,        "HOME",        Icons.Filled.Home),
    NavTab(Routes.QURAN,       "QUR'AN",      Icons.Filled.Book),
    NavTab(Routes.THREADS,     "THREADS",     Icons.Filled.Share),
    NavTab(Routes.REFLECTIONS, "REFLECTIONS", Icons.Filled.Edit),
)

// ─── AppNavigation ────────────────────────────────────────────────────────────
@Composable
fun AppNavigation(
    isDark: Boolean,
    onToggleTheme: () -> Unit,
) {
    val C = LocalAppColors.current
    val context = LocalContext.current.applicationContext
    val coroutineScope = rememberCoroutineScope()
    val quranRepository = remember(context) { QuranAssetRepository(context) }
    val quranAudioRepository = remember(context) { QuranAudioRepository(context) }
    val similarAyahRepository = remember(context) { SimilarAyahRepository(context) }
    val ayahThemesRepository = remember(context) { AyahThemesRepository(context) }
    val wordRootRepository = remember(context) { WordRootRepository(context) }
    val mutashabihatRepository = remember(context) { MutashabihatRepository(context) }
    val quranAudioPlayer = remember { QuranAudioPlayer() }
    LaunchedEffect(quranAudioPlayer) {
        QuranAudioPlayerRegistry.player = quranAudioPlayer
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
    val backupManager = remember(appDatabase, readerSettingsStore, readingPositionStore) {
        AppBackupManager(
            context = context,
            database = appDatabase,
            readerSettingsStore = readerSettingsStore,
            readingPositionStore = readingPositionStore,
        )
    }
    val quranReaderViewModel: QuranReaderViewModel = viewModel(
        factory = QuranReaderViewModel.factory(
            repository = quranRepository,
            audioRepository = quranAudioRepository,
            audioPlayer = quranAudioPlayer,
            settingsStore = readerSettingsStore,
            readingPositionStore = readingPositionStore,
        )
    )
    val reflectionsViewModel: ReflectionsViewModel = viewModel(
        factory = ReflectionsViewModel.factory(reflectionRepository, bookmarkRepository, quranRepository)
    )
    val threadsViewModel: ThreadsViewModel = viewModel(
        factory = ThreadsViewModel.factory(
            reflectionRepository = reflectionRepository,
            bookmarkRepository = bookmarkRepository,
            quranRepository = quranRepository,
            similarAyahRepository = similarAyahRepository,
            ayahThemesRepository = ayahThemesRepository,
            wordRootRepository = wordRootRepository,
            mutashabihatRepository = mutashabihatRepository,
        )
    )
    val quranUiState by quranReaderViewModel.uiState.collectAsState()
    val reflectionActionsState by reflectionsViewModel.actionsState.collectAsState()
    val homeDiscoveryPreview by threadsViewModel.homePreview.collectAsState()
    LaunchedEffect(quranReaderViewModel) {
        QuranAudioPlayerRegistry.onPrevious = quranReaderViewModel::playPreviousAyah
        QuranAudioPlayerRegistry.onNext = quranReaderViewModel::playNextAyah
        QuranAudioPlayerRegistry.onStop = quranReaderViewModel::stopMiniPlayer
    }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var threadDetailIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { navTabs.size },
    )
    val activeTab = if (threadDetailIndex != null) {
        Routes.THREADS
    } else {
        navTabs.getOrNull(pagerState.currentPage)?.route ?: Routes.HOME
    }

    fun navigateToTopLevel(route: String) {
        val pageIndex = navTabs.indexOfFirst { it.route == route }
        if (pageIndex < 0) return
        threadDetailIndex = null
        coroutineScope.launch {
            pagerState.animateScrollToPage(pageIndex)
        }
    }

    BackHandler(enabled = threadDetailIndex != null || pagerState.currentPage != 0) {
        if (threadDetailIndex != null) {
            threadDetailIndex = null
        } else {
            navigateToTopLevel(Routes.HOME)
        }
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
                val currentThreadDetailIndex = threadDetailIndex
                if (currentThreadDetailIndex != null) {
                    ThreadDetailScreen(
                        threadIndex = currentThreadDetailIndex,
                        onBack = { threadDetailIndex = null },
                    )
                } else {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize(),
                        beyondViewportPageCount = 1,
                    ) { page ->
                        when (navTabs[page].route) {
                            Routes.HOME -> HomeScreen(
                                isDark = isDark,
                                onToggleTheme = onToggleTheme,
                                onOpenSettings = { showSettingsSheet = true },
                                onNavigate = ::navigateToTopLevel,
                                readingPositionStore = readingPositionStore,
                                reflectionsViewModel = reflectionsViewModel,
                                onOpenReflection = { reflectionId ->
                                    reflectionsViewModel.focusReflection(reflectionId)
                                    navigateToTopLevel(Routes.REFLECTIONS)
                                },
                                onOpenAyah = { surahNumber, ayahNumber ->
                                    quranReaderViewModel.openAyah(surahNumber, ayahNumber)
                                    navigateToTopLevel(Routes.QURAN)
                                },
                                threadsViewModel = threadsViewModel,
                            )

                            Routes.QURAN -> QuranScreen(
                                viewModel = quranReaderViewModel,
                                reflectionsViewModel = reflectionsViewModel,
                                onOpenSettings = { showSettingsSheet = true },
                            )

                            Routes.THREADS -> ThreadsScreen(
                                viewModel = threadsViewModel,
                                onOpenAyah = { surahNumber, ayahNumber ->
                                    quranReaderViewModel.openAyah(surahNumber, ayahNumber)
                                    navigateToTopLevel(Routes.QURAN)
                                },
                            )

                            Routes.REFLECTIONS -> ReflectionsScreen(
                                viewModel = reflectionsViewModel,
                                onOpenAyah = { surahNumber, ayahNumber ->
                                    quranReaderViewModel.openAyah(surahNumber, ayahNumber)
                                    navigateToTopLevel(Routes.QURAN)
                                },
                            )
                        }
                    }
                }
            }

            val reflectionEditorState by reflectionsViewModel.editorState.collectAsState()
            val availableTags by reflectionsViewModel.allTags.collectAsState()
            ReflectionEditorSheet(
                state = reflectionEditorState,
                availableTags = availableTags,
                onDismiss = reflectionsViewModel::closeEditor,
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
                    quranReaderViewModel.openAyah(it.surahNumber, it.ayahNumber)
                    navigateToTopLevel(Routes.QURAN)
                },
                onEdit = { reflection ->
                    reflectionsViewModel.closeActions()
                    val surah = com.example.quranicthreads.data.model.quranCatalog
                        .firstOrNull { it.num == reflection.surahNumber }
                        ?: com.example.quranicthreads.data.model.quranCatalog.first()
                    reflectionsViewModel.openEditor(surah, reflection.ayahNumber)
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
                previewArabic = quranUiState.ayahs.firstOrNull()?.arabicText
                    ?: "ٱلۡحَمۡدُ لِلَّهِ رَبِّ ٱلۡعَٰلَمِينَ",
                previewTranslation = quranUiState.ayahs.firstOrNull()?.translation
                    ?: "All praise is due to Allah, Lord of the worlds.",
                audioRepository = quranAudioRepository,
                onClose = { showSettingsSheet = false },
                onFontSizeSelected = quranReaderViewModel::setArabicFontSize,
                onShowTranslationChanged = quranReaderViewModel::setShowTranslation,
                onTajweedChanged = quranReaderViewModel::setTajweedEnabled,
                onExportBackup = backupManager::exportToUri,
                onReadBackup = backupManager::readBackupFromUri,
                onRestoreBackup = backupManager::restoreBackup,
                onBackupRestored = quranReaderViewModel::reloadFromPersistence,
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
        append("Ayah ")
        append(reflection.ayahNumber)
        append('\n')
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
                        imageVector        = tab.icon,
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

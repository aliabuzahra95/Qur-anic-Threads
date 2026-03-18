package com.example.quranicthreads.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.zIndex
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.testTag
import com.example.quranicthreads.data.model.StudyCollectionUi
import com.example.quranicthreads.data.model.StudyInlineStyle
import com.example.quranicthreads.data.model.StudyLinkedAyahBlock
import com.example.quranicthreads.data.model.StudyNoteUi
import com.example.quranicthreads.data.model.StudySectionUi
import com.example.quranicthreads.data.model.StudyStyleMark
import com.example.quranicthreads.data.repository.QuranAssetRepository
import com.example.quranicthreads.data.repository.StudyRepository
import com.example.quranicthreads.ui.components.AppButton
import com.example.quranicthreads.ui.components.AppIconButton
import com.example.quranicthreads.ui.components.StudyConfirmDialog
import com.example.quranicthreads.ui.components.StudySearchSheet
import com.example.quranicthreads.ui.theme.AppType
import com.example.quranicthreads.ui.theme.LocalAppColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.UUID
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun StudyScreen(
    repository: StudyRepository,
    quranRepository: QuranAssetRepository,
    onEditorOpenChanged: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val coroutineScope = rememberCoroutineScope()
    val workspace by repository.workspace.collectAsState()
    val editorRequest by repository.editorRequest.collectAsState()
    val collections = workspace.collections
    var selectedCollectionId by rememberSaveable { mutableStateOf<Long?>(null) }
    var selectedSectionId by rememberSaveable { mutableStateOf<Long?>(null) }
    var editorCollectionId by rememberSaveable { mutableStateOf<Long?>(null) }
    var editorNoteId by rememberSaveable { mutableStateOf<Long?>(null) }
    var editorSectionId by rememberSaveable { mutableStateOf<Long?>(null) }
    var editorParentLabel by rememberSaveable { mutableStateOf("") }
    var editorTitle by rememberSaveable { mutableStateOf("") }
    var isEditorOpen by rememberSaveable { mutableStateOf(false) }
    var isClosingEditor by remember { mutableStateOf(false) }
    var editorBodyValue by remember { mutableStateOf(TextFieldValue("")) }
    var editorStyleMarks by remember { mutableStateOf<List<StudyStyleMark>>(emptyList()) }
    var pendingInlineStyles by remember { mutableStateOf<Set<StudyInlineStyle>>(emptySet()) }
    var noteLinkedAyahBlocks by remember { mutableStateOf<List<StudyLinkedAyahBlock>>(emptyList()) }
    var nameSheetState by remember { mutableStateOf<StudyNameSheetState?>(null) }
    var sheetNameValue by rememberSaveable { mutableStateOf("") }
    var noteSortOption by rememberSaveable { mutableStateOf(StudyNoteSortOption.LastEdited) }
    var collectionActionsTarget by remember { mutableStateOf<StudyCollectionUi?>(null) }
    var sectionActionsTarget by remember { mutableStateOf<StudySectionUi?>(null) }
    var noteActionsTarget by remember { mutableStateOf<StudyMoveNoteTarget?>(null) }
    var createMenuTarget by remember { mutableStateOf<StudyCreateMenuTarget?>(null) }
    var createNoteTarget by remember { mutableStateOf<StudyCreateNoteTarget?>(null) }
    var createNoteCollectionId by rememberSaveable { mutableStateOf<Long?>(null) }
    var createNoteSectionId by rememberSaveable { mutableStateOf<Long?>(null) }
    var moveSheetTarget by remember { mutableStateOf<StudyMoveNoteTarget?>(null) }
    var moveDestinationCollectionId by rememberSaveable { mutableStateOf<Long?>(null) }
    var moveDestinationSectionId by rememberSaveable { mutableStateOf<Long?>(null) }
    var deleteTarget by remember { mutableStateOf<StudyDeleteTarget?>(null) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<StudySearchResult>>(emptyList()) }
    var collectionSortOption by rememberSaveable { mutableStateOf(StudyFolderSortOption.Updated) }
    var collectionLayout by rememberSaveable { mutableStateOf(StudyListLayout.List) }
    var sectionSortOption by rememberSaveable { mutableStateOf(StudyFolderSortOption.Updated) }
    var sectionLayout by rememberSaveable { mutableStateOf(StudyListLayout.List) }
    var showCollectionSortMenu by remember { mutableStateOf(false) }
    var showSectionSortMenu by remember { mutableStateOf(false) }
    var showNoteSortMenu by remember { mutableStateOf(false) }

    val selectedCollection = remember(selectedCollectionId, collections) {
        collections.firstOrNull { collection -> collection.id == selectedCollectionId }
    }
    val selectedSection = remember(selectedSectionId, selectedCollection) {
        selectedCollection?.sections?.firstOrNull { section -> section.id == selectedSectionId }
    }
    val moveDestinationCollection = remember(moveDestinationCollectionId, collections) {
        collections.firstOrNull { it.id == moveDestinationCollectionId }
    }
    val createNoteCollection = remember(createNoteCollectionId, collections) {
        collections.firstOrNull { it.id == createNoteCollectionId }
    }
    LaunchedEffect(isEditorOpen) {
        onEditorOpenChanged(isEditorOpen)
    }

    LaunchedEffect(searchQuery, collections) {
        val query = searchQuery.trim()
        searchResults = if (query.isBlank()) {
            emptyList()
        } else {
            withContext(Dispatchers.Default) {
                buildStudySearchResults(collections, query)
            }
        }
    }

    LaunchedEffect(moveSheetTarget, collections) {
        val target = moveSheetTarget ?: return@LaunchedEffect
        val collectionStillExists = collections.any { it.id == target.sourceCollectionId }
        if (!collectionStillExists) {
            moveSheetTarget = null
            return@LaunchedEffect
        }
        if (moveDestinationCollectionId == null) {
            moveDestinationCollectionId = target.sourceCollectionId
        }
        if (moveDestinationSectionId == null) {
            moveDestinationSectionId = target.sourceSectionId
        }
    }

    LaunchedEffect(createNoteTarget, collections) {
        val target = createNoteTarget ?: return@LaunchedEffect
        when (target) {
            is StudyCreateNoteTarget.FromRoot -> {
                if (createNoteCollectionId == null) {
                    createNoteCollectionId = collections.firstOrNull()?.id
                }
                createNoteSectionId = null
            }
            is StudyCreateNoteTarget.FromCollection -> {
                createNoteCollectionId = target.collection.id
                createNoteSectionId = null
            }
        }
    }

    LaunchedEffect(isEditorOpen, editorNoteId, editorCollectionId, editorSectionId, editorTitle, editorBodyValue.text, editorStyleMarks, noteLinkedAyahBlocks) {
        if (!isEditorOpen || isClosingEditor) return@LaunchedEffect
        val targetCollectionId = editorCollectionId ?: return@LaunchedEffect
        delay(550)
        val savedId = repository.saveNote(
            noteId = editorNoteId,
            collectionId = targetCollectionId,
            sectionId = editorSectionId,
            title = editorTitle,
            body = editorBodyValue.text,
            linkedAyahBlocks = noteLinkedAyahBlocks,
            styleMarks = editorStyleMarks,
        )
        if (savedId != null && editorNoteId != savedId) {
            editorNoteId = savedId
        }
    }

    fun openNoteEditor(
        collection: StudyCollectionUi,
        section: StudySectionUi?,
        note: StudyNoteUi?,
    ) {
        editorCollectionId = collection.id
        editorSectionId = section?.id
        editorNoteId = note?.id
        editorParentLabel = section?.let { "${collection.title} • ${it.title}" } ?: collection.title
        editorTitle = note?.title.orEmpty()
        editorBodyValue = TextFieldValue(stripLinkedAyahTokens(note?.body.orEmpty()))
        editorStyleMarks = note?.styleMarks.orEmpty()
        pendingInlineStyles = emptySet()
        noteLinkedAyahBlocks = note?.linkedAyahBlocks.orEmpty()
        isClosingEditor = false
        isEditorOpen = true
    }

    LaunchedEffect(editorRequest, collections) {
        val request = editorRequest ?: return@LaunchedEffect
        val collection = collections.firstOrNull { it.id == request.collectionId }
        val section = request.sectionId?.let { sectionId ->
            collection?.sections?.firstOrNull { it.id == sectionId }
        }
        val note = when {
            collection == null -> null
            request.sectionId == null -> collection.notes.firstOrNull { it.id == request.noteId }
            else -> section?.notes?.firstOrNull { it.id == request.noteId }
        }

        if (collection != null && note != null) {
            selectedCollectionId = collection.id
            selectedSectionId = section?.id
            openNoteEditor(collection, section, note)
        }
        repository.consumeEditorRequest()
    }

    fun closeEditor() {
        if (isClosingEditor) return
        val targetCollectionId = editorCollectionId
        val noteIdSnapshot = editorNoteId
        val sectionIdSnapshot = editorSectionId
        val titleSnapshot = editorTitle
        val bodySnapshot = editorBodyValue.text
        val linkedAyahSnapshot = noteLinkedAyahBlocks.toList()
        val styleMarksSnapshot = editorStyleMarks.toList()
        isClosingEditor = true
        isEditorOpen = false
        coroutineScope.launch {
            if (targetCollectionId != null) {
                editorNoteId = repository.saveNote(
                    noteId = noteIdSnapshot,
                    collectionId = targetCollectionId,
                    sectionId = sectionIdSnapshot,
                    title = titleSnapshot,
                    body = bodySnapshot,
                    linkedAyahBlocks = linkedAyahSnapshot,
                    styleMarks = styleMarksSnapshot,
                )
            }
            isClosingEditor = false
        }
    }

    BackHandler(enabled = !isClosingEditor && (isEditorOpen || selectedCollection != null || selectedSection != null)) {
        when {
            isEditorOpen -> closeEditor()
            selectedSection != null -> selectedSectionId = null
            else -> selectedCollectionId = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LocalAppColors.current.bg),
    ) {
        val currentScreen = remember(isEditorOpen, selectedCollectionId, selectedSectionId) {
            when {
                isEditorOpen -> StudyScreenState.Editor
                selectedCollectionId == null -> StudyScreenState.Collections
                selectedSectionId == null -> StudyScreenState.Sections
                else -> StudyScreenState.Notes
            }
        }

        if (currentScreen == StudyScreenState.Editor) {
            StudyNoteEditorScreen(
                parentLabel = editorParentLabel,
                title = editorTitle,
                bodyValue = editorBodyValue,
                styleMarks = editorStyleMarks,
                pendingStyles = pendingInlineStyles,
                onTitleChange = { editorTitle = it },
                onBodyChange = { updatedValue ->
                    val previousValue = editorBodyValue
                    val continuedValue = continueListOnNewline(editorBodyValue, updatedValue)
                    val textChanged = previousValue.text != continuedValue.text
                    val selectionChanged = previousValue.selection != continuedValue.selection
                    editorStyleMarks = handleRichTextChange(
                        oldValue = previousValue,
                        newValue = continuedValue,
                        marks = editorStyleMarks,
                        pendingStyles = pendingInlineStyles,
                    )
                    editorBodyValue = continuedValue
                    if (selectionChanged && (!textChanged || !continuedValue.selection.collapsed)) {
                        pendingInlineStyles = emptySet()
                    }
                },
                onApplyInlineStyle = { style ->
                    val update = applyStyleFromToolbar(
                        value = editorBodyValue,
                        marks = editorStyleMarks,
                        pendingStyles = pendingInlineStyles,
                        style = style,
                    )
                    editorStyleMarks = update.marks
                    pendingInlineStyles = update.pendingStyles
                },
                onClearColor = {
                    val update = clearColorFromToolbar(
                        value = editorBodyValue,
                        marks = editorStyleMarks,
                        pendingStyles = pendingInlineStyles,
                    )
                    editorStyleMarks = update.marks
                    pendingInlineStyles = update.pendingStyles
                },
                onApplyBulletList = {
                    editorBodyValue = applyBulletList(editorBodyValue)
                    pendingInlineStyles = emptySet()
                },
                onApplyNumberedList = {
                    editorBodyValue = applyNumberedList(editorBodyValue)
                    pendingInlineStyles = emptySet()
                },
                onBack = ::closeEditor,
            )
        } else {
            AnimatedContent(
                targetState = currentScreen,
                transitionSpec = {
                    val forward = targetState.ordinal > initialState.ordinal
                    val slideDirection = if (forward) {
                        AnimatedContentTransitionScope.SlideDirection.Left
                    } else {
                        AnimatedContentTransitionScope.SlideDirection.Right
                    }
                    slideIntoContainer(
                        towards = slideDirection,
                        animationSpec = spring(stiffness = 520f, dampingRatio = 0.92f),
                    ) + fadeIn() togetherWith
                        slideOutOfContainer(
                            towards = slideDirection,
                            animationSpec = spring(stiffness = 520f, dampingRatio = 0.92f),
                        ) + fadeOut() using SizeTransform(clip = false)
                },
                label = "study_screen_transition",
            ) { screen ->
                when (screen) {
                    StudyScreenState.Editor -> Unit
                    StudyScreenState.Collections -> StudyCollectionsScreen(
                    collections = collections,
                    layout = collectionLayout,
                    sortOption = collectionSortOption,
                    showSortMenu = showCollectionSortMenu,
                    onCreateMenu = { createMenuTarget = StudyCreateMenuTarget.Root },
                    onSearch = { showSearch = true },
                    onToggleSortMenu = { showCollectionSortMenu = !showCollectionSortMenu },
                    onSelectLayout = { collectionLayout = it },
                    onSelectSort = {
                        collectionSortOption = it
                        showCollectionSortMenu = false
                    },
                    onDismissSortMenu = { showCollectionSortMenu = false },
                    onOpenCollection = { collection ->
                        selectedCollectionId = collection.id
                        selectedSectionId = null
                    },
                    onOpenCollectionActions = { collection ->
                        collectionActionsTarget = collection
                    },
                )

                    StudyScreenState.Sections -> {
                    val collection = selectedCollection ?: return@AnimatedContent
                    StudySectionsScreen(
                        collection = collection,
                        layout = sectionLayout,
                        sortOption = sectionSortOption,
                        showSortMenu = showSectionSortMenu,
                        onBack = { selectedCollectionId = null },
                        onCreateMenu = { createMenuTarget = StudyCreateMenuTarget.Collection(collection) },
                        onSearch = { showSearch = true },
                        onToggleSortMenu = { showSectionSortMenu = !showSectionSortMenu },
                        onSelectLayout = { sectionLayout = it },
                        onSelectSort = {
                            sectionSortOption = it
                            showSectionSortMenu = false
                        },
                        onDismissSortMenu = { showSectionSortMenu = false },
                        onOpenSection = { section -> selectedSectionId = section.id },
                        onOpenCollectionNote = { note -> openNoteEditor(collection, null, note) },
                        onOpenSectionActions = { section -> sectionActionsTarget = section },
                        onOpenCollectionActions = { openedCollection -> collectionActionsTarget = openedCollection },
                        onOpenCollectionNoteActions = { note ->
                            noteActionsTarget = StudyMoveNoteTarget(
                                note = note,
                                sourceCollectionId = collection.id,
                                sourceSectionId = null,
                            )
                        },
                        onCreateNote = { openNoteEditor(collection, null, null) },
                    )
                }

                    StudyScreenState.Notes -> {
                    val collection = selectedCollection ?: return@AnimatedContent
                    val section = selectedSection ?: return@AnimatedContent
                    StudyNotesScreen(
                        collectionTitle = collection.title,
                        section = section,
                        sortOption = noteSortOption,
                        showSortMenu = showNoteSortMenu,
                        onBack = { selectedSectionId = null },
                        onToggleSortMenu = { showNoteSortMenu = !showNoteSortMenu },
                        onSelectSort = {
                            noteSortOption = it
                            showNoteSortMenu = false
                        },
                        onDismissSortMenu = { showNoteSortMenu = false },
                        onSearch = { showSearch = true },
                        onOpenSectionActions = { sectionActionsTarget = section },
                        onOpenNote = { note -> openNoteEditor(collection, section, note) },
                        onCreateNote = {
                            openNoteEditor(collection, section, null)
                        },
                        onOpenNoteActions = { note ->
                            noteActionsTarget = StudyMoveNoteTarget(
                                note = note,
                                sourceCollectionId = collection.id,
                                sourceSectionId = section.id,
                            )
                        },
                    )
                    }
                }
            }
        }

        val currentNameSheet = nameSheetState
        if (currentNameSheet != null) {
            StudyCreateNameSheet(
                title = currentNameSheet.sheetTitle,
                hint = currentNameSheet.sheetHint,
                value = sheetNameValue,
                confirmLabel = currentNameSheet.confirmLabel,
                onValueChange = { sheetNameValue = it },
                onDismiss = { nameSheetState = null },
                onConfirm = {
                    val trimmedName = sheetNameValue.trim()
                    if (trimmedName.isBlank()) return@StudyCreateNameSheet
                    coroutineScope.launch {
                        when (currentNameSheet) {
                            is StudyNameSheetState.CreateCollection -> repository.createCollection(trimmedName)
                            is StudyNameSheetState.CreateSection -> repository.createSection(currentNameSheet.collectionId, trimmedName)
                            is StudyNameSheetState.RenameCollection -> repository.renameCollection(currentNameSheet.collectionId, trimmedName)
                            is StudyNameSheetState.RenameSection -> repository.renameSection(currentNameSheet.sectionId, trimmedName)
                            is StudyNameSheetState.RenameNote -> repository.renameNote(currentNameSheet.noteId, trimmedName)
                        }
                        if (currentNameSheet is StudyNameSheetState.RenameNote && isEditorOpen && editorNoteId == currentNameSheet.noteId) {
                            editorTitle = trimmedName
                        }
                        sheetNameValue = ""
                        nameSheetState = null
                    }
                },
            )
        }

        collectionActionsTarget?.let { target ->
            StudyCollectionActionsSheet(
                title = target.title,
                onDismiss = { collectionActionsTarget = null },
                onRename = {
                    sheetNameValue = target.title
                    nameSheetState = StudyNameSheetState.RenameCollection(target.id)
                    collectionActionsTarget = null
                },
                onDelete = {
                    deleteTarget = StudyDeleteTarget.Collection(target.id, target.title)
                    collectionActionsTarget = null
                },
            )
        }

        sectionActionsTarget?.let { target ->
            StudySectionActionsSheet(
                title = target.title,
                onDismiss = { sectionActionsTarget = null },
                onRename = {
                    sheetNameValue = target.title
                    nameSheetState = StudyNameSheetState.RenameSection(target.id)
                    sectionActionsTarget = null
                },
                onDelete = {
                    deleteTarget = StudyDeleteTarget.Section(target.id, target.title)
                    sectionActionsTarget = null
                },
            )
        }

        createMenuTarget?.let { target ->
            StudyCreateMenuSheet(
                onDismiss = { createMenuTarget = null },
                onCreateContainer = {
                    when (target) {
                        StudyCreateMenuTarget.Root -> {
                            nameSheetState = StudyNameSheetState.CreateCollection
                            sheetNameValue = ""
                        }
                        is StudyCreateMenuTarget.Collection -> {
                            nameSheetState = StudyNameSheetState.CreateSection(target.collection.id)
                            sheetNameValue = ""
                        }
                    }
                    createMenuTarget = null
                },
                onCreateNote = {
                    createNoteTarget = when (target) {
                        StudyCreateMenuTarget.Root -> StudyCreateNoteTarget.FromRoot
                        is StudyCreateMenuTarget.Collection -> StudyCreateNoteTarget.FromCollection(target.collection)
                    }
                    createNoteCollectionId = when (target) {
                        StudyCreateMenuTarget.Root -> collections.firstOrNull()?.id
                        is StudyCreateMenuTarget.Collection -> target.collection.id
                    }
                    createNoteSectionId = null
                    createMenuTarget = null
                },
                createContainerLabel = when (target) {
                    StudyCreateMenuTarget.Root -> "Create Collection"
                    is StudyCreateMenuTarget.Collection -> "Create Section"
                },
            )
        }

        createNoteTarget?.let { target ->
            StudyCreateNoteSheet(
                collections = collections,
                lockedCollectionId = when (target) {
                    StudyCreateNoteTarget.FromRoot -> null
                    is StudyCreateNoteTarget.FromCollection -> target.collection.id
                },
                selectedCollectionId = createNoteCollectionId,
                onSelectCollection = { collectionId ->
                    createNoteCollectionId = collectionId
                },
                onDismiss = {
                    createNoteTarget = null
                    createNoteCollectionId = null
                    createNoteSectionId = null
                },
                onConfirm = {
                    val collection = collections.firstOrNull { it.id == createNoteCollectionId } ?: return@StudyCreateNoteSheet
                    createNoteTarget = null
                    createNoteCollectionId = null
                    createNoteSectionId = null
                    selectedCollectionId = collection.id
                    selectedSectionId = null
                    openNoteEditor(collection, null, null)
                },
            )
        }

        noteActionsTarget?.let { target ->
            StudyNoteActionsSheet(
                note = target.note,
                onDismiss = { noteActionsTarget = null },
                onTogglePin = {
                    coroutineScope.launch { repository.togglePin(target.note.id) }
                    noteActionsTarget = null
                },
                onShare = {
                    shareStudyNote(context, target.note)
                    noteActionsTarget = null
                },
                onCopy = {
                    copyStudyNote(context, target.note)
                    noteActionsTarget = null
                },
                onMoveNote = {
                    moveSheetTarget = target
                    moveDestinationCollectionId = target.sourceCollectionId
                    moveDestinationSectionId = target.sourceSectionId
                    noteActionsTarget = null
                },
                onRename = {
                    sheetNameValue = target.note.title
                    nameSheetState = StudyNameSheetState.RenameNote(target.note.id)
                    noteActionsTarget = null
                },
                onDelete = {
                    deleteTarget = StudyDeleteTarget.Note(target.note.id, target.note.title)
                    noteActionsTarget = null
                },
            )
        }

        moveSheetTarget?.let { target ->
            StudyMoveNoteSheet(
                noteTitle = target.note.title,
                currentCollectionTitle = collections.firstOrNull { it.id == target.sourceCollectionId }?.title.orEmpty(),
                currentSectionTitle = collections
                    .firstOrNull { it.id == target.sourceCollectionId }
                    ?.sections
                    ?.firstOrNull { it.id == target.sourceSectionId }
                    ?.title
                    .orEmpty(),
                collections = collections,
                selectedCollectionId = moveDestinationCollectionId,
                selectedSectionId = moveDestinationSectionId,
                onSelectCollection = { collectionId ->
                    moveDestinationCollectionId = collectionId
                },
                onSelectSection = { sectionId ->
                    moveDestinationSectionId = sectionId
                },
                onDismiss = {
                    moveSheetTarget = null
                    moveDestinationCollectionId = null
                    moveDestinationSectionId = null
                },
                onConfirm = {
                    val destinationCollectionId = moveDestinationCollectionId ?: return@StudyMoveNoteSheet
                    coroutineScope.launch {
                        repository.moveNote(target.note.id, destinationCollectionId, moveDestinationSectionId)
                        if (isEditorOpen && editorNoteId == target.note.id) {
                            editorCollectionId = destinationCollectionId
                            editorSectionId = moveDestinationSectionId
                        }
                        moveSheetTarget = null
                        moveDestinationCollectionId = null
                        moveDestinationSectionId = null
                    }
                },
            )
        }

        if (showSearch) {
            StudySearchSheet(
                visible = true,
                title = "Search Study",
                query = searchQuery,
                placeholder = "Search collections, sections, and notes...",
                onQueryChange = { searchQuery = it },
                onDismiss = {
                    showSearch = false
                    searchQuery = ""
                },
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 15.dp),
                ) {
                    if (searchQuery.isBlank()) {
                        item {
                            StudySearchHintCard(
                                text = "Search collection titles, section titles, note titles, or note content.",
                            )
                        }
                    } else if (searchResults.isEmpty()) {
                        item {
                            StudySearchHintCard(
                                text = "No Study matches found for \"$searchQuery\".",
                            )
                        }
                    } else {
                        items(searchResults, key = { result -> result.key }) { result ->
                            StudyListRow(
                                icon = result.icon,
                                title = result.title,
                                subtitle = result.subtitle,
                                onClick = {
                                    showSearch = false
                                    searchQuery = ""
                                    when (result) {
                                        is StudySearchResult.CollectionResult -> {
                                            selectedCollectionId = result.collectionId
                                            selectedSectionId = null
                                        }
                                        is StudySearchResult.SectionResult -> {
                                            selectedCollectionId = result.collectionId
                                            selectedSectionId = result.sectionId
                                        }
                                        is StudySearchResult.NoteResult -> {
                                            val collection = collections.firstOrNull { it.id == result.collectionId }
                                            val section = result.sectionId?.let { sectionId ->
                                                collection?.sections?.firstOrNull { it.id == sectionId }
                                            }
                                            val note = when {
                                                collection == null -> null
                                                result.sectionId == null -> collection.notes.firstOrNull { it.id == result.noteId }
                                                else -> section?.notes?.firstOrNull { it.id == result.noteId }
                                            }
                                            if (collection != null && note != null) {
                                                selectedCollectionId = result.collectionId
                                                selectedSectionId = result.sectionId
                                                openNoteEditor(collection, section, note)
                                            }
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }

        deleteTarget?.let { target ->
            StudyConfirmDialog(
                title = target.dialogTitle,
                message = target.message,
                confirmLabel = "Delete",
                onConfirm = {
                    coroutineScope.launch {
                        when (target) {
                            is StudyDeleteTarget.Collection -> {
                                repository.deleteCollection(target.collectionId)
                                if (selectedCollectionId == target.collectionId) {
                                    selectedCollectionId = null
                                    selectedSectionId = null
                                }
                            }
                            is StudyDeleteTarget.Section -> {
                                repository.deleteSection(target.sectionId)
                                if (selectedSectionId == target.sectionId) {
                                    selectedSectionId = null
                                }
                            }
                            is StudyDeleteTarget.Note -> {
                                repository.deleteNote(target.noteId)
                                if (editorNoteId == target.noteId) {
                                    isEditorOpen = false
                                }
                            }
                        }
                        deleteTarget = null
                    }
                },
                onDismiss = { deleteTarget = null },
            )
        }
    }
}

@Composable
private fun StudyCollectionsScreen(
    collections: List<StudyCollectionUi>,
    layout: StudyListLayout,
    sortOption: StudyFolderSortOption,
    showSortMenu: Boolean,
    onCreateMenu: () -> Unit,
    onSearch: () -> Unit,
    onToggleSortMenu: () -> Unit,
    onSelectLayout: (StudyListLayout) -> Unit,
    onSelectSort: (StudyFolderSortOption) -> Unit,
    onDismissSortMenu: () -> Unit,
    onOpenCollection: (StudyCollectionUi) -> Unit,
    onOpenCollectionActions: (StudyCollectionUi) -> Unit,
) {
    val sortedCollections = remember(collections, sortOption) {
        when (sortOption) {
            StudyFolderSortOption.Updated -> collections.sortedByDescending { it.updatedAt }
            StudyFolderSortOption.Oldest -> collections.sortedBy { it.createdAt }
            StudyFolderSortOption.Title -> collections.sortedBy { it.title.lowercase() }
        }
    }
    StudyListScaffold(
        title = "Study",
        fabLabel = "Create",
        onFabClick = onCreateMenu,
        actions = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppIconButton(modifier = Modifier.size(30.dp), onClick = onSearch) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "Search study",
                        tint = LocalAppColors.current.textSecondary,
                        modifier = Modifier.size(15.dp),
                    )
                }
                Box {
                    AppIconButton(modifier = Modifier.size(30.dp), onClick = onToggleSortMenu) {
                        Icon(
                            imageVector = Icons.Filled.FilterList,
                            contentDescription = "Sort study collections",
                            tint = LocalAppColors.current.textSecondary,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    StudyFilterDropdownMenu(
                        expanded = showSortMenu,
                        selectedLayout = layout,
                        onSelectLayout = onSelectLayout,
                        selectedOption = sortOption,
                        onSelectOption = onSelectSort,
                        onDismiss = onDismissSortMenu,
                    )
                }
            }
        },
    ) { contentPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
        ) {
            if (collections.isEmpty()) {
                item {
                    StudySearchHintCard(
                        text = "Create your first collection to begin building your Study workspace.",
                    )
                }
            }
            when (layout) {
                StudyListLayout.List -> {
                    items(sortedCollections, key = { collection -> collection.id }) { collection ->
                        StudyListRow(
                            icon = Icons.Filled.Folder,
                            title = collection.title,
                            subtitle = "${collection.noteCount} notes • ${collection.sections.size} sections",
                            onClick = { onOpenCollection(collection) },
                            trailing = {
                                AppIconButton(
                                    modifier = Modifier.size(32.dp),
                                    onClick = { onOpenCollectionActions(collection) },
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.MoreHoriz,
                                        contentDescription = "Collection actions",
                                        tint = LocalAppColors.current.textSecondary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            },
                        )
                    }
                }

                StudyListLayout.Icon -> {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            sortedCollections.forEach { collection ->
                                StudyCompactCollectionCard(
                                    collection = collection,
                                    modifier = Modifier.widthIn(min = 168.dp),
                                    onClick = { onOpenCollection(collection) },
                                    onOpenActions = { onOpenCollectionActions(collection) },
                                )
                            }
                        }
                    }
                }

                StudyListLayout.Grid -> {
                    items(sortedCollections.chunked(2), key = { row -> row.joinToString("-") { it.id.toString() } }) { row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            row.forEach { collection ->
                                StudyCompactCollectionCard(
                                    collection = collection,
                                    modifier = Modifier.weight(1f),
                                    onClick = { onOpenCollection(collection) },
                                    onOpenActions = { onOpenCollectionActions(collection) },
                                )
                            }
                            if (row.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudySectionsScreen(
    collection: StudyCollectionUi,
    layout: StudyListLayout,
    sortOption: StudyFolderSortOption,
    showSortMenu: Boolean,
    onBack: () -> Unit,
    onCreateMenu: () -> Unit,
    onSearch: () -> Unit,
    onToggleSortMenu: () -> Unit,
    onSelectLayout: (StudyListLayout) -> Unit,
    onSelectSort: (StudyFolderSortOption) -> Unit,
    onDismissSortMenu: () -> Unit,
    onOpenSection: (StudySectionUi) -> Unit,
    onOpenCollectionNote: (StudyNoteUi) -> Unit,
    onOpenSectionActions: (StudySectionUi) -> Unit,
    onOpenCollectionActions: (StudyCollectionUi) -> Unit,
    onOpenCollectionNoteActions: (StudyNoteUi) -> Unit,
    onCreateNote: () -> Unit,
) {
    val sortedCollectionNotes = remember(collection.notes, sortOption) {
        when (sortOption) {
            StudyFolderSortOption.Updated -> collection.notes.sortedWith(compareByDescending<StudyNoteUi> { it.isPinned }.thenByDescending { it.updatedAt })
            StudyFolderSortOption.Oldest -> collection.notes.sortedWith(compareByDescending<StudyNoteUi> { it.isPinned }.thenBy { it.createdAt })
            StudyFolderSortOption.Title -> collection.notes.sortedWith(compareByDescending<StudyNoteUi> { it.isPinned }.thenBy { it.title.lowercase() })
        }
    }
    val sortedSections = remember(collection.sections, sortOption) {
        when (sortOption) {
            StudyFolderSortOption.Updated -> collection.sections.sortedByDescending { it.updatedAt }
            StudyFolderSortOption.Oldest -> collection.sections.sortedBy { it.createdAt }
            StudyFolderSortOption.Title -> collection.sections.sortedBy { it.title.lowercase() }
        }
    }
    StudyListScaffold(
        title = collection.title,
        fabLabel = "Create",
        onBack = onBack,
        onFabClick = onCreateMenu,
        actions = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppIconButton(modifier = Modifier.size(30.dp), onClick = onSearch) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "Search study",
                        tint = LocalAppColors.current.textSecondary,
                        modifier = Modifier.size(15.dp),
                    )
                }
                Box {
                    AppIconButton(modifier = Modifier.size(30.dp), onClick = onToggleSortMenu) {
                        Icon(
                            imageVector = Icons.Filled.FilterList,
                            contentDescription = "Sort collection items",
                            tint = LocalAppColors.current.textSecondary,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    StudyFilterDropdownMenu(
                        expanded = showSortMenu,
                        selectedLayout = layout,
                        onSelectLayout = onSelectLayout,
                        selectedOption = sortOption,
                        onSelectOption = onSelectSort,
                        onDismiss = onDismissSortMenu,
                    )
                }
                AppIconButton(modifier = Modifier.size(30.dp), onClick = { onOpenCollectionActions(collection) }) {
                    Icon(
                        imageVector = Icons.Filled.MoreHoriz,
                        contentDescription = "Collection actions",
                        tint = LocalAppColors.current.textSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        },
    ) { contentPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
        ) {
            if (sortedCollectionNotes.isEmpty() && sortedSections.isEmpty()) {
                item {
                    StudySearchHintCard(
                        text = "Create a note directly in this collection, or add sections to organise things further.",
                    )
                }
            }

            when (layout) {
                StudyListLayout.List -> {
                    if (sortedCollectionNotes.isNotEmpty()) {
                        item {
                            StudyListLabel(title = "Notes")
                        }
                        items(sortedCollectionNotes, key = { note -> note.id }) { note ->
                            StudyListRow(
                                icon = Icons.Filled.Description,
                                title = note.title.ifBlank { "Untitled note" },
                                subtitle = buildString {
                                    if (note.isPinned) append("Pinned • ")
                                    append("Linked ayahs: ${note.linkedAyahCount}\nLast edited ${note.updatedAt.toStudyDateLabel()}")
                                },
                                onClick = { onOpenCollectionNote(note) },
                                onLongPress = { onOpenCollectionNoteActions(note) },
                                trailing = {
                                    AppIconButton(
                                        modifier = Modifier.size(32.dp),
                                        onClick = { onOpenCollectionNoteActions(note) },
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.MoreHoriz,
                                            contentDescription = "Note actions",
                                            tint = LocalAppColors.current.textSecondary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                },
                            )
                        }
                    }

                    if (sortedSections.isNotEmpty()) {
                        item {
                            StudyListLabel(title = "Sections")
                        }
                    }
                    items(sortedSections, key = { section -> section.id }) { section ->
                        StudyListRow(
                            icon = Icons.Filled.FolderOpen,
                            title = section.title,
                            subtitle = "${section.notes.size} notes",
                            onClick = { onOpenSection(section) },
                            trailing = {
                                AppIconButton(
                                    modifier = Modifier.size(32.dp),
                                    onClick = { onOpenSectionActions(section) },
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.MoreHoriz,
                                        contentDescription = "Section actions",
                                        tint = LocalAppColors.current.textSecondary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            },
                        )
                    }
                }

                StudyListLayout.Icon -> {
                    if (sortedCollectionNotes.isNotEmpty()) {
                        item {
                            StudyListLabel(title = "Notes")
                        }
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(bottom = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                sortedCollectionNotes.forEach { note ->
                                    StudyCompactNoteCard(
                                        note = note,
                                        modifier = Modifier.widthIn(min = 176.dp),
                                        onClick = { onOpenCollectionNote(note) },
                                        onOpenActions = { onOpenCollectionNoteActions(note) },
                                    )
                                }
                            }
                        }
                    }

                    if (sortedSections.isNotEmpty()) {
                        item {
                            StudyListLabel(title = "Sections")
                        }
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(bottom = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                sortedSections.forEach { section ->
                                    StudyCompactSectionCard(
                                        section = section,
                                        modifier = Modifier.widthIn(min = 168.dp),
                                        onClick = { onOpenSection(section) },
                                        onOpenActions = { onOpenSectionActions(section) },
                                    )
                                }
                            }
                        }
                    }
                }

                StudyListLayout.Grid -> {
                    if (sortedCollectionNotes.isNotEmpty()) {
                        item {
                            StudyListLabel(title = "Notes")
                        }
                        items(sortedCollectionNotes.chunked(2), key = { row -> row.joinToString("-") { it.id.toString() } }) { row ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                row.forEach { note ->
                                    StudyCompactNoteCard(
                                        note = note,
                                        modifier = Modifier.weight(1f),
                                        onClick = { onOpenCollectionNote(note) },
                                        onOpenActions = { onOpenCollectionNoteActions(note) },
                                    )
                                }
                                if (row.size == 1) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    if (sortedSections.isNotEmpty()) {
                        item {
                            StudyListLabel(title = "Sections")
                        }
                        items(sortedSections.chunked(2), key = { row -> row.joinToString("-") { it.id.toString() } }) { row ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                row.forEach { section ->
                                    StudyCompactSectionCard(
                                        section = section,
                                        modifier = Modifier.weight(1f),
                                        onClick = { onOpenSection(section) },
                                        onOpenActions = { onOpenSectionActions(section) },
                                    )
                                }
                                if (row.size == 1) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudyNotesScreen(
    collectionTitle: String,
    section: StudySectionUi,
    sortOption: StudyNoteSortOption,
    showSortMenu: Boolean,
    onBack: () -> Unit,
    onToggleSortMenu: () -> Unit,
    onSelectSort: (StudyNoteSortOption) -> Unit,
    onDismissSortMenu: () -> Unit,
    onSearch: () -> Unit,
    onOpenSectionActions: () -> Unit,
    onOpenNote: (StudyNoteUi) -> Unit,
    onCreateNote: () -> Unit,
    onOpenNoteActions: (StudyNoteUi) -> Unit,
) {
    val sortedNotes = remember(section.notes, sortOption) {
        when (sortOption) {
            StudyNoteSortOption.LastEdited -> section.notes.sortedWith(compareByDescending<StudyNoteUi> { it.isPinned }.thenByDescending { it.updatedAt })
            StudyNoteSortOption.Oldest -> section.notes.sortedWith(compareByDescending<StudyNoteUi> { it.isPinned }.thenBy { it.updatedAt })
            StudyNoteSortOption.Title -> section.notes.sortedWith(compareByDescending<StudyNoteUi> { it.isPinned }.thenBy { it.title.lowercase() })
        }
    }

    StudyListScaffold(
        title = section.title,
        fabLabel = "Create Note",
        onBack = onBack,
        onFabClick = onCreateNote,
        eyebrow = collectionTitle,
        actions = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                AppIconButton(modifier = Modifier.size(30.dp), onClick = onSearch) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "Search study",
                        tint = LocalAppColors.current.textSecondary,
                        modifier = Modifier.size(15.dp),
                    )
                }
                Box {
                    AppIconButton(modifier = Modifier.size(30.dp), onClick = onToggleSortMenu) {
                        Icon(
                            imageVector = Icons.Filled.FilterList,
                            contentDescription = "Sort notes",
                            tint = LocalAppColors.current.textSecondary,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    StudyNoteSortDropdownMenu(
                        expanded = showSortMenu,
                        selectedOption = sortOption,
                        onSelectOption = onSelectSort,
                        onDismiss = onDismissSortMenu,
                    )
                }
                AppIconButton(modifier = Modifier.size(30.dp), onClick = onOpenSectionActions) {
                    Icon(
                        imageVector = Icons.Filled.MoreHoriz,
                        contentDescription = "Section actions",
                        tint = LocalAppColors.current.textSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        },
    ) { contentPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
        ) {
            if (sortedNotes.isEmpty()) {
                item {
                    StudySearchHintCard(
                        text = "Create your first note in this section to start writing.",
                    )
                }
            }
            items(sortedNotes, key = { note -> note.id }) { note ->
                StudyListRow(
                    icon = Icons.Filled.Description,
                    title = note.title,
                    subtitle = buildString {
                        if (note.isPinned) append("Pinned • ")
                        append("Linked ayahs: ${note.linkedAyahCount}\nLast edited ${note.updatedAt.toStudyDateLabel()}")
                    },
                    onClick = { onOpenNote(note) },
                    onLongPress = { onOpenNoteActions(note) },
                    trailing = {
                        AppIconButton(
                            modifier = Modifier.size(32.dp),
                            onClick = { onOpenNoteActions(note) },
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MoreHoriz,
                                contentDescription = "Note actions",
                                tint = LocalAppColors.current.textSecondary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun StudyNoteEditorScreen(
    parentLabel: String,
    title: String,
    bodyValue: TextFieldValue,
    styleMarks: List<StudyStyleMark>,
    pendingStyles: Set<StudyInlineStyle>,
    onTitleChange: (String) -> Unit,
    onBodyChange: (TextFieldValue) -> Unit,
    onApplyInlineStyle: (StudyInlineStyle) -> Unit,
    onClearColor: () -> Unit,
    onApplyBulletList: () -> Unit,
    onApplyNumberedList: () -> Unit,
    onBack: () -> Unit,
) {
    val c = LocalAppColors.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val bodyFocusRequester = remember { FocusRequester() }
    val activeStyles = remember(bodyValue.selection, styleMarks, pendingStyles) {
        activeStylesForSelection(bodyValue, styleMarks, pendingStyles)
    }
    var showColorChoices by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
            .imePadding(),
    ) {
        StudyTopBar(
            title = "Note",
            eyebrow = parentLabel,
            onBack = onBack,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
        ) {
            StudyTitleField(
                value = title,
                onValueChange = onTitleChange,
            )

            Spacer(Modifier.height(10.dp))

            StudyEditorToolbar(
                activeStyles = activeStyles,
                showColorChoices = showColorChoices,
                onToggleColorChoices = {
                    if (activeStyles.any { it.isColorStyle() }) {
                        showColorChoices = false
                        onClearColor()
                    } else {
                        showColorChoices = !showColorChoices
                    }
                },
                onApplyInlineStyle = { style ->
                    showColorChoices = false
                    onApplyInlineStyle(style)
                },
                onApplyBulletList = {
                    onApplyBulletList()
                },
                onApplyNumberedList = {
                    onApplyNumberedList()
                },
            )

            Spacer(Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        bodyFocusRequester.requestFocus()
                        keyboardController?.show()
                    },
            ) {
                BasicTextField(
                    value = bodyValue,
                    onValueChange = onBodyChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 220.dp)
                        .focusRequester(bodyFocusRequester),
                    textStyle = AppType.bodyText.copy(
                        color = c.textBody,
                        fontSize = 14.sp,
                        lineHeight = 24.sp,
                        textDirection = TextDirection.ContentOrLtr,
                    ),
                    cursorBrush = SolidColor(c.primary),
                    visualTransformation = remember(styleMarks, c) {
                        StudyRichTextVisualTransformation(styleMarks, c)
                    },
                    maxLines = Int.MAX_VALUE,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Default,
                    ),
                    decorationBox = { innerTextField ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 8.dp),
                        ) {
                            if (bodyValue.text.isBlank()) {
                                Text(
                                    text = "Start writing your study note...",
                                    style = AppType.bodyText.copy(
                                        fontSize = 14.sp,
                                        lineHeight = 24.sp,
                                        textDirection = TextDirection.ContentOrLtr,
                                    ),
                                    color = c.textMuted,
                                )
                            }
                            innerTextField()
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun StudyTitleField(
    value: String,
    onValueChange: (String) -> Unit,
) {
    val c = LocalAppColors.current
    val titleStyle = AppType.screenTitle.copy(
        color = c.textPrimary,
        fontSize = 29.sp,
        lineHeight = 34.sp,
        textDirection = TextDirection.ContentOrLtr,
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp),
    ) {
        if (value.isBlank()) {
            Text(
                text = "Title",
                style = titleStyle.copy(color = c.textMuted),
            )
        }

        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            textStyle = titleStyle,
            cursorBrush = SolidColor(c.primary),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next,
            ),
            singleLine = true,
        )
    }
}

internal object StudyEditorTestTags {
    const val TOOLBAR = "study_toolbar"
    const val BUTTON_BOLD = "study_toolbar_bold"
    const val BUTTON_ITALIC = "study_toolbar_italic"
    const val BUTTON_UNDERLINE = "study_toolbar_underline"
    const val BUTTON_H1 = "study_toolbar_h1"
    const val BUTTON_H2 = "study_toolbar_h2"
    const val BUTTON_BULLET = "study_toolbar_bullet"
    const val BUTTON_NUMBERED = "study_toolbar_numbered"
    const val BUTTON_COLOR = "study_toolbar_color"
}

@Composable
internal fun StudyEditorToolbar(
    activeStyles: Set<StudyInlineStyle>,
    showColorChoices: Boolean,
    onToggleColorChoices: () -> Unit,
    onApplyInlineStyle: (StudyInlineStyle) -> Unit,
    onApplyBulletList: () -> Unit,
    onApplyNumberedList: () -> Unit,
) {
    val c = LocalAppColors.current
    val toolbarListState = rememberLazyListState()
    val hasActiveColor = activeStyles.any { style ->
        style.isColorStyle()
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(1f)
            .testTag(StudyEditorTestTags.TOOLBAR)
            .clip(RoundedCornerShape(16.dp))
            .background(if (c.usesNeutralToolbarStyling) c.surface else c.surfaceRaised, RoundedCornerShape(16.dp))
            .border(1.dp, c.borderSoft, RoundedCornerShape(16.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        LazyRow(
            modifier = Modifier
                .fillMaxWidth(),
            state = toolbarListState,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                StudyToolbarButton(
                    label = "B",
                    isActive = StudyInlineStyle.Bold in activeStyles,
                    testTag = StudyEditorTestTags.BUTTON_BOLD,
                    onClick = { onApplyInlineStyle(StudyInlineStyle.Bold) },
                )
            }
            item {
                StudyToolbarButton(
                    label = "I",
                    isActive = StudyInlineStyle.Italic in activeStyles,
                    testTag = StudyEditorTestTags.BUTTON_ITALIC,
                    onClick = { onApplyInlineStyle(StudyInlineStyle.Italic) },
                )
            }
            item {
                StudyToolbarButton(
                    label = "U",
                    isActive = StudyInlineStyle.Underline in activeStyles,
                    testTag = StudyEditorTestTags.BUTTON_UNDERLINE,
                    onClick = { onApplyInlineStyle(StudyInlineStyle.Underline) },
                )
            }
            item {
                StudyToolbarButton(
                    label = "H1",
                    isActive = StudyInlineStyle.H1 in activeStyles,
                    testTag = StudyEditorTestTags.BUTTON_H1,
                    onClick = { onApplyInlineStyle(StudyInlineStyle.H1) },
                )
            }
            item {
                StudyToolbarButton(
                    label = "H2",
                    isActive = StudyInlineStyle.H2 in activeStyles,
                    testTag = StudyEditorTestTags.BUTTON_H2,
                    onClick = { onApplyInlineStyle(StudyInlineStyle.H2) },
                )
            }
            item {
                StudyToolbarButton(
                    label = "• List",
                    testTag = StudyEditorTestTags.BUTTON_BULLET,
                    onClick = onApplyBulletList,
                )
            }
            item {
                StudyToolbarButton(
                    label = "1. List",
                    testTag = StudyEditorTestTags.BUTTON_NUMBERED,
                    onClick = onApplyNumberedList,
                )
            }
            item {
                StudyToolbarButton(
                    label = "Color",
                    isActive = hasActiveColor || showColorChoices,
                    testTag = StudyEditorTestTags.BUTTON_COLOR,
                    onClick = onToggleColorChoices,
                )
            }
            if (showColorChoices) {
                item {
                    StudyColorOption(
                        color = c.primary,
                        isActive = StudyInlineStyle.ColorBlue in activeStyles,
                        onClick = { onApplyInlineStyle(StudyInlineStyle.ColorBlue) },
                    )
                }
                item {
                    StudyColorOption(
                        color = c.rose,
                        isActive = StudyInlineStyle.ColorRed in activeStyles,
                        onClick = { onApplyInlineStyle(StudyInlineStyle.ColorRed) },
                    )
                }
                item {
                    StudyColorOption(
                        color = c.green,
                        isActive = StudyInlineStyle.ColorGreen in activeStyles,
                        onClick = { onApplyInlineStyle(StudyInlineStyle.ColorGreen) },
                    )
                }
                item {
                    StudyColorOption(
                        color = c.violet,
                        isActive = StudyInlineStyle.ColorPurple in activeStyles,
                        onClick = { onApplyInlineStyle(StudyInlineStyle.ColorPurple) },
                    )
                }
            }
        }
    }
}

@Composable
private fun StudySearchResultRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val c = LocalAppColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(c.surfaceRaised)
            .border(1.dp, c.borderSoft, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = title,
            style = AppType.cardSubtitle,
            color = c.textPrimary,
        )
        Text(
            text = subtitle,
            style = AppType.secondaryText,
            color = c.textSecondary,
            maxLines = 2,
        )
    }
}

private fun StudyInlineStyle.isColorStyle(): Boolean {
    return this == StudyInlineStyle.ColorBlue ||
        this == StudyInlineStyle.ColorRed ||
        this == StudyInlineStyle.ColorGreen ||
        this == StudyInlineStyle.ColorPurple
}

@Composable
private fun StudyToolbarButton(
    label: String,
    isActive: Boolean = false,
    testTag: String? = null,
    onClick: () -> Unit,
) {
    val c = LocalAppColors.current

    Box(
        modifier = Modifier
            .height(34.dp)
            .widthIn(min = 34.dp)
            .then(
                if (testTag != null) {
                    Modifier.testTag(testTag)
                } else {
                    Modifier
                },
            )
            .semantics { selected = isActive }
            .background(
                if (isActive && c.usesNeutralToolbarStyling) c.surfaceHigh
                else if (isActive) c.primaryDim
                else Color.Transparent,
                RoundedCornerShape(11.dp),
            )
            .border(
                1.dp,
                if (c.usesNeutralToolbarStyling) Color.Transparent
                else if (isActive) c.primaryBorder
                else c.borderSoft,
                RoundedCornerShape(11.dp),
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = AppType.actionPill.copy(fontSize = 10.5.sp),
            color = if (isActive && c.usesNeutralToolbarStyling) c.textPrimary else if (isActive) c.primaryText else c.textSecondary,
        )
    }
}

@Composable
private fun StudyColorOption(
    color: Color,
    isActive: Boolean,
    onClick: () -> Unit,
) {
    val c = LocalAppColors.current

    Box(
        modifier = Modifier
            .size(34.dp)
            .background(c.pillDefault, RoundedCornerShape(11.dp))
            .border(
                1.dp,
                if (isActive) c.primaryBorder else c.borderSoft,
                RoundedCornerShape(11.dp),
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(14.dp)
                .background(color, RoundedCornerShape(99.dp)),
        )
    }
}

@Composable
private fun StudyListScaffold(
    title: String,
    fabLabel: String,
    onBack: (() -> Unit)? = null,
    onFabClick: () -> Unit = {},
    eyebrow: String? = null,
    actions: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            StudyTopBar(
                title = title,
                eyebrow = eyebrow,
                onBack = onBack,
                actions = actions,
            )
            content(PaddingValues(start = 15.dp, end = 15.dp, top = 4.dp, bottom = 94.dp))
        }

        StudyFab(
            label = fabLabel,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 15.dp, bottom = 18.dp),
            onClick = onFabClick,
        )
    }
}

@Composable
private fun StudyTopBar(
    title: String,
    eyebrow: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {},
) {
    val c = LocalAppColors.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(2f)
            .background(c.bg)
            .padding(horizontal = 15.dp, vertical = 7.dp)
            .padding(bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            AppIconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = c.textSecondary,
                    modifier = Modifier.size(16.dp),
                )
            }
            Spacer(Modifier.size(8.dp))
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (!eyebrow.isNullOrBlank()) {
                Text(
                    text = eyebrow,
                    style = AppType.sectionHeader.copy(fontSize = 10.sp, letterSpacing = 1.sp),
                    color = c.editorEyebrow,
                )
            }
            Text(
                text = title,
                style = AppType.screenTitle,
                color = c.textPrimary,
            )
        }

        actions()
    }
}

@Composable
private fun StudyListLabel(
    title: String,
) {
    val c = LocalAppColors.current
    Text(
        text = title.uppercase(),
        style = AppType.sectionHeader,
        color = c.sectionLabel,
        modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
    )
}

@Composable
private fun StudyFilterDropdownMenu(
    expanded: Boolean,
    selectedLayout: StudyListLayout? = null,
    onSelectLayout: ((StudyListLayout) -> Unit)? = null,
    selectedOption: StudyFolderSortOption,
    onSelectOption: (StudyFolderSortOption) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalAppColors.current
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier
            .widthIn(min = 180.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(c.surface)
            .border(1.dp, c.borderSoft, RoundedCornerShape(16.dp)),
        containerColor = Color.Transparent,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        if (selectedLayout != null && onSelectLayout != null) {
            StudyMenuSectionLabel("LAYOUT")
            StudyMenuItem(
                label = "List",
                isSelected = selectedLayout == StudyListLayout.List,
                onClick = { onSelectLayout(StudyListLayout.List) },
            )
            StudyMenuItem(
                label = "Icon",
                isSelected = selectedLayout == StudyListLayout.Icon,
                onClick = { onSelectLayout(StudyListLayout.Icon) },
            )
            StudyMenuItem(
                label = "Grid",
                isSelected = selectedLayout == StudyListLayout.Grid,
                onClick = { onSelectLayout(StudyListLayout.Grid) },
            )
        }
        StudyMenuSectionLabel("SORT")
        StudyMenuItem(
            label = "Latest",
            isSelected = selectedOption == StudyFolderSortOption.Updated,
            onClick = { onSelectOption(StudyFolderSortOption.Updated) },
        )
        StudyMenuItem(
            label = "Oldest",
            isSelected = selectedOption == StudyFolderSortOption.Oldest,
            onClick = { onSelectOption(StudyFolderSortOption.Oldest) },
        )
        StudyMenuItem(
            label = "Title",
            isSelected = selectedOption == StudyFolderSortOption.Title,
            onClick = { onSelectOption(StudyFolderSortOption.Title) },
        )
    }
}

@Composable
private fun StudyNoteSortDropdownMenu(
    expanded: Boolean,
    selectedOption: StudyNoteSortOption,
    onSelectOption: (StudyNoteSortOption) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalAppColors.current
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier
            .widthIn(min = 180.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(c.surface)
            .border(1.dp, c.borderSoft, RoundedCornerShape(16.dp)),
        containerColor = Color.Transparent,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        StudyMenuSectionLabel("SORT")
        StudyMenuItem(
            label = "Latest",
            isSelected = selectedOption == StudyNoteSortOption.LastEdited,
            onClick = { onSelectOption(StudyNoteSortOption.LastEdited) },
        )
        StudyMenuItem(
            label = "Oldest",
            isSelected = selectedOption == StudyNoteSortOption.Oldest,
            onClick = { onSelectOption(StudyNoteSortOption.Oldest) },
        )
        StudyMenuItem(
            label = "Title",
            isSelected = selectedOption == StudyNoteSortOption.Title,
            onClick = { onSelectOption(StudyNoteSortOption.Title) },
        )
    }
}

@Composable
private fun StudyMenuSectionLabel(text: String) {
    val c = LocalAppColors.current
    Text(
        text = text,
        style = AppType.sectionHeader,
        color = c.sectionLabel,
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

@Composable
private fun StudyMenuItem(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val c = LocalAppColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = AppType.bodyText,
            color = if (isSelected) c.primaryText else c.textBody,
        )
        if (isSelected) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(c.primary),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StudyListRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    onLongPress: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    val c = LocalAppColors.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onLongPress != null) {
                    Modifier.combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClick,
                        onLongClick = onLongPress,
                    )
                } else {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClick,
                    )
                },
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.surfaceRaised, RoundedCornerShape(12.dp))
                    .border(1.dp, c.borderSoft, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = c.primary,
                    modifier = Modifier.size(18.dp),
                )
            }

            Spacer(Modifier.size(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = title,
                    style = AppType.cardSubtitle.copy(fontWeight = FontWeight.Medium),
                    color = c.textPrimary,
                )
                Text(
                    text = subtitle,
                    style = AppType.secondaryText,
                    color = c.textSecondary,
                    lineHeight = AppType.secondaryText.fontSize * 1.45f,
                )
            }

            if (trailing != null) {
                Spacer(Modifier.size(8.dp))
                trailing()
            }
        }

        HorizontalDivider(thickness = 1.dp, color = c.borderSoft)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StudyCompactCollectionCard(
    collection: StudyCollectionUi,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onOpenActions: () -> Unit,
) {
    val c = LocalAppColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(c.surfaceRaised, RoundedCornerShape(18.dp))
            .border(1.dp, c.borderSoft, RoundedCornerShape(18.dp))
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
                onLongClick = onOpenActions,
            )
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.primary.copy(alpha = 0.08f))
                    .border(1.dp, c.borderSoft, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Folder,
                    contentDescription = null,
                    tint = c.primary.copy(alpha = 0.88f),
                    modifier = Modifier.size(15.dp),
                )
            }
            AppIconButton(
                modifier = Modifier.size(28.dp),
                onClick = onOpenActions,
            ) {
                Icon(
                    imageVector = Icons.Filled.MoreHoriz,
                    contentDescription = "Collection actions",
                    tint = c.textSecondary,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
        Text(
            text = collection.title,
            style = AppType.cardSubtitle,
            color = c.textPrimary,
            maxLines = 2,
        )
        Text(
            text = "${collection.noteCount} notes • ${collection.sections.size} sections",
            style = AppType.secondaryText,
            color = c.textSecondary,
            maxLines = 2,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StudyCompactSectionCard(
    section: StudySectionUi,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onOpenActions: () -> Unit,
) {
    val c = LocalAppColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(c.surfaceRaised, RoundedCornerShape(18.dp))
            .border(1.dp, c.borderSoft, RoundedCornerShape(18.dp))
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
                onLongClick = onOpenActions,
            )
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.primary.copy(alpha = 0.08f))
                    .border(1.dp, c.borderSoft, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.FolderOpen,
                    contentDescription = null,
                    tint = c.primary.copy(alpha = 0.88f),
                    modifier = Modifier.size(15.dp),
                )
            }
            AppIconButton(
                modifier = Modifier.size(28.dp),
                onClick = onOpenActions,
            ) {
                Icon(
                    imageVector = Icons.Filled.MoreHoriz,
                    contentDescription = "Section actions",
                    tint = c.textSecondary,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
        Text(
            text = section.title,
            style = AppType.cardSubtitle,
            color = c.textPrimary,
            maxLines = 2,
        )
        Text(
            text = "${section.notes.size} notes",
            style = AppType.secondaryText,
            color = c.textSecondary,
            maxLines = 2,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StudyCompactNoteCard(
    note: StudyNoteUi,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onOpenActions: () -> Unit,
) {
    val c = LocalAppColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(c.surfaceRaised, RoundedCornerShape(18.dp))
            .border(1.dp, c.borderSoft, RoundedCornerShape(18.dp))
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
                onLongClick = onOpenActions,
            )
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.primary.copy(alpha = 0.08f))
                    .border(1.dp, c.borderSoft, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Description,
                    contentDescription = null,
                    tint = c.primary.copy(alpha = 0.88f),
                    modifier = Modifier.size(15.dp),
                )
            }
            AppIconButton(
                modifier = Modifier.size(28.dp),
                onClick = onOpenActions,
            ) {
                Icon(
                    imageVector = Icons.Filled.MoreHoriz,
                    contentDescription = "Note actions",
                    tint = c.textSecondary,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
        Text(
            text = note.title.ifBlank { "Untitled note" },
            style = AppType.cardSubtitle,
            color = c.textPrimary,
            maxLines = 2,
        )
        Text(
            text = buildString {
                if (note.isPinned) append("Pinned • ")
                append("Linked ayahs: ${note.linkedAyahCount}\nLast edited ${note.updatedAt.toStudyDateLabel()}")
            },
            style = AppType.secondaryText,
            color = c.textSecondary,
            maxLines = 3,
            lineHeight = AppType.secondaryText.fontSize * 1.4f,
        )
    }
}

@Composable
private fun StudyFab(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val c = LocalAppColors.current
    val shape = RoundedCornerShape(14.dp)

    Row(
        modifier = modifier
            .clip(shape)
            .background(c.surfaceRaised, shape)
            .border(1.dp, c.borderSoft, shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = Icons.Filled.Add,
            contentDescription = null,
            tint = c.primaryText,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = label,
            style = AppType.actionPill,
            color = c.textPrimary,
        )
    }
}

private enum class StudyNoteSortOption {
    LastEdited,
    Oldest,
    Title,
}

private enum class StudyScreenState {
    Collections,
    Sections,
    Notes,
    Editor,
}

private enum class StudyListLayout {
    List,
    Icon,
    Grid,
}

private enum class StudyFolderSortOption {
    Updated,
    Oldest,
    Title,
}

private sealed interface StudyNameSheetState {
    val sheetTitle: String
    val sheetHint: String
    val confirmLabel: String

    data object CreateCollection : StudyNameSheetState {
        override val sheetTitle = "Create collection"
        override val sheetHint = "Collection name"
        override val confirmLabel = "Create"
    }

    data class CreateSection(val collectionId: Long) : StudyNameSheetState {
        override val sheetTitle = "Create section"
        override val sheetHint = "Section name"
        override val confirmLabel = "Create"
    }

    data class RenameCollection(val collectionId: Long) : StudyNameSheetState {
        override val sheetTitle = "Rename collection"
        override val sheetHint = "Collection name"
        override val confirmLabel = "Save"
    }

    data class RenameSection(val sectionId: Long) : StudyNameSheetState {
        override val sheetTitle = "Rename section"
        override val sheetHint = "Section name"
        override val confirmLabel = "Save"
    }

    data class RenameNote(val noteId: Long) : StudyNameSheetState {
        override val sheetTitle = "Rename note"
        override val sheetHint = "Note title"
        override val confirmLabel = "Save"
    }
}

private data class StudyMoveNoteTarget(
    val note: StudyNoteUi,
    val sourceCollectionId: Long,
    val sourceSectionId: Long?,
)

private sealed interface StudyDeleteTarget {
    val dialogTitle: String
    val message: String

    data class Collection(val collectionId: Long, val title: String) : StudyDeleteTarget {
        override val dialogTitle = "Delete collection?"
        override val message = "Delete \"$title\" and all of its sections and notes?"
    }

    data class Section(val sectionId: Long, val title: String) : StudyDeleteTarget {
        override val dialogTitle = "Delete section?"
        override val message = "Delete \"$title\" and all notes inside it?"
    }

    data class Note(val noteId: Long, val title: String) : StudyDeleteTarget {
        override val dialogTitle = "Delete note?"
        override val message = "Delete \"$title\" from your Study workspace?"
    }
}

private sealed interface StudySearchResult {
    val key: String
    val icon: ImageVector
    val title: String
    val subtitle: String

    data class CollectionResult(
        val collectionId: Long,
        override val title: String,
        override val subtitle: String,
    ) : StudySearchResult {
        override val key = "collection_$collectionId"
        override val icon: ImageVector = Icons.Filled.Folder
    }

    data class SectionResult(
        val collectionId: Long,
        val sectionId: Long,
        override val title: String,
        override val subtitle: String,
    ) : StudySearchResult {
        override val key = "section_${collectionId}_$sectionId"
        override val icon: ImageVector = Icons.Filled.FolderOpen
    }

    data class NoteResult(
        val collectionId: Long,
        val sectionId: Long?,
        val noteId: Long,
        override val title: String,
        override val subtitle: String,
    ) : StudySearchResult {
        override val key = "note_${collectionId}_${sectionId ?: "root"}_$noteId"
        override val icon: ImageVector = Icons.Filled.Description
    }
}

private sealed interface StudyCreateMenuTarget {
    data object Root : StudyCreateMenuTarget
    data class Collection(val collection: StudyCollectionUi) : StudyCreateMenuTarget
}

private sealed interface StudyCreateNoteTarget {
    data object FromRoot : StudyCreateNoteTarget
    data class FromCollection(val collection: StudyCollectionUi) : StudyCreateNoteTarget
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudyCreateNameSheet(
    title: String,
    hint: String,
    value: String,
    confirmLabel: String,
    onValueChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val c = LocalAppColors.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.surface,
        contentColor = c.textPrimary,
        dragHandle = {},
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = title,
                style = AppType.cardTitle,
                color = c.textPrimary,
            )
            StudySheetField(
                value = value,
                hint = hint,
                onValueChange = onValueChange,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
            ) {
                AppButton(
                    label = "Cancel",
                    onClick = onDismiss,
                )
                AppButton(
                    label = confirmLabel,
                    variant = com.example.quranicthreads.ui.components.BtnVariant.Filled,
                    onClick = onConfirm,
                )
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudyNoteActionsSheet(
    note: StudyNoteUi,
    onDismiss: () -> Unit,
    onTogglePin: () -> Unit,
    onShare: () -> Unit,
    onCopy: () -> Unit,
    onMoveNote: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    val c = LocalAppColors.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.surface,
        contentColor = c.textPrimary,
        dragHandle = {},
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = note.title,
                style = AppType.cardTitle,
                color = c.textPrimary,
            )
            Text(
                text = "Keep this note organised and easy to revisit.",
                style = AppType.secondaryText,
                color = c.textSecondary,
            )
            StudySheetActionRow(
                title = if (note.isPinned) "Unpin" else "Pin",
                subtitle = if (note.isPinned) "Remove this note from pinned notes." else "Keep this note surfaced first.",
                icon = Icons.Filled.PushPin,
                onClick = onTogglePin,
            )
            StudySheetActionRow(
                title = "Share",
                subtitle = "Share this note in a clean readable format.",
                icon = Icons.Filled.Share,
                onClick = onShare,
            )
            StudySheetActionRow(
                title = "Copy",
                subtitle = "Copy this note to the clipboard.",
                icon = Icons.Filled.ContentCopy,
                onClick = onCopy,
            )
            StudySheetActionRow(
                title = "Move Note",
                subtitle = "Send this note to another section.",
                icon = Icons.Filled.FolderOpen,
                onClick = onMoveNote,
            )
            StudySheetActionRow(
                title = "Rename",
                subtitle = "Change the note title.",
                icon = Icons.Filled.DriveFileRenameOutline,
                onClick = onRename,
            )
            StudySheetActionRow(
                title = "Delete",
                subtitle = "Remove this note from Study.",
                icon = Icons.Filled.DeleteOutline,
                isDestructive = true,
                onClick = onDelete,
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudyCollectionActionsSheet(
    title: String,
    onDismiss: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    StudyEntityActionsSheet(
        title = title,
        onDismiss = onDismiss,
        onRename = onRename,
        onDelete = onDelete,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudyCreateMenuSheet(
    createContainerLabel: String,
    onDismiss: () -> Unit,
    onCreateContainer: () -> Unit,
    onCreateNote: () -> Unit,
) {
    val c = LocalAppColors.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.surface,
        contentColor = c.textPrimary,
        dragHandle = {},
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Create",
                style = AppType.cardTitle,
                color = c.textPrimary,
            )
            StudySheetActionRow(
                title = createContainerLabel,
                subtitle = "Add a new item to this level of Study.",
                icon = Icons.Filled.Add,
                onClick = onCreateContainer,
            )
            StudySheetActionRow(
                title = "Create Note",
                subtitle = "Start a new note directly from here.",
                icon = Icons.Filled.Description,
                onClick = onCreateNote,
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudyCreateNoteSheet(
    collections: List<StudyCollectionUi>,
    lockedCollectionId: Long?,
    selectedCollectionId: Long?,
    onSelectCollection: (Long) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val c = LocalAppColors.current
    val availableCollections = if (lockedCollectionId != null) {
        collections.filter { it.id == lockedCollectionId }
    } else {
        collections
    }
    val selectedCollection = availableCollections.firstOrNull { it.id == selectedCollectionId }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.surface,
        contentColor = c.textPrimary,
        dragHandle = {},
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Create note",
                style = AppType.cardTitle,
                color = c.textPrimary,
            )

            if (availableCollections.isEmpty()) {
                StudySearchHintCard(
                    text = if (lockedCollectionId == null) {
                        "Create a collection first, then you can add a note."
                    } else {
                        "This note will be created directly inside this collection."
                    },
                )
            } else {
                if (lockedCollectionId == null) {
                    Text(
                        text = "Collection",
                        style = AppType.sectionHeader,
                        color = c.sectionLabel,
                    )
                    StudySelectionList(
                        rows = availableCollections.map { collection ->
                            StudySelectionRow(
                                id = collection.id,
                                title = collection.title,
                                subtitle = "${collection.noteCount} notes • ${collection.sections.size} sections",
                                isSelected = collection.id == selectedCollectionId,
                                onClick = { onSelectCollection(collection.id) },
                            )
                        },
                    )
                }
                selectedCollection?.let { collection ->
                    StudySearchHintCard(
                        text = if (lockedCollectionId == null) {
                            "The note will be created directly in ${collection.title}. You can move it into a section later."
                        } else {
                            "This note will be created directly in ${collection.title}. You can move it into a section later."
                        },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
            ) {
                AppButton(
                    label = "Cancel",
                    onClick = onDismiss,
                )
                AppButton(
                    label = "Create Note",
                    variant = com.example.quranicthreads.ui.components.BtnVariant.Filled,
                    onClick = onConfirm,
                )
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudySectionActionsSheet(
    title: String,
    onDismiss: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    StudyEntityActionsSheet(
        title = title,
        onDismiss = onDismiss,
        onRename = onRename,
        onDelete = onDelete,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudyEntityActionsSheet(
    title: String,
    onDismiss: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    val c = LocalAppColors.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.surface,
        contentColor = c.textPrimary,
        dragHandle = {},
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                style = AppType.cardTitle,
                color = c.textPrimary,
            )
            StudySheetActionRow(
                title = "Rename",
                subtitle = "Change the title.",
                icon = Icons.Filled.DriveFileRenameOutline,
                onClick = onRename,
            )
            StudySheetActionRow(
                title = "Delete",
                subtitle = "Remove this item from Study.",
                icon = Icons.Filled.DeleteOutline,
                isDestructive = true,
                onClick = onDelete,
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudyMoveNoteSheet(
    noteTitle: String,
    currentCollectionTitle: String,
    currentSectionTitle: String,
    collections: List<StudyCollectionUi>,
    selectedCollectionId: Long?,
    selectedSectionId: Long?,
    onSelectCollection: (Long) -> Unit,
    onSelectSection: (Long?) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val c = LocalAppColors.current
    val selectedCollection = collections.firstOrNull { it.id == selectedCollectionId }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.surface,
        contentColor = c.textPrimary,
        dragHandle = {},
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Move note",
                style = AppType.cardTitle,
                color = c.textPrimary,
            )
            Text(
                text = noteTitle,
                style = AppType.cardSubtitle,
                color = c.textPrimary,
            )
            Text(
                text = if (currentSectionTitle.isBlank()) {
                    "Currently in $currentCollectionTitle"
                } else {
                    "Currently in $currentCollectionTitle • $currentSectionTitle"
                },
                style = AppType.secondaryText,
                color = c.textSecondary,
            )

            Text(
                text = "Collection",
                style = AppType.sectionHeader,
                color = c.sectionLabel,
            )
            StudySelectionList(
                rows = collections.map { collection ->
                    StudySelectionRow(
                        id = collection.id,
                        title = collection.title,
                        subtitle = "${collection.noteCount} notes • ${collection.sections.size} sections",
                        isSelected = collection.id == selectedCollectionId,
                        onClick = { onSelectCollection(collection.id) },
                    )
                },
            )

            if (selectedCollection != null) {
                Text(
                    text = "Section",
                    style = AppType.sectionHeader,
                    color = c.sectionLabel,
                )
                StudySelectionList(
                    rows = buildList {
                        add(
                            StudySelectionRow(
                                id = -1L,
                                title = "Keep in ${selectedCollection.title}",
                                subtitle = "Leave this note directly inside the collection.",
                                isSelected = selectedSectionId == null,
                                onClick = { onSelectSection(null) },
                            ),
                        )
                        selectedCollection.sections.forEach { section ->
                            add(
                                StudySelectionRow(
                                    id = section.id,
                                    title = section.title,
                                    subtitle = "${section.notes.size} notes",
                                    isSelected = section.id == selectedSectionId,
                                    onClick = { onSelectSection(section.id) },
                                ),
                            )
                        }
                    },
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
            ) {
                AppButton(
                    label = "Cancel",
                    onClick = onDismiss,
                )
                AppButton(
                    label = "Move",
                    variant = com.example.quranicthreads.ui.components.BtnVariant.Filled,
                    onClick = onConfirm,
                )
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudySortSheet(
    selectedOption: StudyNoteSortOption,
    onSelectOption: (StudyNoteSortOption) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = LocalAppColors.current
    val options = listOf(
        StudyNoteSortOption.LastEdited to "Last edited",
        StudyNoteSortOption.Oldest to "Oldest",
        StudyNoteSortOption.Title to "Title",
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.surface,
        contentColor = c.textPrimary,
        dragHandle = {},
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Sort notes",
                style = AppType.cardTitle,
                color = c.textPrimary,
            )
            options.forEach { (option, label) ->
                StudySheetActionRow(
                    title = label,
                    subtitle = if (option == selectedOption) "Selected" else "",
                    isSelected = option == selectedOption,
                    onClick = { onSelectOption(option) },
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun StudySheetField(
    value: String,
    hint: String,
    onValueChange: (String) -> Unit,
) {
    val c = LocalAppColors.current

    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        textStyle = AppType.bodyText.copy(color = c.textPrimary),
        placeholder = {
            Text(
                text = hint,
                style = AppType.bodyText,
                color = c.textMuted,
            )
        },
        colors = TextFieldDefaults.colors(
            focusedContainerColor = c.surfaceRaised,
            unfocusedContainerColor = c.surfaceRaised,
            disabledContainerColor = c.surfaceRaised,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
            focusedTextColor = c.textPrimary,
            unfocusedTextColor = c.textPrimary,
            cursorColor = c.primary,
        ),
        shape = RoundedCornerShape(14.dp),
        singleLine = true,
    )
}

@Composable
private fun StudySheetActionRow(
    title: String,
    subtitle: String,
    icon: ImageVector? = null,
    isSelected: Boolean = false,
    isDestructive: Boolean = false,
    onClick: () -> Unit,
) {
    val c = LocalAppColors.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (isSelected) c.primaryDim else c.surfaceRaised, RoundedCornerShape(14.dp))
            .border(
                1.dp,
                if (isSelected) c.primaryBorder else c.borderSoft,
                RoundedCornerShape(14.dp),
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isDestructive) c.rose else c.textSecondary,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.size(10.dp))
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = AppType.cardSubtitle.copy(fontWeight = FontWeight.Medium),
                color = if (isDestructive) c.rose else c.textPrimary,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = AppType.secondaryText,
                    color = c.textSecondary,
                )
            }
        }
    }
}

@Composable
private fun StudySelectionList(
    rows: List<StudySelectionRow>,
) {
    val c = LocalAppColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(c.surfaceRaised, RoundedCornerShape(16.dp))
            .border(1.dp, c.borderSoft, RoundedCornerShape(16.dp)),
    ) {
        rows.forEachIndexed { index, row ->
            StudySelectionListRow(row = row)
            if (index != rows.lastIndex) {
                HorizontalDivider(thickness = 1.dp, color = c.borderSoft)
            }
        }
    }
}

@Composable
private fun StudySelectionListRow(
    row: StudySelectionRow,
) {
    val c = LocalAppColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (row.isSelected) c.primaryDim else Color.Transparent)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = row.onClick,
            )
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = row.title,
                style = AppType.cardSubtitle.copy(fontWeight = FontWeight.Medium),
                color = c.textPrimary,
            )
            Text(
                text = row.subtitle,
                style = AppType.secondaryText,
                color = c.textSecondary,
            )
        }
        if (row.isSelected) {
            Text(
                text = "Selected",
                style = AppType.secondaryText,
                color = c.primary,
            )
        }
    }
}

private data class StudySelectionRow(
    val id: Long,
    val title: String,
    val subtitle: String,
    val isSelected: Boolean,
    val onClick: () -> Unit,
)

@Composable
private fun StudySearchHintCard(
    text: String,
) {
    val c = LocalAppColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(c.surfaceRaised, RoundedCornerShape(16.dp))
            .border(1.dp, c.borderSoft, RoundedCornerShape(16.dp))
            .padding(horizontal = 15.dp, vertical = 14.dp),
    ) {
        Text(
            text = text,
            style = AppType.bodyText,
            color = c.textBody,
        )
    }
}

private fun buildStudySearchResults(
    collections: List<StudyCollectionUi>,
    rawQuery: String,
): List<StudySearchResult> {
    val query = rawQuery.trim()
    if (query.isBlank()) return emptyList()
    val normalized = query.lowercase(Locale.getDefault())

    return buildList {
        collections.forEach { collection ->
            if (collection.title.lowercase(Locale.getDefault()).contains(normalized)) {
                add(
                    StudySearchResult.CollectionResult(
                        collectionId = collection.id,
                        title = collection.title,
                        subtitle = "${collection.noteCount} notes • ${collection.sections.size} sections",
                    ),
                )
            }
            collection.notes.forEach { note ->
                if (
                    note.title.lowercase(Locale.getDefault()).contains(normalized) ||
                    stripLinkedAyahTokens(note.body).lowercase(Locale.getDefault()).contains(normalized)
                ) {
                    add(
                        StudySearchResult.NoteResult(
                            collectionId = collection.id,
                            sectionId = null,
                            noteId = note.id,
                            title = note.title.ifBlank { "Untitled note" },
                            subtitle = collection.title,
                        ),
                    )
                }
            }
            collection.sections.forEach { section ->
                if (
                    section.title.lowercase(Locale.getDefault()).contains(normalized) ||
                    collection.title.lowercase(Locale.getDefault()).contains(normalized)
                ) {
                    add(
                        StudySearchResult.SectionResult(
                            collectionId = collection.id,
                            sectionId = section.id,
                            title = section.title,
                            subtitle = collection.title,
                        ),
                    )
                }
                section.notes.forEach { note ->
                    if (
                        note.title.lowercase(Locale.getDefault()).contains(normalized) ||
                        stripLinkedAyahTokens(note.body).lowercase(Locale.getDefault()).contains(normalized)
                    ) {
                        add(
                            StudySearchResult.NoteResult(
                                collectionId = collection.id,
                                sectionId = section.id,
                                noteId = note.id,
                                title = note.title.ifBlank { "Untitled note" },
                                subtitle = "${collection.title} • ${section.title}",
                            ),
                        )
                    }
                }
            }
        }
    }.distinctBy { it.key }
}

private fun shareStudyNote(
    context: Context,
    note: StudyNoteUi,
) {
    val plainBody = stripLinkedAyahTokens(note.body)
    val body = buildString {
        append(note.title.ifBlank { "Untitled note" })
        if (plainBody.isNotBlank()) {
            append("\n\n")
            append(plainBody.trim())
        }
        if (note.linkedAyahKeys.isNotEmpty()) {
            append("\n\nLinked ayahs: ")
            append(note.linkedAyahKeys.joinToString(", "))
        }
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, body)
    }
    context.startActivity(Intent.createChooser(intent, "Share note"))
}

private fun copyStudyNote(
    context: Context,
    note: StudyNoteUi,
) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    val plainBody = stripLinkedAyahTokens(note.body)
    val copiedText = buildString {
        append(note.title.ifBlank { "Untitled note" })
        if (plainBody.isNotBlank()) {
            append("\n\n")
            append(plainBody.trim())
        }
    }
    clipboard.setPrimaryClip(ClipData.newPlainText("Study note", copiedText))
}

private fun Long.toStudyDateLabel(): String {
    val calendar = Calendar.getInstance()
    val todayKey = calendar.run {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        timeInMillis
    }
    val yesterdayKey = todayKey - 24L * 60L * 60L * 1000L
    return when {
        this >= todayKey -> "Today"
        this >= yesterdayKey -> "Yesterday"
        else -> SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(this))
    }
}

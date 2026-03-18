package com.example.quranicthreads.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.quranicthreads.data.model.BookmarkListItemUi
import com.example.quranicthreads.data.model.ReflectionsFilterMode
import com.example.quranicthreads.data.model.ReflectionEditorUiState
import com.example.quranicthreads.data.model.ReflectionActionsUiState
import com.example.quranicthreads.data.model.ReflectionFocusState
import com.example.quranicthreads.data.model.ReflectionListItemUi
import com.example.quranicthreads.data.model.SurahInfo
import com.example.quranicthreads.data.model.TagUiModel
import com.example.quranicthreads.data.model.quranCatalog
import com.example.quranicthreads.data.repository.BookmarkRepository
import com.example.quranicthreads.data.repository.QuranAssetRepository
import com.example.quranicthreads.data.repository.ReflectionRepository
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ReflectionsViewModel(
    private val repository: ReflectionRepository,
    private val bookmarkRepository: BookmarkRepository,
    private val quranRepository: QuranAssetRepository,
) : ViewModel() {
    private val _editorState = MutableStateFlow(ReflectionEditorUiState())
    private val _actionsState = MutableStateFlow(ReflectionActionsUiState())
    private val _focusState = MutableStateFlow(ReflectionFocusState())
    private val selectedFilterMode = MutableStateFlow(ReflectionsFilterMode.All)
    private val selectedFilterTagId = MutableStateFlow<Long?>(null)
    val editorState: StateFlow<ReflectionEditorUiState> = _editorState.asStateFlow()
    val actionsState: StateFlow<ReflectionActionsUiState> = _actionsState.asStateFlow()
    val focusState: StateFlow<ReflectionFocusState> = _focusState.asStateFlow()
    val activeFilterMode: StateFlow<ReflectionsFilterMode> = selectedFilterMode.asStateFlow()
    val activeFilterTagId: StateFlow<Long?> = selectedFilterTagId.asStateFlow()

    private val allReflectionsSource: StateFlow<List<ReflectionListItemUi>> = repository.observeAllReflections()
        .map { reflections -> reflections.map { it.toUiModel() } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val allTags: StateFlow<List<TagUiModel>> = repository.observeAllTags()
        .map { tags -> tags.map { TagUiModel(id = it.id, name = it.name) } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val allReflections: StateFlow<List<ReflectionListItemUi>> = combine(
        allReflectionsSource,
        selectedFilterMode,
        selectedFilterTagId,
    ) { reflections, mode, selectedTagId ->
        if (mode == ReflectionsFilterMode.Bookmarks) {
            emptyList()
        } else if (selectedTagId == null) {
            reflections
        } else {
            reflections.filter { reflection -> reflection.tags.any { it.id == selectedTagId } }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val bookmarks: StateFlow<List<BookmarkListItemUi>> = bookmarkRepository.observeAllBookmarks()
        .mapLatest { bookmarks ->
            bookmarks.map { bookmark ->
                val surah = quranCatalog.firstOrNull { it.num == bookmark.surahNumber } ?: quranCatalog.first()
                val ayah = quranRepository.getAyah(bookmark.surahNumber, bookmark.ayahNumber)
                BookmarkListItemUi(
                    id = bookmark.id,
                    surahNumber = bookmark.surahNumber,
                    ayahNumber = bookmark.ayahNumber,
                    surahName = surah.name,
                    referenceLabel = "${surah.name} ${bookmark.surahNumber}:${bookmark.ayahNumber}",
                    createdAt = bookmark.createdAt,
                    arabicText = ayah?.arabicText.orEmpty(),
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    val recentReflections: StateFlow<List<ReflectionListItemUi>> = repository.observeRecentReflections(limit = 3)
        .map { reflections -> reflections.map { it.toUiModel() } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    fun observeReflectionsForSurah(surahNumber: Int): Flow<Map<Int, ReflectionListItemUi>> {
        return allReflectionsSource.map { reflections ->
            reflections
                .asSequence()
                .filter { it.surahNumber == surahNumber && it.ayahNumber != null }
                .associateBy { it.ayahNumber!! }
        }
    }

    fun observeBookmarksForSurah(surahNumber: Int): Flow<Set<Int>> {
        return bookmarkRepository.observeBookmarksForSurah(surahNumber)
    }

    fun openEditor(surah: SurahInfo, ayahNumber: Int) {
        openEditorInternal(surah, ayahNumber, openTagSheet = false)
    }

    fun openEditorWithTagSheet(surah: SurahInfo, ayahNumber: Int) {
        openEditorInternal(surah, ayahNumber, openTagSheet = true)
    }

    private fun openEditorInternal(surah: SurahInfo, ayahNumber: Int, openTagSheet: Boolean) {
        _editorState.value = ReflectionEditorUiState(
            isVisible = true,
            surahNumber = surah.num,
            surahName = surah.name,
            ayahNumber = ayahNumber,
            isLoading = true,
        )

        viewModelScope.launch {
            val existing = repository.getReflectionForAyah(surah.num, ayahNumber)
            _editorState.value = ReflectionEditorUiState(
                isVisible = true,
                surahNumber = surah.num,
                surahName = surah.name,
                ayahNumber = ayahNumber,
                reflectionId = existing?.id,
                title = existing?.title.orEmpty(),
                content = existing?.content.orEmpty(),
                isStandalone = false,
                attachedTags = existing?.tags?.map { TagUiModel(id = it.id, name = it.name) }.orEmpty(),
                isLoading = false,
                isTagSheetVisible = openTagSheet,
            )
        }
    }

    fun openStandaloneEditor(reflectionId: Long? = null, openTagSheet: Boolean = false) {
        _editorState.value = ReflectionEditorUiState(
            isVisible = true,
            reflectionId = reflectionId,
            isStandalone = true,
            isLoading = reflectionId != null,
        )

        if (reflectionId == null) return

        viewModelScope.launch {
            val existing = repository.getReflectionById(reflectionId)
            _editorState.value = ReflectionEditorUiState(
                isVisible = true,
                reflectionId = existing?.id,
                title = existing?.title.orEmpty(),
                content = existing?.content.orEmpty(),
                isStandalone = true,
                attachedTags = existing?.tags?.map { TagUiModel(id = it.id, name = it.name) }.orEmpty(),
                isLoading = false,
                isTagSheetVisible = openTagSheet,
            )
        }
    }

    fun openEditor(reflection: ReflectionListItemUi) {
        if (reflection.isStandalone) {
            openStandaloneEditor(reflection.id)
        } else {
            val surahNumber = reflection.surahNumber ?: return
            val ayahNumber = reflection.ayahNumber ?: return
            val surah = quranCatalog.firstOrNull { it.num == surahNumber } ?: quranCatalog.first()
            openEditor(surah, ayahNumber)
        }
    }

    fun updateTitle(title: String) {
        _editorState.update { current -> current.copy(title = title) }
    }

    fun updateDraft(content: String) {
        _editorState.update { current -> current.copy(content = content) }
    }

    fun saveEditor() {
        val draft = _editorState.value
        val trimmed = draft.content.trim()
        val trimmedTitle = draft.title.trim()
        if (trimmed.isEmpty() || draft.isSaving) return
        if (draft.isStandalone && trimmedTitle.isEmpty()) return

        _editorState.update { it.copy(isSaving = true) }
        viewModelScope.launch {
            repository.saveReflection(
                reflectionId = draft.reflectionId,
                surahNumber = draft.surahNumber,
                ayahNumber = draft.ayahNumber,
                title = if (draft.isStandalone) trimmedTitle else "",
                content = trimmed,
                tagIds = draft.attachedTags.map { it.id }.toSet(),
            )
            _editorState.value = ReflectionEditorUiState()
        }
    }

    fun closeEditor() {
        _editorState.value = ReflectionEditorUiState()
    }

    fun openActions(reflection: ReflectionListItemUi) {
        _actionsState.value = ReflectionActionsUiState(selectedReflection = reflection)
    }

    fun closeActions() {
        _actionsState.value = ReflectionActionsUiState()
    }

    fun requestDeleteReflection() {
        val reflection = _actionsState.value.selectedReflection ?: return
        _actionsState.value = ReflectionActionsUiState(
            pendingDeleteReflection = reflection,
        )
    }

    fun cancelDeleteReflection() {
        _actionsState.update { it.copy(pendingDeleteReflection = null) }
    }

    fun confirmDeleteReflection() {
        val reflection = _actionsState.value.pendingDeleteReflection ?: return
        viewModelScope.launch {
            repository.deleteReflection(reflection.id)
            _actionsState.value = ReflectionActionsUiState()
            _focusState.value = ReflectionFocusState()
        }
    }

    fun togglePinned(reflection: ReflectionListItemUi) {
        viewModelScope.launch {
            repository.togglePinned(
                reflectionId = reflection.id,
                isPinned = !reflection.isPinned,
            )
            _actionsState.value = ReflectionActionsUiState()
        }
    }

    fun focusReflection(reflectionId: Long) {
        _focusState.value = ReflectionFocusState(reflectionId = reflectionId)
    }

    fun consumeFocusReflection() {
        _focusState.value = ReflectionFocusState()
    }

    fun selectAllFilter() {
        selectedFilterMode.value = ReflectionsFilterMode.All
        selectedFilterTagId.value = null
    }

    fun selectBookmarksFilter() {
        selectedFilterMode.value = ReflectionsFilterMode.Bookmarks
        selectedFilterTagId.value = null
    }

    fun selectFilterTag(tagId: Long?) {
        selectedFilterMode.value = ReflectionsFilterMode.All
        selectedFilterTagId.value = tagId
    }

    fun toggleBookmark(surahNumber: Int, ayahNumber: Int) {
        viewModelScope.launch {
            bookmarkRepository.toggleBookmark(surahNumber, ayahNumber)
        }
    }

    fun openTagSheet() {
        _editorState.update { it.copy(isTagSheetVisible = true) }
    }

    fun closeTagSheet() {
        _editorState.update { it.copy(isTagSheetVisible = false, newTagName = "", pendingDeleteTag = null) }
    }

    fun updateNewTagName(name: String) {
        _editorState.update { it.copy(newTagName = name) }
    }

    fun toggleTag(tag: TagUiModel) {
        _editorState.update { current ->
            val alreadyAttached = current.attachedTags.any { it.id == tag.id }
            current.copy(
                attachedTags = if (alreadyAttached) {
                    current.attachedTags.filterNot { it.id == tag.id }
                } else {
                    (current.attachedTags + tag).sortedBy { it.name.lowercase() }
                }
            )
        }
    }

    fun createTagAndAttach() {
        val name = _editorState.value.newTagName
        viewModelScope.launch {
            val tag = repository.createOrGetTag(name) ?: return@launch
            _editorState.update { current ->
                val uiTag = TagUiModel(id = tag.id, name = tag.name)
                current.copy(
                    attachedTags = (current.attachedTags + uiTag).distinctBy { it.id }.sortedBy { it.name.lowercase() },
                    newTagName = "",
                )
            }
        }
    }

    fun requestDeleteTag(tag: TagUiModel) {
        _editorState.update { it.copy(pendingDeleteTag = tag) }
    }

    fun cancelDeleteTag() {
        _editorState.update { it.copy(pendingDeleteTag = null) }
    }

    fun confirmDeleteTag() {
        val tag = _editorState.value.pendingDeleteTag ?: return
        viewModelScope.launch {
            repository.deleteTag(tag.id)
            _editorState.update { current ->
                current.copy(
                    pendingDeleteTag = null,
                    attachedTags = current.attachedTags.filterNot { it.id == tag.id },
                )
            }
        }
    }

    companion object {
        fun factory(
            repository: ReflectionRepository,
            bookmarkRepository: BookmarkRepository,
            quranRepository: QuranAssetRepository,
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return ReflectionsViewModel(repository, bookmarkRepository, quranRepository) as T
                }
            }
    }
}

private fun com.example.quranicthreads.data.model.ReflectionRecord.toUiModel(): ReflectionListItemUi {
    val surah = surahNumber?.let { number -> quranCatalog.firstOrNull { it.num == number } }
    val isStandalone = surahNumber == null || ayahNumber == null
    val previewText = content
        .replace(Regex("\\s+"), " ")
        .trim()
        .let { normalized ->
            if (normalized.length <= 150) normalized else normalized.take(147).trimEnd() + "..."
        }

    return ReflectionListItemUi(
        id = id,
        surahNumber = surahNumber,
        ayahNumber = ayahNumber,
        surahName = surah?.name,
        referenceLabel = if (isStandalone) title.ifBlank { "Standalone reflection" } else "${surah?.name} $surahNumber:$ayahNumber",
        title = title,
        typeLabel = if (isStandalone) "Standalone" else "Ayah",
        isStandalone = isStandalone,
        content = content,
        preview = previewText,
        createdAt = createdAt,
        updatedAt = updatedAt,
        isPinned = isPinned,
        tags = tags.map { TagUiModel(id = it.id, name = it.name) },
    )
}

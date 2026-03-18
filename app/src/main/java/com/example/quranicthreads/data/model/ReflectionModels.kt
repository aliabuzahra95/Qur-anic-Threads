package com.example.quranicthreads.data.model

data class ReflectionRecord(
    val id: Long,
    val surahNumber: Int?,
    val ayahNumber: Int?,
    val title: String,
    val content: String,
    val createdAt: Long,
    val updatedAt: Long,
    val isPinned: Boolean,
    val tags: List<TagRecord>,
)

data class TagRecord(
    val id: Long,
    val name: String,
    val createdAt: Long,
)

data class TagUiModel(
    val id: Long,
    val name: String,
)

data class BookmarkRecord(
    val id: Long,
    val surahNumber: Int,
    val ayahNumber: Int,
    val createdAt: Long,
)

data class BookmarkListItemUi(
    val id: Long,
    val surahNumber: Int,
    val ayahNumber: Int,
    val surahName: String,
    val referenceLabel: String,
    val createdAt: Long,
    val arabicText: String,
)

data class ReflectionListItemUi(
    val id: Long,
    val surahNumber: Int?,
    val ayahNumber: Int?,
    val surahName: String?,
    val referenceLabel: String,
    val title: String,
    val typeLabel: String,
    val isStandalone: Boolean,
    val content: String,
    val preview: String,
    val createdAt: Long,
    val updatedAt: Long,
    val isPinned: Boolean,
    val tags: List<TagUiModel>,
)

data class ReflectionEditorUiState(
    val isVisible: Boolean = false,
    val surahNumber: Int? = null,
    val surahName: String? = null,
    val ayahNumber: Int? = null,
    val reflectionId: Long? = null,
    val title: String = "",
    val content: String = "",
    val isStandalone: Boolean = false,
    val attachedTags: List<TagUiModel> = emptyList(),
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val isTagSheetVisible: Boolean = false,
    val newTagName: String = "",
    val pendingDeleteTag: TagUiModel? = null,
)

data class ReflectionFocusState(
    val reflectionId: Long? = null,
)

data class ReflectionActionsUiState(
    val selectedReflection: ReflectionListItemUi? = null,
    val pendingDeleteReflection: ReflectionListItemUi? = null,
)

enum class ReflectionsFilterMode {
    All,
    Bookmarks,
}

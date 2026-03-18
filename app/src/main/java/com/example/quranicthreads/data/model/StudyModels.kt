package com.example.quranicthreads.data.model

data class StudyWorkspace(
    val collections: List<StudyCollectionUi> = emptyList(),
    val deletedCollections: List<StudyDeletedItem> = emptyList(),
    val deletedSections: List<StudyDeletedItem> = emptyList(),
    val deletedNotes: List<StudyDeletedItem> = emptyList(),
)

data class StudyDeletedItem(
    val id: Long,
    val deletedAt: Long,
)

data class StudyCollectionUi(
    val id: Long,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val notes: List<StudyNoteUi>,
    val sections: List<StudySectionUi>,
) {
    val noteCount: Int
        get() = notes.size + sections.sumOf { section -> section.notes.size }
}

data class StudySectionUi(
    val id: Long,
    val collectionId: Long,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val notes: List<StudyNoteUi>,
)

data class StudyNoteUi(
    val id: Long,
    val collectionId: Long,
    val sectionId: Long?,
    val title: String,
    val body: String,
    val linkedAyahBlocks: List<StudyLinkedAyahBlock>,
    val styleMarks: List<StudyStyleMark>,
    val isPinned: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
) {
    val linkedAyahKeys: List<String>
        get() = linkedAyahBlocks.map { it.verseKey }

    val linkedAyahCount: Int
        get() = linkedAyahBlocks.size
}

data class StudyLinkedAyahBlock(
    val tokenId: String,
    val surahNumber: Int,
    val ayahNumber: Int,
) {
    val verseKey: String
        get() = "$surahNumber:$ayahNumber"
}

data class StudyLinkedNoteReference(
    val collectionId: Long,
    val sectionId: Long?,
    val noteId: Long,
    val noteTitle: String,
    val parentLabel: String,
    val preview: String,
)

enum class StudyInlineStyle {
    Bold,
    Italic,
    Underline,
    H1,
    H2,
    ColorBlue,
    ColorRed,
    ColorGreen,
    ColorPurple,
}

data class StudyStyleMark(
    val start: Int,
    val end: Int,
    val style: StudyInlineStyle,
)

data class StudyEditorRequest(
    val collectionId: Long,
    val sectionId: Long?,
    val noteId: Long,
)

data class StudySyncSnapshot(
    val collections: List<StudySyncCollection>,
    val sections: List<StudySyncSection>,
    val notes: List<StudySyncNote>,
    val deletedCollections: List<StudyDeletedItem>,
    val deletedSections: List<StudyDeletedItem>,
    val deletedNotes: List<StudyDeletedItem>,
)

data class StudySyncCollection(
    val id: Long,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
)

data class StudySyncSection(
    val id: Long,
    val collectionId: Long,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
)

data class StudySyncNote(
    val id: Long,
    val collectionId: Long,
    val sectionId: Long?,
    val title: String,
    val body: String,
    val linkedAyahBlocks: List<StudyLinkedAyahBlock>,
    val styleMarks: List<StudyStyleMark>,
    val isPinned: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
)

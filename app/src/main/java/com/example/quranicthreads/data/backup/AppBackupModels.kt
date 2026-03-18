package com.example.quranicthreads.data.backup

import com.example.quranicthreads.data.model.ArabicFontSizeOption
import com.example.quranicthreads.data.model.ReaderSettings
import com.example.quranicthreads.data.model.RecentReadingPosition
import com.example.quranicthreads.data.model.ReadingPosition
import com.example.quranicthreads.data.model.StudyCollectionUi
import com.example.quranicthreads.data.model.StudyDeletedItem
import com.example.quranicthreads.data.model.StudyInlineStyle
import com.example.quranicthreads.data.model.StudyLinkedAyahBlock
import com.example.quranicthreads.data.model.StudyNoteUi
import com.example.quranicthreads.data.model.StudySectionUi
import com.example.quranicthreads.data.model.StudyStyleMark
import com.example.quranicthreads.data.model.StudyWorkspace

data class AppBackup(
    val backupVersion: Int,
    val exportedAt: Long,
    val appData: AppBackupPayload,
)

data class AppBackupPayload(
    val reflections: List<BackupReflection>,
    val tags: List<BackupTag>,
    val reflectionTagRefs: List<BackupReflectionTagRef>,
    val bookmarks: List<BackupBookmark>,
    val readerSettings: BackupReaderSettings,
    val readingPosition: BackupReadingPosition,
    val studyWorkspace: BackupStudyWorkspace,
)

data class BackupReflection(
    val id: Long,
    val surahNumber: Int?,
    val ayahNumber: Int?,
    val title: String,
    val content: String,
    val createdAt: Long,
    val updatedAt: Long,
    val isPinned: Boolean,
)

data class BackupTag(
    val id: Long,
    val name: String,
    val normalizedName: String,
    val createdAt: Long,
)

data class BackupReflectionTagRef(
    val reflectionId: Long,
    val tagId: Long,
)

data class BackupBookmark(
    val id: Long,
    val surahNumber: Int,
    val ayahNumber: Int,
    val createdAt: Long,
)

data class BackupReaderSettings(
    val fontSize: String? = null,
    val arabicFontPercent: Int = ReaderSettings.DEFAULT_FONT_PERCENT,
    val translationFontPercent: Int = ReaderSettings.DEFAULT_FONT_PERCENT,
    val showTranslation: Boolean,
    val tajweedEnabled: Boolean,
) {
    fun toReaderSettings(): ReaderSettings {
        val resolvedArabicPercent = fontSize
            ?.let { runCatching { ArabicFontSizeOption.valueOf(it) }.getOrNull() }
            ?.let { legacy ->
                when (legacy) {
                    ArabicFontSizeOption.XS -> 70
                    ArabicFontSizeOption.S -> 85
                    ArabicFontSizeOption.M -> 100
                    ArabicFontSizeOption.L -> 115
                    ArabicFontSizeOption.XL -> 130
                }
            }
            ?: arabicFontPercent
        return ReaderSettings(
            arabicFontPercent = ReaderSettings.clampPercent(resolvedArabicPercent),
            translationFontPercent = ReaderSettings.clampPercent(translationFontPercent),
            showTranslation = showTranslation,
            tajweedEnabled = tajweedEnabled,
        )
    }

    companion object {
        fun from(settings: ReaderSettings): BackupReaderSettings {
            return BackupReaderSettings(
                fontSize = settings.fontSize.name,
                arabicFontPercent = settings.arabicFontPercent,
                translationFontPercent = settings.translationFontPercent,
                showTranslation = settings.showTranslation,
                tajweedEnabled = settings.tajweedEnabled,
            )
        }
    }
}

data class BackupReadingPosition(
    val surahNumber: Int,
    val ayahNumber: Int,
    val lastReadTimestamp: Long,
    val studyDayKeys: Set<String>,
    val recentPositions: List<BackupRecentReadingPosition> = emptyList(),
) {
    fun toReadingPosition(): ReadingPosition {
        return ReadingPosition(
            surahNumber = surahNumber,
            ayahNumber = ayahNumber,
            lastReadTimestamp = lastReadTimestamp,
            studyDayKeys = studyDayKeys,
            recentPositions = recentPositions.map { it.toRecentReadingPosition() },
        )
    }

    companion object {
        fun from(position: ReadingPosition): BackupReadingPosition {
            return BackupReadingPosition(
                surahNumber = position.surahNumber,
                ayahNumber = position.ayahNumber,
                lastReadTimestamp = position.lastReadTimestamp,
                studyDayKeys = position.studyDayKeys,
                recentPositions = position.recentPositions.map { BackupRecentReadingPosition.from(it) },
            )
        }
    }
}

data class BackupRecentReadingPosition(
    val surahNumber: Int,
    val ayahNumber: Int,
    val lastReadTimestamp: Long,
) {
    fun toRecentReadingPosition(): RecentReadingPosition {
        return RecentReadingPosition(
            surahNumber = surahNumber,
            ayahNumber = ayahNumber,
            lastReadTimestamp = lastReadTimestamp,
        )
    }

    companion object {
        fun from(position: RecentReadingPosition): BackupRecentReadingPosition {
            return BackupRecentReadingPosition(
                surahNumber = position.surahNumber,
                ayahNumber = position.ayahNumber,
                lastReadTimestamp = position.lastReadTimestamp,
            )
        }
    }
}

data class BackupStudyWorkspace(
    val collections: List<BackupStudyCollection>,
    val deletedCollections: List<BackupStudyDeletedItem> = emptyList(),
    val deletedSections: List<BackupStudyDeletedItem> = emptyList(),
    val deletedNotes: List<BackupStudyDeletedItem> = emptyList(),
) {
    fun toWorkspace(): StudyWorkspace {
        return StudyWorkspace(
            collections = collections.map { it.toCollection() },
            deletedCollections = deletedCollections.map { it.toDeletedItem() },
            deletedSections = deletedSections.map { it.toDeletedItem() },
            deletedNotes = deletedNotes.map { it.toDeletedItem() },
        )
    }

    companion object {
        fun from(workspace: StudyWorkspace): BackupStudyWorkspace {
            return BackupStudyWorkspace(
                collections = workspace.collections.map { BackupStudyCollection.from(it) },
                deletedCollections = workspace.deletedCollections.map { BackupStudyDeletedItem.from(it) },
                deletedSections = workspace.deletedSections.map { BackupStudyDeletedItem.from(it) },
                deletedNotes = workspace.deletedNotes.map { BackupStudyDeletedItem.from(it) },
            )
        }
    }
}

data class BackupStudyDeletedItem(
    val id: Long,
    val deletedAt: Long,
) {
    fun toDeletedItem(): StudyDeletedItem {
        return StudyDeletedItem(
            id = id,
            deletedAt = deletedAt,
        )
    }

    companion object {
        fun from(item: StudyDeletedItem): BackupStudyDeletedItem {
            return BackupStudyDeletedItem(
                id = item.id,
                deletedAt = item.deletedAt,
            )
        }
    }
}

data class BackupStudyCollection(
    val id: Long,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val notes: List<BackupStudyNote>,
    val sections: List<BackupStudySection>,
) {
    fun toCollection(): StudyCollectionUi {
        return StudyCollectionUi(
            id = id,
            title = title,
            createdAt = createdAt,
            updatedAt = updatedAt,
            notes = notes.map { it.toNote(collectionId = id, sectionId = null) },
            sections = sections.map { it.toSection(id) },
        )
    }

    companion object {
        fun from(collection: StudyCollectionUi): BackupStudyCollection {
            return BackupStudyCollection(
                id = collection.id,
                title = collection.title,
                createdAt = collection.createdAt,
                updatedAt = collection.updatedAt,
                notes = collection.notes.map { BackupStudyNote.from(it) },
                sections = collection.sections.map { BackupStudySection.from(it) },
            )
        }
    }
}

data class BackupStudySection(
    val id: Long,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val notes: List<BackupStudyNote>,
) {
    fun toSection(collectionId: Long): StudySectionUi {
        return StudySectionUi(
            id = id,
            collectionId = collectionId,
            title = title,
            createdAt = createdAt,
            updatedAt = updatedAt,
            notes = notes.map { it.toNote(collectionId = collectionId, sectionId = id) },
        )
    }

    companion object {
        fun from(section: StudySectionUi): BackupStudySection {
            return BackupStudySection(
                id = section.id,
                title = section.title,
                createdAt = section.createdAt,
                updatedAt = section.updatedAt,
                notes = section.notes.map { BackupStudyNote.from(it) },
            )
        }
    }
}

data class BackupStudyNote(
    val id: Long,
    val title: String,
    val body: String,
    val linkedAyahBlocks: List<BackupStudyLinkedAyahBlock>,
    val styleMarks: List<BackupStudyStyleMark>,
    val isPinned: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
) {
    fun toNote(collectionId: Long, sectionId: Long?): StudyNoteUi {
        return StudyNoteUi(
            id = id,
            collectionId = collectionId,
            sectionId = sectionId,
            title = title,
            body = body,
            linkedAyahBlocks = linkedAyahBlocks.map { it.toBlock() },
            styleMarks = styleMarks.map { it.toMark() },
            isPinned = isPinned,
            createdAt = createdAt,
            updatedAt = updatedAt,
        )
    }

    companion object {
        fun from(note: StudyNoteUi): BackupStudyNote {
            return BackupStudyNote(
                id = note.id,
                title = note.title,
                body = note.body,
                linkedAyahBlocks = note.linkedAyahBlocks.map { BackupStudyLinkedAyahBlock.from(it) },
                styleMarks = note.styleMarks.map { BackupStudyStyleMark.from(it) },
                isPinned = note.isPinned,
                createdAt = note.createdAt,
                updatedAt = note.updatedAt,
            )
        }
    }
}

data class BackupStudyLinkedAyahBlock(
    val tokenId: String,
    val surahNumber: Int,
    val ayahNumber: Int,
) {
    fun toBlock(): StudyLinkedAyahBlock {
        return StudyLinkedAyahBlock(
            tokenId = tokenId,
            surahNumber = surahNumber,
            ayahNumber = ayahNumber,
        )
    }

    companion object {
        fun from(block: StudyLinkedAyahBlock): BackupStudyLinkedAyahBlock {
            return BackupStudyLinkedAyahBlock(
                tokenId = block.tokenId,
                surahNumber = block.surahNumber,
                ayahNumber = block.ayahNumber,
            )
        }
    }
}

data class BackupStudyStyleMark(
    val start: Int,
    val end: Int,
    val style: String,
) {
    fun toMark(): StudyStyleMark {
        return StudyStyleMark(
            start = start,
            end = end,
            style = runCatching { StudyInlineStyle.valueOf(style) }.getOrDefault(StudyInlineStyle.Bold),
        )
    }

    companion object {
        fun from(mark: StudyStyleMark): BackupStudyStyleMark {
            return BackupStudyStyleMark(
                start = mark.start,
                end = mark.end,
                style = mark.style.name,
            )
        }
    }
}

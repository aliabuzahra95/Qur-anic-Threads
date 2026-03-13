package com.example.quranicthreads.data.backup

import com.example.quranicthreads.data.model.ArabicFontSizeOption
import com.example.quranicthreads.data.model.ReaderSettings
import com.example.quranicthreads.data.model.ReadingPosition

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
)

data class BackupReflection(
    val id: Long,
    val surahNumber: Int,
    val ayahNumber: Int,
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
    val fontSize: String,
    val showTranslation: Boolean,
    val tajweedEnabled: Boolean,
) {
    fun toReaderSettings(): ReaderSettings {
        val resolvedFont = runCatching { ArabicFontSizeOption.valueOf(fontSize) }
            .getOrElse { ReaderSettings().fontSize }
        return ReaderSettings(
            fontSize = resolvedFont,
            showTranslation = showTranslation,
            tajweedEnabled = tajweedEnabled,
        )
    }

    companion object {
        fun from(settings: ReaderSettings): BackupReaderSettings {
            return BackupReaderSettings(
                fontSize = settings.fontSize.name,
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
) {
    fun toReadingPosition(): ReadingPosition {
        return ReadingPosition(
            surahNumber = surahNumber,
            ayahNumber = ayahNumber,
            lastReadTimestamp = lastReadTimestamp,
            studyDayKeys = studyDayKeys,
        )
    }

    companion object {
        fun from(position: ReadingPosition): BackupReadingPosition {
            return BackupReadingPosition(
                surahNumber = position.surahNumber,
                ayahNumber = position.ayahNumber,
                lastReadTimestamp = position.lastReadTimestamp,
                studyDayKeys = position.studyDayKeys,
            )
        }
    }
}

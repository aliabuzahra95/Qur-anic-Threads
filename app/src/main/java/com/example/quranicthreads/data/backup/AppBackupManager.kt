package com.example.quranicthreads.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.example.quranicthreads.data.local.AppDatabase
import com.example.quranicthreads.data.local.BookmarkEntity
import com.example.quranicthreads.data.local.ReflectionEntity
import com.example.quranicthreads.data.local.ReflectionTagCrossRef
import com.example.quranicthreads.data.local.TagEntity
import com.example.quranicthreads.data.settings.ReadingPositionStore
import com.example.quranicthreads.data.settings.ReaderSettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

class AppBackupManager(
    private val context: Context,
    private val database: AppDatabase,
    private val readerSettingsStore: ReaderSettingsStore,
    private val readingPositionStore: ReadingPositionStore,
) {
    companion object {
        const val CURRENT_BACKUP_VERSION = 1
    }

    suspend fun exportToUri(uri: Uri): Result<Unit> = runCatching {
        withContext(Dispatchers.IO) {
            val backupJson = createBackupJson().toString(2)
            context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { writer ->
                writer.write(backupJson)
            } ?: throw IllegalStateException("Could not write to the selected file.")
        }
    }

    suspend fun readBackupFromUri(uri: Uri): Result<AppBackup> = runCatching {
        withContext(Dispatchers.IO) {
            val jsonText = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: throw IllegalStateException("Could not read the selected backup file.")
            parseBackup(JSONObject(jsonText))
        }
    }.recoverCatching { throwable ->
        when (throwable) {
            is JSONException -> throw IllegalArgumentException("This file is not a valid backup.")
            else -> throw throwable
        }
    }

    suspend fun restoreBackup(backup: AppBackup): Result<Unit> = runCatching {
        withContext(Dispatchers.IO) {
            validateBackupVersion(backup.backupVersion)

            database.withTransaction {
                database.clearAllTables()
                val payload = backup.appData

                if (payload.reflections.isNotEmpty()) {
                    database.reflectionDao().insertAll(payload.reflections.map { it.toEntity() })
                }
                if (payload.tags.isNotEmpty()) {
                    database.tagDao().insertAll(payload.tags.map { it.toEntity() })
                }
                if (payload.reflectionTagRefs.isNotEmpty()) {
                    database.tagDao().insertCrossRefs(payload.reflectionTagRefs.map { it.toEntity() })
                }
                if (payload.bookmarks.isNotEmpty()) {
                    database.bookmarkDao().insertAll(payload.bookmarks.map { it.toEntity() })
                }

                readerSettingsStore.restoreSettings(payload.readerSettings.toReaderSettings())
                readingPositionStore.restoreReadingPosition(payload.readingPosition.toReadingPosition())
            }
        }
    }

    private suspend fun createBackupJson(): JSONObject {
        val reflections = database.reflectionDao().getAllEntities()
        val tags = database.tagDao().getAllTags()
        val crossRefs = database.tagDao().getAllCrossRefs()
        val bookmarks = database.bookmarkDao().getAllBookmarks()
        val readerSettings = readerSettingsStore.getCurrentSettings()
        val readingPosition = readingPositionStore.getCurrentReadingPosition()

        val backup = AppBackup(
            backupVersion = CURRENT_BACKUP_VERSION,
            exportedAt = System.currentTimeMillis(),
            appData = AppBackupPayload(
                reflections = reflections.map { it.toBackup() },
                tags = tags.map { it.toBackup() },
                reflectionTagRefs = crossRefs.map { it.toBackup() },
                bookmarks = bookmarks.map { it.toBackup() },
                readerSettings = BackupReaderSettings.from(readerSettings),
                readingPosition = BackupReadingPosition.from(readingPosition),
            ),
        )

        return backup.toJson()
    }

    private fun parseBackup(root: JSONObject): AppBackup {
        val version = root.optInt("backupVersion", -1)
        validateBackupVersion(version)

        val payload = root.optJSONObject("appData")
            ?: throw IllegalArgumentException("This backup is missing app data.")

        return AppBackup(
            backupVersion = version,
            exportedAt = root.optLong("exportedAt", 0L),
            appData = AppBackupPayload(
                reflections = payload.optJSONArray("reflections").toJsonArray().map { item ->
                    BackupReflection(
                        id = item.requireLong("id"),
                        surahNumber = item.requireInt("surahNumber"),
                        ayahNumber = item.requireInt("ayahNumber"),
                        content = item.requireString("content"),
                        createdAt = item.requireLong("createdAt"),
                        updatedAt = item.requireLong("updatedAt"),
                        isPinned = item.optBoolean("isPinned", false),
                    )
                },
                tags = payload.optJSONArray("tags").toJsonArray().map { item ->
                    BackupTag(
                        id = item.requireLong("id"),
                        name = item.requireString("name"),
                        normalizedName = item.requireString("normalizedName"),
                        createdAt = item.requireLong("createdAt"),
                    )
                },
                reflectionTagRefs = payload.optJSONArray("reflectionTagRefs").toJsonArray().map { item ->
                    BackupReflectionTagRef(
                        reflectionId = item.requireLong("reflectionId"),
                        tagId = item.requireLong("tagId"),
                    )
                },
                bookmarks = payload.optJSONArray("bookmarks").toJsonArray().map { item ->
                    BackupBookmark(
                        id = item.requireLong("id"),
                        surahNumber = item.requireInt("surahNumber"),
                        ayahNumber = item.requireInt("ayahNumber"),
                        createdAt = item.requireLong("createdAt"),
                    )
                },
                readerSettings = payload.optJSONObject("readerSettings")?.let { settingsJson ->
                    BackupReaderSettings(
                        fontSize = settingsJson.requireString("fontSize"),
                        showTranslation = settingsJson.optBoolean("showTranslation", true),
                        tajweedEnabled = settingsJson.optBoolean("tajweedEnabled", true),
                    )
                } ?: throw IllegalArgumentException("This backup is missing reader settings."),
                readingPosition = payload.optJSONObject("readingPosition")?.let { positionJson ->
                    BackupReadingPosition(
                        surahNumber = positionJson.requireInt("surahNumber"),
                        ayahNumber = positionJson.requireInt("ayahNumber"),
                        lastReadTimestamp = positionJson.optLong("lastReadTimestamp", 0L),
                        studyDayKeys = positionJson.optJSONArray("studyDayKeys")
                            .toJsonArray()
                            .map { it.requireString("value") }
                            .toSet(),
                    )
                } ?: throw IllegalArgumentException("This backup is missing reading position."),
            ),
        )
    }

    private fun validateBackupVersion(version: Int) {
        if (version != CURRENT_BACKUP_VERSION) {
            throw IllegalArgumentException("This backup file uses an unsupported version.")
        }
    }

    private fun AppBackup.toJson(): JSONObject {
        return JSONObject().apply {
            put("backupVersion", backupVersion)
            put("exportedAt", exportedAt)
            put("appData", JSONObject().apply {
                put("reflections", JSONArray(appData.reflections.map { it.toJson() }))
                put("tags", JSONArray(appData.tags.map { it.toJson() }))
                put("reflectionTagRefs", JSONArray(appData.reflectionTagRefs.map { it.toJson() }))
                put("bookmarks", JSONArray(appData.bookmarks.map { it.toJson() }))
                put("readerSettings", appData.readerSettings.toJson())
                put("readingPosition", appData.readingPosition.toJson())
            })
        }
    }

    private fun BackupReflection.toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("surahNumber", surahNumber)
        put("ayahNumber", ayahNumber)
        put("content", content)
        put("createdAt", createdAt)
        put("updatedAt", updatedAt)
        put("isPinned", isPinned)
    }

    private fun BackupTag.toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("normalizedName", normalizedName)
        put("createdAt", createdAt)
    }

    private fun BackupReflectionTagRef.toJson(): JSONObject = JSONObject().apply {
        put("reflectionId", reflectionId)
        put("tagId", tagId)
    }

    private fun BackupBookmark.toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("surahNumber", surahNumber)
        put("ayahNumber", ayahNumber)
        put("createdAt", createdAt)
    }

    private fun BackupReaderSettings.toJson(): JSONObject = JSONObject().apply {
        put("fontSize", fontSize)
        put("showTranslation", showTranslation)
        put("tajweedEnabled", tajweedEnabled)
    }

    private fun BackupReadingPosition.toJson(): JSONObject = JSONObject().apply {
        put("surahNumber", surahNumber)
        put("ayahNumber", ayahNumber)
        put("lastReadTimestamp", lastReadTimestamp)
        put(
            "studyDayKeys",
            JSONArray(studyDayKeys.sorted().map { value ->
                JSONObject().apply { put("value", value) }
            }),
        )
    }

    private fun ReflectionEntity.toBackup(): BackupReflection {
        return BackupReflection(
            id = id,
            surahNumber = surahNumber,
            ayahNumber = ayahNumber,
            content = content,
            createdAt = createdAt,
            updatedAt = updatedAt,
            isPinned = isPinned,
        )
    }

    private fun TagEntity.toBackup(): BackupTag {
        return BackupTag(
            id = id,
            name = name,
            normalizedName = normalizedName,
            createdAt = createdAt,
        )
    }

    private fun ReflectionTagCrossRef.toBackup(): BackupReflectionTagRef {
        return BackupReflectionTagRef(
            reflectionId = reflectionId,
            tagId = tagId,
        )
    }

    private fun BookmarkEntity.toBackup(): BackupBookmark {
        return BackupBookmark(
            id = id,
            surahNumber = surahNumber,
            ayahNumber = ayahNumber,
            createdAt = createdAt,
        )
    }

    private fun BackupReflection.toEntity(): ReflectionEntity {
        return ReflectionEntity(
            id = id,
            surahNumber = surahNumber,
            ayahNumber = ayahNumber,
            content = content,
            createdAt = createdAt,
            updatedAt = updatedAt,
            isPinned = isPinned,
        )
    }

    private fun BackupTag.toEntity(): TagEntity {
        return TagEntity(
            id = id,
            name = name,
            normalizedName = normalizedName,
            createdAt = createdAt,
        )
    }

    private fun BackupReflectionTagRef.toEntity(): ReflectionTagCrossRef {
        return ReflectionTagCrossRef(
            reflectionId = reflectionId,
            tagId = tagId,
        )
    }

    private fun BackupBookmark.toEntity(): BookmarkEntity {
        return BookmarkEntity(
            id = id,
            surahNumber = surahNumber,
            ayahNumber = ayahNumber,
            createdAt = createdAt,
        )
    }

    private fun JSONArray?.toJsonArray(): List<JSONObject> {
        if (this == null) return emptyList()
        return buildList(length()) {
            for (index in 0 until length()) {
                add(getJSONObject(index))
            }
        }
    }

    private fun JSONObject.requireString(key: String): String {
        return optString(key).takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("This backup is missing \"$key\".")
    }

    private fun JSONObject.requireInt(key: String): Int {
        if (!has(key)) throw IllegalArgumentException("This backup is missing \"$key\".")
        return getInt(key)
    }

    private fun JSONObject.requireLong(key: String): Long {
        if (!has(key)) throw IllegalArgumentException("This backup is missing \"$key\".")
        return getLong(key)
    }
}

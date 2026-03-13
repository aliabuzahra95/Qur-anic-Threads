package com.example.quranicthreads.data.repository

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

class WordRootRepository(
    private val context: Context,
) {
    suspend fun getRootsForVerses(verseKeys: Set<String>): Map<String, RootRecord> = withContext(Dispatchers.IO) {
        if (verseKeys.isEmpty()) return@withContext emptyMap()

        val database = openDatabase()
        val whereClause = verseKeys.joinToString(" OR ") { "word_location LIKE ?" }
        val args = verseKeys.map { "$it:%" }.toTypedArray()

        val results = linkedMapOf<String, RootRecord>()
        database.rawQuery(
            """
            SELECT roots.id, roots.arabic_trilateral, roots.english_trilateral, root_words.word_location
            FROM root_words
            INNER JOIN roots ON roots.id = root_words.root_id
            WHERE $whereClause
            """.trimIndent(),
            args,
        ).use { cursor ->
            val idIndex = cursor.getColumnIndexOrThrow("id")
            val arabicIndex = cursor.getColumnIndexOrThrow("arabic_trilateral")
            val englishIndex = cursor.getColumnIndexOrThrow("english_trilateral")
            val locationIndex = cursor.getColumnIndexOrThrow("word_location")

            while (cursor.moveToNext()) {
                val id = cursor.getInt(idIndex)
                val location = cursor.getString(locationIndex)
                val verseKey = location.substringBeforeLast(':')
                val root = results.getOrPut(id.toString()) {
                    RootRecord(
                        id = id,
                        arabicRoot = cursor.getString(arabicIndex).compactRoot(),
                        englishRoot = cursor.getString(englishIndex),
                        verseLocations = linkedMapOf(),
                    )
                }
                val updatedLocations = root.verseLocations + (verseKey to (root.verseLocations[verseKey].orEmpty() + location))
                results[id.toString()] = root.copy(verseLocations = updatedLocations)
            }
        }

        results
    }

    private suspend fun openDatabase(): SQLiteDatabase = withContext(Dispatchers.IO) {
        database?.takeIf { it.isOpen } ?: dbMutex.withLock {
            database?.takeIf { it.isOpen } ?: run {
                val dbFile = copyAssetIfNeeded()
                SQLiteDatabase.openDatabase(dbFile.path, null, SQLiteDatabase.OPEN_READONLY).also {
                    database = it
                }
            }
        }
    }

    private fun copyAssetIfNeeded(): File {
        val target = File(context.filesDir, "datasets/$FILE_NAME")
        if (target.exists()) return target
        target.parentFile?.mkdirs()
        context.assets.open(FILE_NAME).use { input ->
            target.outputStream().use { output ->
                input.copyTo(output)
            }
        }
        return target
    }

    private fun String.compactRoot(): String = replace(Regex("\\s+"), "")

    data class RootRecord(
        val id: Int,
        val arabicRoot: String,
        val englishRoot: String,
        val verseLocations: Map<String, List<String>>,
    )

    private companion object {
        const val FILE_NAME = "word_root.db"
        val dbMutex = Mutex()
        var database: SQLiteDatabase? = null
    }
}

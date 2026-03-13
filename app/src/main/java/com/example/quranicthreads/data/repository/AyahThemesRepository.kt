package com.example.quranicthreads.data.repository

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

class AyahThemesRepository(
    private val context: Context,
) {
    suspend fun getThemesForVerses(verseKeys: Set<String>): Map<String, Set<String>> = withContext(Dispatchers.IO) {
        if (verseKeys.isEmpty()) return@withContext emptyMap()
        val cacheKey = verseKeys.sorted().joinToString("|")
        resultCache[cacheKey]?.let { return@withContext it }

        val database = openDatabase()
        val byTheme = linkedMapOf<String, MutableSet<String>>()
        val verseGroups = verseKeys
            .mapNotNull { verseKey ->
                val surahNumber = verseKey.substringBefore(':').toIntOrNull() ?: return@mapNotNull null
                val ayahNumber = verseKey.substringAfter(':').toIntOrNull() ?: return@mapNotNull null
                surahNumber to ayahNumber
            }
            .groupBy(keySelector = { it.first }, valueTransform = { it.second })
        val conditions = mutableListOf<String>()
        val args = mutableListOf<String>()
        verseGroups.forEach { (surahNumber, ayahs) ->
            ayahs.distinct().forEach { ayahNumber ->
                conditions += "(surah_number = ? AND ayah_from <= ? AND ayah_to >= ?)"
                args += surahNumber.toString()
                args += ayahNumber.toString()
                args += ayahNumber.toString()
            }
        }
        if (conditions.isEmpty()) return@withContext emptyMap()

        database.rawQuery(
            "SELECT theme, surah_number, ayah_from, ayah_to FROM themes WHERE ${conditions.joinToString(" OR ")}",
            args.toTypedArray(),
        ).use { cursor ->
            val themeIndex = cursor.getColumnIndexOrThrow("theme")
            val surahIndex = cursor.getColumnIndexOrThrow("surah_number")
            val fromIndex = cursor.getColumnIndexOrThrow("ayah_from")
            val toIndex = cursor.getColumnIndexOrThrow("ayah_to")

            while (cursor.moveToNext()) {
                val theme = cursor.getString(themeIndex)
                val surahNumber = cursor.getInt(surahIndex)
                val ayahFrom = cursor.getInt(fromIndex)
                val ayahTo = cursor.getInt(toIndex)
                for (ayahNumber in ayahFrom..ayahTo) {
                    val verseKey = "$surahNumber:$ayahNumber"
                    if (verseKey in verseKeys) {
                        byTheme.getOrPut(theme) { linkedSetOf() }.add(verseKey)
                    }
                }
            }
        }
        byTheme.mapValues { (_, verses) -> verses.toSet() }.also { resultCache[cacheKey] = it }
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

    private companion object {
        const val FILE_NAME = "ayah_themes.db"
        val dbMutex = Mutex()
        var database: SQLiteDatabase? = null
        val resultCache = linkedMapOf<String, Map<String, Set<String>>>()
    }
}

package com.example.quranicthreads.data.repository

import android.content.Context
import com.example.quranicthreads.data.model.QuranMdWordAudioEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class QuranMdWordAudioRepository(
    private val context: Context,
) {
    suspend fun getVerseWords(
        surah: Int,
        ayah: Int,
    ): List<QuranMdWordAudioEntry> = withContext(Dispatchers.IO) {
        val cache = ensureLoaded()
        cache.verseWords["$surah:$ayah"].orEmpty()
    }

    suspend fun resolveAudioUrl(entry: QuranMdWordAudioEntry): String? = withContext(Dispatchers.IO) {
        audioUrlMutex.withLock {
            audioUrlCache[entry.rowOffset] ?: fetchSignedAudioUrl(entry).also { resolved ->
                if (!resolved.isNullOrBlank()) {
                    audioUrlCache[entry.rowOffset] = resolved
                }
            }
        }
    }

    private suspend fun ensureLoaded(): CachedIndex = withContext(Dispatchers.IO) {
        indexMutex.withLock {
            cachedIndex ?: loadIndex().also { cachedIndex = it }
        }
    }

    private fun loadIndex(): CachedIndex {
        val json = context.assets.open(ASSET_FILE).bufferedReader().use { it.readText() }
        val array = JSONArray(json)
        val verseWords = linkedMapOf<String, MutableList<QuranMdWordAudioEntry>>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val entry = item.toEntry() ?: continue
            val verseKey = "${entry.surah}:${entry.ayah}"
            val wordsForVerse = verseWords.getOrPut(verseKey) { mutableListOf() }
            wordsForVerse += entry
        }
        return CachedIndex(
            verseWords = verseWords.mapValues { (_, words) -> words.sortedBy { it.wordIndex } },
        )
    }

    private fun fetchSignedAudioUrl(entry: QuranMdWordAudioEntry): String? {
        val url = URL(
            "$workerBaseUrl/proxy-public/quran-md-word-audio?row_offset=${entry.rowOffset}",
        )
        val connection = url.openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = 15_000
        connection.readTimeout = 20_000
        connection.setRequestProperty("Accept", "application/json")

        return try {
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            json.optString("audio_url").takeIf { it.isNotBlank() }
        } finally {
            connection.disconnect()
        }
    }

    private fun JSONObject.toEntry(): QuranMdWordAudioEntry? {
        val surah = optInt("surah")
        val ayah = optInt("ayah")
        val wordIndex = optInt("word_index")
        val rowOffset = optInt("row_offset", -1)
        val wordAr = optString("word_ar")
        val wordEn = optString("word_en")
        val audioPath = optString("audio_path")
        if (
            surah <= 0 ||
            ayah <= 0 ||
            wordIndex <= 0 ||
            rowOffset < 0 ||
            wordAr.isBlank() ||
            audioPath.isBlank()
        ) {
            return null
        }
        return QuranMdWordAudioEntry(
            surah = surah,
            ayah = ayah,
            wordIndex = wordIndex,
            wordAr = wordAr,
            wordEn = wordEn,
            audioPath = audioPath,
            rowOffset = rowOffset,
        )
    }

    private data class CachedIndex(
        val verseWords: Map<String, List<QuranMdWordAudioEntry>>,
    )

    companion object {
        private const val ASSET_FILE = "quran_md_word_audio_index.json"
        private const val workerBaseUrl = "https://quran-proxy.aliabuhassan1995-054.workers.dev"
        private var cachedIndex: CachedIndex? = null
        private val indexMutex = Mutex()
        private val audioUrlCache = linkedMapOf<Int, String>()
        private val audioUrlMutex = Mutex()
    }
}
